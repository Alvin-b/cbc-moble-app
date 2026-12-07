package com.example

import com.example.data.extractElimuBaseUrl
import com.example.data.extractElimuInvitationCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InviteQrTest {
    private val code = "a1".repeat(32)

    @Test
    fun acceptsOnlyARawHexTokenAndNormalizesCase() {
        assertEquals(code, extractElimuInvitationCode(code.uppercase()))
        assertEquals(code, extractElimuInvitationCode(" $code "))
    }

    @Test
    fun rejectsUrlsAndUnrecognizedOrMalformedQrContents() {
        assertNull(extractElimuInvitationCode("ELIMUTRACK-INVITE:$code"))
        assertNull(extractElimuInvitationCode("short"))
        assertNull(extractElimuInvitationCode("OTHERAPP:INVITE:$code"))
        assertNull(extractElimuInvitationCode("https://example.test/page?return=$code"))
    }

    @Test
    fun acceptsTokenInInvitationQueryOrPath() {
        assertEquals(code, extractElimuInvitationCode("https://school.example/invite?code=$code"))
        assertEquals(code, extractElimuInvitationCode("https://school.example/teacher/invite/$code"))
    }

    @Test
    fun extractsBackendOriginFromInvitationLink() {
        assertEquals("https://school.example", extractElimuBaseUrl("https://school.example/invite?code=$code"))
        assertEquals("https://portal.school.ke:8443", extractElimuBaseUrl("https://portal.school.ke:8443/teacher/invite/$code"))
        assertNull(extractElimuBaseUrl(code))
    }
}
