package com.android.launcher3.settings

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreReleaseStoreTest {
    @Test
    fun android12CanUpgradeFromCore011AlongsideFull030() {
        val releases = JSONArray()
            .put(releaseJson("v0.3.0", "Unbound-0.3.0-10.apk"))
            .put(releaseJson("core-v0.2.0", "Unbound-Core-0.2.0-3.apk"))
            .put(releaseJson("core-v0.1.1", "Unbound-Core-0.1.1-2.apk"))
        val update = requireNotNull(latestCoreRelease(releases, 31))
        assertEquals(3L, update.code)
        assertEquals("0.2.0", update.version)
    }

    private val validSha = "sha256:" + "a".repeat(64)

    private fun releaseJson(
        tag: String,
        assetName: String,
        draft: Boolean = false,
        state: String = "uploaded",
        size: Long = 12_345_678L,
        digest: String = validSha,
        urlPrefix: String = "https://github.com/thsnek/Unbound-Launcher/releases/download/$tag/",
        body: String = "Initial release",
    ): JSONObject {
        val asset = JSONObject()
            .put("name", assetName)
            .put("state", state)
            .put("size", size)
            .put("digest", digest)
            .put("browser_download_url", urlPrefix + assetName)
        return JSONObject()
            .put("tag_name", tag)
            .put("draft", draft)
            .put("body", body)
            .put("assets", JSONArray().put(asset))
    }

    @Test
    fun coreUpdaterIgnoresRegularUnboundReleases() {
        val releases = JSONArray()
            .put(releaseJson(tag = "v0.1.1-build6", assetName = "Unbound-0.1.1-6.apk"))
            .put(releaseJson(tag = "v0.1.1", assetName = "Unbound-0.1.1-5.apk"))
            .put(releaseJson(tag = "v0.1.0", assetName = "Unbound-0.1.0-1.apk"))

        assertNull(latestCoreRelease(releases, 35))
    }

    @Test
    fun coreUpdaterRequiresBothCoreTagAndCoreApkName() {
        val wrongTag = JSONArray()
            .put(releaseJson(tag = "v0.2.0", assetName = "Unbound-Core-0.2.0-2.apk"))
        assertNull(latestCoreRelease(wrongTag, 35))

        val wrongAsset = JSONArray()
            .put(releaseJson(tag = "core-v0.2.0", assetName = "Unbound-0.2.0-2.apk"))
        assertNull(latestCoreRelease(wrongAsset, 35))
    }

    @Test
    fun coreUpdaterSelectsHighestCompatibleCoreRelease() {
        val releases = JSONArray()
            .put(releaseJson(tag = "v0.1.1-build6", assetName = "Unbound-0.1.1-6.apk"))
            .put(releaseJson(tag = "core-v0.1.0", assetName = "Unbound-Core-0.1.0-1.apk"))
            .put(releaseJson(tag = "core-v0.2.0", assetName = "Unbound-Core-0.2.0-2.apk"))
            .put(releaseJson(tag = "core-v0.3.0", assetName = "Unbound-Core-0.3.0-3-min36.apk"))
            .put(releaseJson(tag = "core-v0.4.0", assetName = "Unbound-Core-0.4.0-4.apk", draft = true))

        val picked = latestCoreRelease(releases, 35)
        assertNotNull(picked)
        assertEquals("core-v0.2.0", picked!!.tag)
        assertEquals("0.2.0", picked.version)
        assertEquals(2L, picked.code)
    }

    @Test
    fun regularUnboundPatternNeverMatchesCoreApkAsset() {
        // Mirrors the regex shipped in regular Unbound (lineage-22.2 branch) ReleaseStore.kt.
        val regularUnboundPattern =
            Regex("""Unbound-([0-9]+\.[0-9]+\.[0-9]+)-([0-9]+)(?:-min([0-9]+))?\.apk""")

        assertFalse(regularUnboundPattern.matches("Unbound-Core-0.1.0-1.apk"))
        assertFalse(regularUnboundPattern.matches("Unbound-Core-1.2.3-42-min33.apk"))
        assertTrue(regularUnboundPattern.matches("Unbound-0.1.1-6.apk"))
    }
}
