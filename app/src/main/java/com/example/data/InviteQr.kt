package com.example.data

private val inviteTokenPattern = Regex("^[0-9a-fA-F]{64}$")
private val invitePathPattern = Regex("(?:^|/)invite/([0-9a-fA-F]{64})/?$", RegexOption.IGNORE_CASE)

/** Accept a raw token or a conventional invitation link, extracting only a strict token. */
fun extractElimuInvitationCode(qrContent: String): String? {
    val token = qrContent.trim()
    if (inviteTokenPattern.matches(token)) return token.lowercase()
    val uri = runCatching { java.net.URI(token) }.getOrNull() ?: return null
    if (uri.scheme !in setOf("https", "http") || uri.host.isNullOrBlank()) return null
    val queryCode = uri.rawQuery.orEmpty().split('&').mapNotNull { part ->
        val pair = part.split('=', limit = 2)
        val key = java.net.URLDecoder.decode(pair[0], Charsets.UTF_8.name())
        val value = pair.getOrNull(1)?.let { java.net.URLDecoder.decode(it, Charsets.UTF_8.name()) }
        value?.takeIf { key.equals("code", true) || key.equals("invite", true) || key.equals("token", true) }
    }.firstOrNull()
    val candidate = queryCode ?: invitePathPattern.find(uri.path.orEmpty())?.groupValues?.getOrNull(1)
    return candidate?.takeIf(inviteTokenPattern::matches)?.lowercase()
}

/** Extract the backend scheme://host[:port] origin from an invitation link QR, if valid. */
fun extractElimuBaseUrl(qrContent: String): String? {
    val uri = runCatching { java.net.URI(qrContent.trim()) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    val host = uri.host?.lowercase() ?: return null
    if (scheme !in setOf("https", "http") || host.isBlank()) return null
    return buildString {
        append(scheme)
        append("://")
        append(host)
        if (uri.port != -1) {
            append(":")
            append(uri.port)
        }
    }
}
