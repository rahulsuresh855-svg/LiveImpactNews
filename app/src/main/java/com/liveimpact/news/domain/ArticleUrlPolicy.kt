package com.liveimpact.news.domain

import java.net.URI
import java.util.Locale

object ArticleUrlPolicy {

    fun isAllowedInAppUrl(rawUrl: String?): Boolean {
        val uri = parseSafeUri(rawUrl) ?: return false
        return uri.scheme?.lowercase(Locale.ROOT) == "https"
    }

    fun isSafeExternalUrl(rawUrl: String?): Boolean {
        val uri = parseSafeUri(rawUrl) ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        return scheme == "https" || scheme == "http"
    }

    fun isCleartextHttpUrl(rawUrl: String?): Boolean {
        val uri = parseSafeUri(rawUrl) ?: return false
        return uri.scheme?.lowercase(Locale.ROOT) == "http"
    }

    private fun parseSafeUri(rawUrl: String?): URI? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        if (trimmed.any { it.isISOControl() || it.isWhitespace() }) return null
        return try {
            val uri = URI(trimmed)
            val host = uri.host
            if (host.isNullOrBlank()) null else uri
        } catch (_: Exception) {
            null
        }
    }
}
