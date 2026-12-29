package com.android.launcher3;

/** Back handling shared by all supported SDKs. BaseActivity dispatches system back events. */
@FunctionalInterface
public interface LauncherBackCallback {
    void onBackInvoked();
    default void onBackStarted(float progress) {}
    default void onBackProgressed(float progress) {}
    default void onBackCancelled() {}
}
