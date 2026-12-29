/*
 * Copyright (C) 2015 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.launcher3.allapps.search;

import static com.android.launcher3.allapps.BaseAllAppsAdapter.VIEW_TYPE_EMPTY_SEARCH;
import static com.android.launcher3.util.Executors.MAIN_EXECUTOR;
import static com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR;

import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Handler;
import android.os.UserHandle;
import android.os.UserManager;
import android.text.TextUtils;

import androidx.annotation.AnyThread;
import androidx.annotation.Nullable;

import com.android.launcher3.Custom;
import com.android.launcher3.LauncherAppState;
import com.android.launcher3.TitleMatch;
import com.android.launcher3.allapps.AllAppsStore;
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem;
import com.android.launcher3.lineage.trust.HiddenAppsFilter;
import com.android.launcher3.model.data.AppInfo;
import com.android.launcher3.pm.UserCache;
import com.android.launcher3.search.SearchAlgorithm;
import com.android.launcher3.search.SearchCallback;
import com.android.launcher3.search.StringMatcherUtility;
import com.android.launcher3.util.ApiWrapper;
import com.android.launcher3.util.ComponentKey;
import com.android.launcher3.util.LabelComparator;
import com.android.launcher3.util.PackageManagerHelper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The default search implementation.
 */
public class DefaultAppSearchAlgorithm implements SearchAlgorithm<AdapterItem> {

    private final AtomicLong mGeneration = new AtomicLong();

    private final LauncherAppState mAppState;
    private final Handler mResultHandler;
    private final boolean mAddNoResultsMessage;
    @Nullable
    private final AllAppsStore<?> mAppsStore;

    public DefaultAppSearchAlgorithm(Context context) {
        this(context, false, null);
    }

    public DefaultAppSearchAlgorithm(Context context, boolean addNoResultsMessage) {
        this(context, addNoResultsMessage, null);
    }

    public DefaultAppSearchAlgorithm(Context context, boolean addNoResultsMessage,
            @Nullable AllAppsStore<?> appsStore) {
        mAppState = LauncherAppState.getInstance(context);
        mResultHandler = new Handler(MAIN_EXECUTOR.getLooper());
        mAddNoResultsMessage = addNoResultsMessage;
        mAppsStore = appsStore;
    }

    @Override
    public void cancel(boolean interruptActiveRequests) {
        mGeneration.incrementAndGet();
        if (interruptActiveRequests) {
            mResultHandler.removeCallbacksAndMessages(null);
        }
    }

    @Override
    public void doSearch(String query, SearchCallback<AdapterItem> callback) {
        final long request = mGeneration.incrementAndGet();
        final String safeQuery = query == null ? "" : query;
        final String normalized = TitleMatch.normalize(safeQuery);
        if (normalized.isEmpty()) {
            mResultHandler.post(() -> {
                if (request == mGeneration.get()) {
                    callback.clearSearchResult();
                }
            });
            return;
        }

        final AppInfo[] storeSnapshot = mAppsStore != null ? mAppsStore.getApps() : null;
        if (storeSnapshot != null && storeSnapshot.length > 0) {
            final List<AppInfo> appsCopy = Arrays.asList(storeSnapshot);
            UI_HELPER_EXECUTOR.execute(() -> deliverResults(request, safeQuery, appsCopy, callback));
            return;
        }

        // Fallback when AllAppsStore is not yet populated (e.g. cold start before bindAllApps)
        // or when invoked without an AllAppsStore reference.
        mAppState.getModel().runWithAllApps(modelApps -> {
            if (request != mGeneration.get()) return;
            if (modelApps != null && !modelApps.isEmpty()) {
                deliverResults(request, safeQuery, modelApps, callback);
            } else {
                UI_HELPER_EXECUTOR.execute(() -> {
                    if (request != mGeneration.get()) return;
                    List<AppInfo> directApps = loadInstalledAppsFallback(mAppState.getContext());
                    deliverResults(request, safeQuery, directApps, callback);
                });
            }
        });
    }

    private void deliverResults(long request, String query, List<AppInfo> apps,
            SearchCallback<AdapterItem> callback) {
        if (request != mGeneration.get()) return;
        ArrayList<AdapterItem> result = getTitleMatchResult(mAppState.getContext(), apps, query);
        if (mAddNoResultsMessage && result.isEmpty()) {
            result.add(getEmptyMessageAdapterItem(query));
        }
        mResultHandler.post(() -> {
            if (request == mGeneration.get()) {
                callback.onSearchResult(query, result);
            }
        });
    }

    private static List<AppInfo> loadInstalledAppsFallback(Context context) {
        LauncherApps launcherApps = context.getSystemService(LauncherApps.class);
        if (launcherApps == null) {
            return Collections.emptyList();
        }
        HiddenAppsFilter filter = new HiddenAppsFilter(context);
        UserCache userCache = UserCache.INSTANCE.get(context);
        ApiWrapper apiWrapper = ApiWrapper.INSTANCE.get(context);
        PackageManagerHelper pmHelper = PackageManagerHelper.INSTANCE.get(context);
        UserManager userManager = context.getSystemService(UserManager.class);
        List<UserHandle> profiles = userCache.getUserProfiles();
        if (profiles == null || profiles.isEmpty()) {
            profiles = userManager != null ? userManager.getUserProfiles() : null;
        }
        if (profiles == null || profiles.isEmpty()) {
            profiles = Collections.singletonList(android.os.Process.myUserHandle());
        }
        List<AppInfo> result = new ArrayList<>();
        for (UserHandle user : profiles) {
            if (isQuietModeSafe(userManager, user, null)) {
                continue;
            }
            List<LauncherActivityInfo> activities = launcherApps.getActivityList(null, user);
            if (activities == null) continue;
            for (LauncherActivityInfo lai : activities) {
                if (!filter.shouldShowApp(lai.getComponentName())) {
                    continue;
                }
                AppInfo info = new AppInfo(lai, userCache.getUserInfo(user),
                        apiWrapper, pmHelper, false);
                info.title = lai.getLabel();
                result.add(info);
            }
        }
        return result;
    }

