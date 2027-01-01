package com.example.engine

import android.net.Uri
import android.util.Patterns
import com.example.data.MOBCOB_DIAGNOSTICS_URL
import com.example.data.MOBCOB_DOCS_URL
import com.example.data.MOBCOB_HOME_URL
import com.example.data.MOBCOB_PYTHON_URL
import com.example.data.SearchEngine
import java.net.URLEncoder

object UrlHelper {

    private val HOST_REGEX = Regex("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(/.*)?$")
    private val SANITIZE_FILENAME_REGEX = Regex("[^A-Za-z0-9._-]")
    private val SAFE_WEB_SCHEMES = hashSetOf("http", "https", "file", "about", "data", "blob", "javascript")

    fun isInternalUrl(url: String): Boolean {
        return url == MOBCOB_HOME_URL ||
            url == MOBCOB_PYTHON_URL ||
            url == MOBCOB_DIAGNOSTICS_URL ||
            url == MOBCOB_DOCS_URL ||
            url.startsWith("mobcob://")
    }

    private fun isPrivateOrLoopbackIp(host: String): Boolean {
        if (host == "0.0.0.0" || host == "::1" || host == "[::1]") return true
        val parts = host.split('.')
        if (parts.size != 4) return false
        val a = parts[0].toIntOrNull() ?: return false
        val b = parts[1].toIntOrNull() ?: return false
        val c = parts[2].toIntOrNull() ?: return false
        val d = parts[3].toIntOrNull() ?: return false
        if (a !in 0..255 || b !in 0..255 || c !in 0..255 || d !in 0..255) return false
        return a == 127 ||
            a == 10 ||
            (a == 192 && b == 168) ||
            (a == 172 && b in 16..31)
    }

    fun isLocalhostUrl(url: String): Boolean {
        val host = extractHost(url)
        if (host.isBlank()) return false
        return host == "localhost" ||
            host.endsWith(".localhost") ||
            host.endsWith(".local") ||
            isPrivateOrLoopbackIp(host)
    }

    fun isSecureUrl(url: String): Boolean {
        return url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("mobcob://", ignoreCase = true) ||
            url.startsWith("file://", ignoreCase = true)
    }

    fun isInsecureHttp(url: String): Boolean {
        return url.startsWith("http://", ignoreCase = true) && !isLocalhostUrl(url)
    }

    fun upgradeToHttps(url: String): String {
        return if (url.startsWith("http://", ignoreCase = true)) {
            "https://" + url.substring(7)
        } else {
            url
        }
    }

