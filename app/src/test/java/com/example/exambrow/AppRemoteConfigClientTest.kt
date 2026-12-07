package com.example.exambrow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRemoteConfigClientTest {

    private val defaultCbt = "http://cbt1.sman2tuban.sch.id"
    private val defaultToken = "http://piket.sman2tuban.sch.id/cbt/cek_token.php"

    @Test
    fun `buildGetConfigRpcUrl trims trailing slash cleanly`() {
        assertEquals(
            "https://example.supabase.co/rest/v1/rpc/get_app_remote_config",
            AppRemoteConfigClient.buildGetConfigRpcUrl("https://example.supabase.co/")
        )
    }

    @Test
    fun `isSafeHttpUrl accepts http and https and rejects unsafe schemes`() {
        assertTrue(AppRemoteConfigClient.isSafeHttpUrl("https://github.com/org/repo/releases/download/v1.1/app.apk"))
        assertTrue(AppRemoteConfigClient.isSafeHttpUrl("http://cbt1.sman2tuban.sch.id"))
        assertFalse(AppRemoteConfigClient.isSafeHttpUrl(""))
        assertFalse(AppRemoteConfigClient.isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(AppRemoteConfigClient.isSafeHttpUrl("file:///sdcard/app.apk"))
        assertFalse(AppRemoteConfigClient.isSafeHttpUrl("https://example.com/has space.apk"))
    }

    @Test
    fun `parseRemoteConfigResponse parses release and instant remote config fields`() {
        val raw = """
            {
              "latest_version_code": 3,
              "latest_version_name": "1.2",
              "min_supported_version_code": 2,
              "apk_download_url": "https://github.com/fr6382211-svg/cbt-smada-exambrow/releases/download/v1.2/ExamBrow-v1.2.apk",
              "release_notes": "Perbaikan reconnect",
              "force_update": false,
              "cbt_portal_url": "http://cbt2.sman2tuban.sch.id",
              "supervisor_token_url": "http://piket.sman2tuban.sch.id/cbt/cek_token_v2.php",
              "announcement_text": "Ujian dimulai pukul 07.30",
              "maintenance_mode": true,
              "maintenance_message": "Sinkronisasi server",
              "updated_at": "2026-12-07T06:00:00Z"
            }
        """.trimIndent()

        val parsed = AppRemoteConfigClient.parseRemoteConfigResponse(raw, defaultCbt, defaultToken)
        assertNotNull(parsed)
        assertEquals(3L, parsed!!.latestVersionCode)
        assertEquals("1.2", parsed.latestVersionName)
        assertEquals(2L, parsed.minSupportedVersionCode)
        assertEquals("http://cbt2.sman2tuban.sch.id", parsed.cbtPortalUrl)
        assertEquals("http://piket.sman2tuban.sch.id/cbt/cek_token_v2.php", parsed.supervisorTokenUrl)
        assertEquals("Ujian dimulai pukul 07.30", parsed.announcementText)
        assertTrue(parsed.maintenanceMode)
        assertEquals("Sinkronisasi server", parsed.maintenanceMessage)
    }

    @Test
    fun `parseRemoteConfigResponse returns null for PostgREST PGRST202 error and falls back on unsafe URLs`() {
        val pgrstError = """{"code":"PGRST202","message":"Could not find function"}"""
        assertNull(AppRemoteConfigClient.parseRemoteConfigResponse(pgrstError, defaultCbt, defaultToken))

        val unsafeUrls = """
            {
              "latest_version_code": 2,
              "latest_version_name": "1.1",
              "apk_download_url": "javascript:evil()",
              "cbt_portal_url": "file:///etc/hosts",
              "supervisor_token_url": ""
            }
        """.trimIndent()
        val parsed = AppRemoteConfigClient.parseRemoteConfigResponse(unsafeUrls, defaultCbt, defaultToken)!!
        assertEquals("", parsed.apkDownloadUrl)
        assertEquals(defaultCbt, parsed.cbtPortalUrl)
        assertEquals(defaultToken, parsed.supervisorTokenUrl)
    }

    @Test
    fun `evaluateUpdateRequirement distinguishes NONE, OPTIONAL, and REQUIRED`() {
        val base = AppRemoteConfigClient.RemoteConfig(
            latestVersionCode = 3L,
            latestVersionName = "1.2",
            minSupportedVersionCode = 2L,
            apkDownloadUrl = "https://example.com/exambrow.apk",
            releaseNotes = "",
            forceUpdate = false,
            cbtPortalUrl = defaultCbt,
            supervisorTokenUrl = defaultToken,
            announcementText = "",
            maintenanceMode = false,
            maintenanceMessage = "Maintenance",
            updatedAt = ""
        )

        assertEquals(AppRemoteConfigClient.UpdateRequirement.REQUIRED, AppRemoteConfigClient.evaluateUpdateRequirement(1L, base))
        assertEquals(AppRemoteConfigClient.UpdateRequirement.OPTIONAL, AppRemoteConfigClient.evaluateUpdateRequirement(2L, base))
        assertEquals(AppRemoteConfigClient.UpdateRequirement.NONE, AppRemoteConfigClient.evaluateUpdateRequirement(3L, base))
        assertEquals(
            AppRemoteConfigClient.UpdateRequirement.REQUIRED,
            AppRemoteConfigClient.evaluateUpdateRequirement(2L, base.copy(forceUpdate = true))
        )
        assertEquals(
            AppRemoteConfigClient.UpdateRequirement.NONE,
            AppRemoteConfigClient.evaluateUpdateRequirement(1L, base.copy(apkDownloadUrl = ""))
        )
    }

    @Test
    fun `isValidApkMagicHeader verifies PK zip signature`() {
        assertTrue(AppRemoteConfigClient.isValidApkMagicHeader(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14), 5))
        assertFalse(AppRemoteConfigClient.isValidApkMagicHeader("<!DOCTYPE html>".toByteArray(), 15))
        assertFalse(AppRemoteConfigClient.isValidApkMagicHeader(byteArrayOf(0x50, 0x4B), 2))
    }
}
