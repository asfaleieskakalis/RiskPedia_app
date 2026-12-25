package com.example.data

import android.net.Uri
import java.util.Locale

object UrlSanitizer {

    private val blockedSchemes = setOf("javascript", "file", "content", "data", "blob", "about", "intent")
    private val externalActionSchemes = setOf("tel", "mailto", "geo", "sms")
    private val hostPattern = Regex("^[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+$")

    /**
     * Validates and normalizes user-entered website input to a strict HTTPS URL.
     * Returns null if the input uses a disallowed scheme or an invalid domain/host.
     */
    fun normalizeWebsiteUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            return null
        }

        val lower = trimmed.lowercase(Locale.ROOT)
        if (blockedSchemes.any { lower.startsWith("$it:") }) {
            return null
        }

        val candidate = when {
            lower.startsWith("https://") -> trimmed
            lower.startsWith("http://") -> "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
            trimmed.contains("://") -> return null
            else -> "https://$trimmed"
        }

        val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase(Locale.ROOT)
        val host = parsed.host?.lowercase(Locale.ROOT)?.trimEnd('.')

        if (scheme != "https" || host.isNullOrBlank()) {
            return null
        }

        // Disallow loopback/local metadata hosts for user-supplied public website URLs
        if (host == "localhost" || host == "127.0.0.1" || host == "169.254.169.254" || host == "0.0.0.0") {
            return null
        }

        if (!hostPattern.matches(host)) {
            return null
        }

        return parsed.toString()
    }

    fun isWebUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase(Locale.ROOT) }.getOrNull()
        return scheme == "https" || scheme == "http"
    }

    fun isBlockedScheme(url: String?): Boolean {
        if (url.isNullOrBlank()) return true
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase(Locale.ROOT) }.getOrNull()
        return scheme == null || scheme in blockedSchemes
    }

    fun isExternalActionScheme(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase(Locale.ROOT) }.getOrNull()
        return scheme != null && scheme in externalActionSchemes
    }

    fun isSameDomain(homeUrl: String, targetUrl: String): Boolean {
        val homeHost = extractCleanHost(homeUrl) ?: return false
        val targetHost = extractCleanHost(targetUrl) ?: return false
        return targetHost == homeHost || targetHost.endsWith(".$homeHost")
    }

    fun extractDisplayHost(url: String): String {
        return extractCleanHost(url) ?: url
    }

    private fun extractCleanHost(url: String): String? {
        val host = runCatching { Uri.parse(url).host?.lowercase(Locale.ROOT) }.getOrNull()
        return host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
    }
}
