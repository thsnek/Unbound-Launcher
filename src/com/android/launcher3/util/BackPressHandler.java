package com.android.launcher3.util;

import com.android.launcher3.LauncherBackCallback;

/**
 * Extension of {@link LauncherBackCallback} that allows a check to determine
 * if this callback supports handling back or not.
 */
public interface BackPressHandler extends LauncherBackCallback {
    boolean canHandleBack();
}
