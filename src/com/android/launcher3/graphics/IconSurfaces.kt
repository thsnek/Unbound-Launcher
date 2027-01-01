package com.android.launcher3.graphics

/** Controls which views use the shared monochrome layer. */
data class IconSurfaces(private val homeTheme: String?, val drawer: Boolean) {
    val home get() = homeTheme != null
    val cacheKey: String =
        if (!home && !drawer) "no-theme" else "core-v2:$homeTheme:$drawer"
}
