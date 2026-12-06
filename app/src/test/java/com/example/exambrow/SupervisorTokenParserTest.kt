package com.example.exambrow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupervisorTokenParserTest {

    @Test
    fun `parses valid JSON verification responses`() {
        assertEquals(
            SupervisorTokenParser.VerificationResult.Valid,
            SupervisorTokenParser.parseVerificationResponse("""{"status":"success"}""")
        )
        assertEquals(
            SupervisorTokenParser.VerificationResult.Valid,
            SupervisorTokenParser.parseVerificationResponse("""{"valid":true,"message":"OK"}""")
        )
        assertEquals(
            SupervisorTokenParser.VerificationResult.Valid,
            SupervisorTokenParser.parseVerificationResponse("success")
        )
    }

    @Test
    fun `parses invalid JSON verification responses with optional message`() {
        val result = SupervisorTokenParser.parseVerificationResponse("""{"status":"error","message":"Token salah"}""")
        assertTrue(result is SupervisorTokenParser.VerificationResult.Invalid)
        assertEquals("Token salah", (result as SupervisorTokenParser.VerificationResult.Invalid).message)
    }

    @Test
    fun `returns parse error on malformed or empty response`() {
        assertTrue(SupervisorTokenParser.parseVerificationResponse("") is SupervisorTokenParser.VerificationResult.ParseError)
        assertTrue(SupervisorTokenParser.parseVerificationResponse("{broken") is SupervisorTokenParser.VerificationResult.ParseError)
    }

    @Test
    fun `parses fetched token from JSON flat, nested data, or plain text`() {
        assertEquals(
            "SMADA2026",
            SupervisorTokenParser.parseFetchedToken("""{"status":"success","token":"SMADA2026"}""")
        )
        assertEquals(
            "998877",
            SupervisorTokenParser.parseFetchedToken("""{"status":"ok","data":{"token":"998877"}}""")
        )
        assertEquals(
            "TOKEN123",
            SupervisorTokenParser.parseFetchedToken("TOKEN123")
        )
        assertNull(SupervisorTokenParser.parseFetchedToken("""{"status":"error","message":"denied"}"""))
        assertNull(SupervisorTokenParser.parseFetchedToken("<html><body>500 Error</body></html>"))
    }
}
