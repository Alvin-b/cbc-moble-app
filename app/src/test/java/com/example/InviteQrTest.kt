package com.example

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
        assertNull(extractElimuInvitationCode("https://example.test/invite?code=$code"))
        assertNull(extractElimuInvitationCode("ELIMUTRACK-INVITE:$code"))
        assertNull(extractElimuInvitationCode("short"))
        assertNull(extractElimuInvitationCode("OTHERAPP:INVITE:$code"))
    }
}