    private static boolean isQuietModeSafe(@Nullable UserManager userManager,
            @Nullable UserHandle user, @Nullable AppInfo info) {
        if (info != null && (info.runtimeStatusFlags & AppInfo.FLAG_DISABLED_QUIET_USER) != 0) {
            return true;
        }
        if (userManager == null || user == null) {
            return false;
        }
        try {
            return userManager.isQuietModeEnabled(user);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static AdapterItem getEmptyMessageAdapterItem(String query) {
        AdapterItem item = new AdapterItem(VIEW_TYPE_EMPTY_SEARCH);
        // Add a place holder info to propagate the query
        AppInfo placeHolder = new AppInfo();
        placeHolder.title = query;
        item.itemInfo = placeHolder;
        return item;
    }

    /**
     * Filters {@link AppInfo}s matching specified query
     */
    @AnyThread
    public static ArrayList<AdapterItem> getTitleMatchResult(Context context, List<AppInfo> apps,
            String query) {
        final ArrayList<AdapterItem> result = new ArrayList<>();
        if (apps == null || apps.isEmpty() || query == null) {
            return result;
        }
        final String queryTextLower = TitleMatch.normalize(query);
        if (queryTextLower.isEmpty()) {
            return result;
        }

        final HashMap<UserHandle, Boolean> quiet = new HashMap<>();
        final HiddenAppsFilter hiddenFilter = new HiddenAppsFilter(context);
        final StringMatcherUtility.StringMatcher matcher =
                StringMatcherUtility.StringMatcher.getInstance();
        final UserManager userManager = context.getSystemService(UserManager.class);
        final Set<ComponentKey> seen = new HashSet<>();

        final List<MatchEntry> matches = new ArrayList<>();
        final int total = apps.size();
        for (int i = 0; i < total; i++) {
            AppInfo info = apps.get(i);
            if (info == null || info.componentName == null || info.user == null) {
                continue;
            }
            if (!hiddenFilter.shouldShowApp(info.componentName)) {
                continue;
            }
            Boolean userQuiet = quiet.get(info.user);
            if (userQuiet == null) {
                userQuiet = isQuietModeSafe(userManager, info.user, null);
                quiet.put(info.user, userQuiet);
            }
            if (userQuiet || (info.runtimeStatusFlags & AppInfo.FLAG_DISABLED_QUIET_USER) != 0) {
                continue;
            }
            ComponentKey key = new ComponentKey(info.componentName, info.user);
            if (!seen.add(key)) {
                continue;
            }

            String displayLabel = Custom.label(context, info).toString();
            String originalLabel = info.title != null ? info.title.toString() : "";
            if (TextUtils.isEmpty(originalLabel) && TextUtils.isEmpty(displayLabel)) {
                try {
                    android.content.pm.PackageManager pm = context.getPackageManager();
                    CharSequence resolved = pm.getActivityInfo(info.componentName, 0).loadLabel(pm);
                    if (resolved != null) {
                        originalLabel = resolved.toString();
                        displayLabel = originalLabel;
                    }
                } catch (RuntimeException | android.content.pm.PackageManager.NameNotFoundException ignored) {
                    // Component unavailable
                }
            }

            int rank = matchRank(displayLabel, originalLabel, queryTextLower, matcher);
            if (rank >= 0) {
                matches.add(new MatchEntry(info, displayLabel, rank));
            }
        }

        LabelComparator labelComparator = new LabelComparator();
        matches.sort((a, b) -> {
            int r = Integer.compare(a.rank, b.rank);
            if (r != 0) return r;
            r = labelComparator.compare(a.label, b.label);
            if (r != 0) return r;
            return a.info.componentName.compareTo(b.info.componentName);
        });

        for (MatchEntry entry : matches) {
            result.add(AdapterItem.asApp(entry.info));
        }
        return result;
    }

    private static int matchRank(String displayLabel, String originalLabel, String queryTextLower,
            StringMatcherUtility.StringMatcher matcher) {
        String displayLower = TitleMatch.normalize(displayLabel);
        if (displayLower.startsWith(queryTextLower)) {
            return 0;
        }
        if (displayLower.contains(queryTextLower)
                || StringMatcherUtility.matches(queryTextLower, displayLabel, matcher)) {
            return 1;
        }
        if (!TextUtils.isEmpty(originalLabel) && !originalLabel.equals(displayLabel)) {
            String originalLower = TitleMatch.normalize(originalLabel);
            if (originalLower.startsWith(queryTextLower)) {
                return 2;
            }
            if (originalLower.contains(queryTextLower)
                    || StringMatcherUtility.matches(queryTextLower, originalLabel, matcher)) {
                return 3;
            }
        }
        return -1;
    }

    private static final class MatchEntry {
        final AppInfo info;
        final String label;
        final int rank;

        MatchEntry(AppInfo info, String label, int rank) {
            this.info = info;
            this.label = label;
            this.rank = rank;
        }
    }
}
