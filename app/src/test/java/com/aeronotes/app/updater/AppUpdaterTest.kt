package com.aeronotes.app.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun versionComparatorDetectsNewerVersions() {
        assertTrue(VersionComparator.isNewer("v1.0.1", "1.0.0"))
        assertTrue(VersionComparator.isNewer("v1.10.0", "1.2.0"))
        assertTrue(VersionComparator.isNewer("2.0.0", "1.9.9"))
        assertFalse(VersionComparator.isNewer("v1.0.0", "1.0.0"))
        assertFalse(VersionComparator.isNewer("v0.9.9", "1.0.0"))
    }

    @Test
    fun parsesGitHubReleaseWithApkAsset() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "html_url": "https://github.com/T3o46/AeroNotes/releases/tag/v1.1.0",
              "body": "Added RK4 ODE solver mode.",
              "assets": [
                {
                  "name": "AeroNotes-v1.1.0.apk",
                  "size": 18400000,
                  "browser_download_url": "https://github.com/T3o46/AeroNotes/releases/download/v1.1.0/AeroNotes-v1.1.0.apk"
                }
              ]
            }
        """.trimIndent()

        val result = GitHubReleaseParser.parseLatestRelease(json)
        assertTrue(result.isSuccess)
        val release = result.getOrThrow()
        assertEquals("v1.1.0", release.tagName)
        assertEquals("1.1.0", release.versionName)
        assertEquals("AeroNotes-v1.1.0.apk", release.apkFileName)
        assertEquals(18400000L, release.apkSizeBytes)
        assertTrue(release.apkDownloadUrl.endsWith(".apk"))
    }

    @Test
    fun failsWhenNoApkAssetAttached() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "body": "Source only",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://example.com/checksums.txt"
                }
              ]
            }
        """.trimIndent()

        val result = GitHubReleaseParser.parseLatestRelease(json)
        assertTrue(result.isFailure)
    }
}