    fun resolveUserInput(
        rawInput: String,
        searchEngineId: String,
        customSearchTemplate: String = "https://duckduckgo.com/?q=%s",
        httpsOnly: Boolean = true
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return MOBCOB_HOME_URL

        val lower = trimmed.lowercase()
        if (lower == "mobcob://home" || lower == "home") return MOBCOB_HOME_URL
        if (lower == "mobcob://python" || lower == "python") return MOBCOB_PYTHON_URL
        if (lower == "mobcob://diagnostics" || lower == "mobcob://apis") return MOBCOB_DIAGNOSTICS_URL
        if (lower == "mobcob://docs" || lower == "docs") return MOBCOB_DOCS_URL

        if (lower.startsWith("mobcob://") ||
            lower.startsWith("file://") ||
            lower.startsWith("about:")
        ) {
            return trimmed
        }

        if (lower.startsWith("https://")) return trimmed
        if (lower.startsWith("http://")) {
            return if (httpsOnly && !isLocalhostUrl(trimmed)) {
                upgradeToHttps(trimmed)
            } else {
                trimmed
            }
        }

        val hasSpaces = trimmed.contains(' ')
        val hostCandidate = lower.substringBefore('/').substringBefore(':')
        if (!hasSpaces && (
                hostCandidate == "localhost" ||
                    hostCandidate.endsWith(".localhost") ||
                    hostCandidate.endsWith(".local") ||
                    isPrivateOrLoopbackIp(hostCandidate)
                )
        ) {
            return "http://$trimmed"
        }

        if (!hasSpaces && (
                Patterns.WEB_URL.matcher(trimmed).matches() ||
                    Patterns.IP_ADDRESS.matcher(trimmed.substringBefore('/')).matches()
                )
        ) {
            return "https://$trimmed"
        }

        val template = if (searchEngineId == SearchEngine.CUSTOM.id && customSearchTemplate.contains("%s")) {
            customSearchTemplate
        } else {
            (SearchEngine.entries.firstOrNull { it.id == searchEngineId } ?: SearchEngine.DUCKDUCKGO).queryTemplate
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return if (template.contains("%s")) template.replace("%s", encoded) else "$template$encoded"
    }

    fun buildSearchUrl(
        query: String,
        searchEngineId: String,
        customSearchTemplate: String
    ): String {
        val template = if (searchEngineId == SearchEngine.CUSTOM.id && customSearchTemplate.contains("%s")) {
            customSearchTemplate
        } else {
            (SearchEngine.entries.firstOrNull { it.id == searchEngineId } ?: SearchEngine.DUCKDUCKGO).queryTemplate
        }
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return if (template.contains("%s")) template.replace("%s", encoded) else "$template$encoded"
    }

    fun displayHost(url: String): String {
        return when {
            url == MOBCOB_HOME_URL -> "Start Page"
            url == MOBCOB_PYTHON_URL -> "mobcob://python"
            url == MOBCOB_DIAGNOSTICS_URL -> "mobcob://diagnostics"
            url == MOBCOB_DOCS_URL -> "mobcob://docs"
            url.startsWith("file://") && url.endsWith(".mht") -> "Offline Archive"
            else -> runCatching {
                val uri = Uri.parse(url)
                (uri.host ?: url).removePrefix("www.")
            }.getOrDefault(url)
        }
    }

    fun extractHost(url: String): String {
        return runCatching {
            Uri.parse(url).host?.lowercase().orEmpty()
        }.getOrDefault("")
    }

    fun looksLikeHost(input: String): Boolean {
        val t = input.trim()
        if (t.isEmpty() || t.contains(' ')) return false
        return t.contains('.') && HOST_REGEX.matches(t)
    }

    fun initialLetter(title: String, url: String): String {
        val candidate = when {
            url == MOBCOB_HOME_URL -> "M"
            url == MOBCOB_PYTHON_URL -> "P"
            title.isNotBlank() && title != "Start Page" -> title.trim()
            else -> displayHost(url)
        }
        return candidate.firstOrNull()?.uppercaseChar()?.toString() ?: "M"
    }

    fun isSafeWebScheme(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        return scheme in SAFE_WEB_SCHEMES
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }

    fun sanitizeFileName(raw: String): String {
        return raw.replace(SANITIZE_FILENAME_REGEX, "_")
            .take(64)
            .ifBlank { "mobcob_page" }
    }

    private val TRACKING_PARAM_PREFIXES = listOf("utm_", "mc_", "pk_", "ga_", "vero_")
    private val TRACKING_PARAM_KEYS = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid",
        "igshid", "si", "ref_src", "ref_url", "spm", "hsCtaTracking", "_hsenc", "_hsmi",
        "mkt_tok", "trk", "oly_anon_id", "oly_enc_id", "rb_clickid", "s_kwcid"
    )

    fun stripTrackingParams(url: String): String {
        if (!url.contains('?')) return url
        return runCatching {
            val uri = Uri.parse(url)
            val params = uri.queryParameterNames
            if (params.isEmpty()) return url
            val kept = params.filter { key ->
                val lower = key.lowercase()
                lower !in TRACKING_PARAM_KEYS && TRACKING_PARAM_PREFIXES.none { lower.startsWith(it) }
            }
            if (kept.size == params.size) return url
            val builder = uri.buildUpon().clearQuery()
            for (k in kept) {
                for (v in uri.getQueryParameters(k)) {
                    builder.appendQueryParameter(k, v)
                }
            }
            builder.build().toString()
        }.getOrDefault(url)
    }
}
