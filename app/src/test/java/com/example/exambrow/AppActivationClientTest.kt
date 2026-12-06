package com.example.exambrow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppActivationClientTest {

    @Test
    fun `builds Supabase RPC URL cleanly regardless of trailing slash`() {
        assertEquals(
            "https://ylzsoqjzmwfeggmjfzdp.supabase.co/rest/v1/rpc/verify_device_activation",
            AppActivationClient.buildVerifyRpcUrl("https://ylzsoqjzmwfeggmjfzdp.supabase.co/")
        )
        assertEquals(
            "https://ylzsoqjzmwfeggmjfzdp.supabase.co/rest/v1/rpc/verify_device_activation",
            AppActivationClient.buildVerifyRpcUrl("https://ylzsoqjzmwfeggmjfzdp.supabase.co")
        )
    }

    @Test
    fun `builds normalized JSON payload for verify_device_activation RPC`() {
        val json = AppActivationClient.buildVerifyRequestJson(
            tokenCode = " vhw4f ",
            deviceId = "abc123456789",
            deviceModel = "Samsung SM-A546E",
            appVersion = "1.0"
        )
        assertTrue(json.contains("\"p_token\":\"VHW4F\""))
        assertTrue(json.contains("\"p_device_id\":\"abc123456789\""))
        assertTrue(json.contains("\"p_device_model\":\"Samsung SM-A546E\""))
        assertTrue(json.contains("\"p_app_version\":\"1.0\""))
    }

    @Test
    fun `parses valid, rejected, and missing-schema responses`() {
        val success = AppActivationClient.parseVerifyResponse(
            """{"valid":true,"status":"activated","device_id":"dev-1","activated_at":"2026-12-06T08:00:00Z","message":"Perangkat berhasil diverifikasi permanen."}"""
        )
        assertTrue(success is AppActivationClient.ActivationResult.Success)
        assertEquals("dev-1", (success as AppActivationClient.ActivationResult.Success).deviceId)
        assertEquals("2026-12-06T08:00:00Z", success.activatedAt)

        val rejected = AppActivationClient.parseVerifyResponse(
            """{"valid":false,"status":"invalid_token","message":"Kode verifikasi salah"}"""
        )
        assertTrue(rejected is AppActivationClient.ActivationResult.Rejected)
        assertEquals("Kode verifikasi salah", (rejected as AppActivationClient.ActivationResult.Rejected).message)

        val missingRpc = AppActivationClient.parseVerifyResponse(
            """{"code":"PGRST202","message":"Could not find the function"}"""
        )
        assertTrue(missingRpc is AppActivationClient.ActivationResult.ServerError)
        assertEquals("PGRST202", (missingRpc as AppActivationClient.ActivationResult.ServerError).code)
    }

    @Test
    fun `device activation proof is bound to deviceId`() {
        val proofA = DeviceActivationStore.computeProof("device-A", "VHW4F", "2026-12-06T08:00:00Z")
        val proofASame = DeviceActivationStore.computeProof("device-A", "vhw4f", "2026-12-06T08:00:00Z")
        val proofB = DeviceActivationStore.computeProof("device-B", "VHW4F", "2026-12-06T08:00:00Z")

        assertEquals(proofA, proofASame)
        assertNotEquals(proofA, proofB)
        assertEquals(64, proofA.length)
    }

    @Test
    fun `formats short device id cleanly`() {
        assertEquals("ABCD-6789", AppActivationClient.formatShortDeviceId("abcd123456789"))
        assertEquals("DEV123", AppActivationClient.formatShortDeviceId("dev123"))
    }

    @Test
    fun `builds and parses check_device_status RPC responses for Active, Revoked, and NotFound`() {
        assertEquals(
            "https://ylzsoqjzmwfeggmjfzdp.supabase.co/rest/v1/rpc/check_device_status",
            AppActivationClient.buildCheckStatusRpcUrl("https://ylzsoqjzmwfeggmjfzdp.supabase.co/")
        )
        assertEquals(
            """{"p_device_id":"dev-1"}""",
            AppActivationClient.buildCheckStatusRequestJson(" dev-1 ")
        )

        val active = AppActivationClient.parseDeviceStatusResponse(
            """{"exists":true,"activated":true,"revoked":false,"activated_at":"2026-12-06T08:00:00Z","device_label":"Lab 1"}"""
        )
        assertTrue(active is AppActivationClient.DeviceStatusResult.Active)
        assertEquals("Lab 1", (active as AppActivationClient.DeviceStatusResult.Active).deviceLabel)

        val revoked = AppActivationClient.parseDeviceStatusResponse(
            """{"exists":true,"activated":false,"revoked":true,"message":"Diblokir admin"}"""
        )
        assertTrue(revoked is AppActivationClient.DeviceStatusResult.Revoked)
        assertEquals("Diblokir admin", (revoked as AppActivationClient.DeviceStatusResult.Revoked).message)

        val deleted = AppActivationClient.parseDeviceStatusResponse(
            """{"exists":false,"activated":false,"revoked":false,"message":"Dihapus admin"}"""
        )
        assertTrue(deleted is AppActivationClient.DeviceStatusResult.NotFound)
    }
}
