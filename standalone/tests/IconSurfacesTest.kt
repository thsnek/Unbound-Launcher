package com.android.launcher3.graphics

import org.junit.Assert.assertEquals
import org.junit.Test

class IconSurfacesTest {
    @Test fun togglingEitherSurfaceInvalidatesCachedIcons() {
        val keys = mutableSetOf<String>()
        for (home in listOf(false, true)) {
            for (drawer in listOf(false, true)) {
                val surfaces = IconSurfaces(if (home) "mono" else null, drawer)
                assertEquals(home, surfaces.home)
                assertEquals(drawer, surfaces.drawer)
                val key = surfaces.cacheKey
                assertEquals(!home && !drawer, key == "no-theme")
                keys.add(key)
            }
        }
        assertEquals(4, keys.size)
    }
}
