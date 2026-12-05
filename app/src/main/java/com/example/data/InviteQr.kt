package com.example.data

private val inviteTokenPattern = Regex("^[0-9a-fA-F]{64}$")

/** Accept only the raw one-time invitation token; never interpret QR contents as a URL. */
fun extractElimuInvitationCode(qrContent: String): String? {
    val token = qrContent.trim()
    return token.takeIf(inviteTokenPattern::matches)?.lowercase()
}
