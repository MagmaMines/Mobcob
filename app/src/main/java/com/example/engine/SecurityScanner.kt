package com.example.engine

import android.net.Uri
import java.util.Locale

enum class RiskLevel { SAFE, CAUTION, DANGER }

data class SecurityAssessment(
    val level: RiskLevel,
    val summary: String,
    val reasons: List<String> = emptyList(),
    val tags: List<String> = emptyList()
)

/**
 * On-device heuristic malware, phishing, tracker, and download scanner.
 * Evaluates transport safety, look-alike domains, obfuscated links, data URLs,
 * and dangerous executables locally without sending browsing history to third-party servers.
 */
object SecurityScanner {

    private val DANGEROUS_EXTENSIONS = setOf(
        "apk", "aab", "exe", "msi", "bat", "cmd", "scr", "ps1", "vbs",
        "js", "jse", "jar", "sh", "dex", "so", "dmg", "pkg", "iso", "com", "pif", "elf"
    )
    private val ARCHIVE_EXTENSIONS = setOf("zip", "rar", "7z", "tar", "gz", "tgz")
    private val KNOWN_SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "rb.gy", "is.gd", "cutt.ly", "shorturl.at", "ow.ly"
    )
    private val PHISHING_KEYWORDS = listOf(
        "login", "signin", "verify", "secure-account", "update-account",
        "password", "wallet", "banking", "paypal", "appleid", "google-verify",
        "microsoft-login", "netflix-bill", "amazon-verify", "free-gift", "claim-prize",
        "metamask", "seed-phrase", "crypto-airdrop", "urgent-suspend"
    )
    private val TRUSTED_BRAND_DOMAINS = setOf(
        "google.com", "accounts.google.com", "youtube.com", "apple.com", "icloud.com",
        "microsoft.com", "microsoftonline.com", "live.com", "office.com", "office365.com",
        "outlook.com", "windows.net", "azure.com", "msn.com", "bing.com",
        "github.com", "githubassets.com", "githubusercontent.com", "gitlab.com",
        "paypal.com", "amazon.com", "netflix.com", "stripe.com",
        "wikipedia.org", "mozilla.org", "mozilla.net", "firefox.com",
        "duckduckgo.com", "brave.com", "startpage.com", "cloudflare.com",
        "stackblitz.com", "webcontainer.io", "webcontainers.io", "vercel.app", "netlify.app",
        "reddit.com", "discord.com", "twitch.tv", "spotify.com", "openai.com"
    )
    private val TRACKING_PARAMS = setOf(
        "fbclid", "gclid", "dclid", "msclkid", "ttclid", "yclid",
        "igshid", "mc_eid", "oly_anon_id", "mkt_tok"
    )
    private val DECOY_EXTENSIONS = hashSetOf("pdf", "jpg", "jpeg", "png", "mp4", "mp3", "doc", "docx", "txt", "zip")
    private val IP_REGEX = Regex("^(\\d{1,3}\\.){3}\\d{1,3}$")

    data class PermissionProbeVerdict(
        val isSuspicious: Boolean,
        val level: RiskLevel,
        val reason: String = ""
    )

    private data class PermissionProbeRecord(
        val types: MutableSet<String> = mutableSetOf(),
        var lastSeenMs: Long = 0L
    )

    private val recentPermissionProbes = java.util.concurrent.ConcurrentHashMap<String, PermissionProbeRecord>()

    fun clearPermissionProbeHistory() {
        recentPermissionProbes.clear()
    }

    /**
     * Evaluates runtime hardware/sensor/location permission requests based on **behavior**
     * rather than domain name or TLD:
     * - Cross-origin / third-party frame mismatch probing sensitive hardware
     * - Insecure HTTP page requesting camera, mic, or location
     * - Rapid multi-permission burst from the same origin within 30 seconds
     */
    fun assessPermissionProbe(
        requestingOriginUrl: String,
        topLevelPageUrl: String,
        permissionType: String,
        nowMs: Long = System.currentTimeMillis()
    ): PermissionProbeVerdict {
        val reqUri = runCatching { Uri.parse(requestingOriginUrl) }.getOrNull()
        val pageUri = runCatching { Uri.parse(topLevelPageUrl) }.getOrNull()
        val reqHost = reqUri?.host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty()
        val pageHost = pageUri?.host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty()
        val reqScheme = reqUri?.scheme?.lowercase(Locale.US).orEmpty()

        if (reqScheme == "http" && !UrlHelper.isLocalhostUrl(requestingOriginUrl)) {
            return PermissionProbeVerdict(
                isSuspicious = true,
                level = RiskLevel.DANGER,
                reason = "Unencrypted HTTP page requested $permissionType access"
            )
        }

        if (pageHost.isNotBlank() && reqHost.isNotBlank() && !isSameRegistrableSite(reqHost, pageHost)) {
            return PermissionProbeVerdict(
                isSuspicious = true,
                level = RiskLevel.CAUTION,
                reason = "Third-party embedded frame ($reqHost) requested $permissionType on $pageHost"
            )
        }

        val trackHost = reqHost.ifBlank { pageHost }
        if (trackHost.isNotBlank()) {
            val rec = recentPermissionProbes.getOrPut(trackHost) { PermissionProbeRecord() }
            synchronized(rec) {
                if (nowMs - rec.lastSeenMs > 30_000L) {
                    rec.types.clear()
                }
                rec.types.add(permissionType)
                rec.lastSeenMs = nowMs
                if (rec.types.size >= 2) {
                    return PermissionProbeVerdict(
                        isSuspicious = true,
                        level = RiskLevel.CAUTION,
                        reason = "Requested multiple hardware permissions rapidly (${rec.types.joinToString(", ")})"
                    )
                }
            }
        }

        return PermissionProbeVerdict(isSuspicious = false, level = RiskLevel.SAFE)
    }

    private fun isSameRegistrableSite(hostA: String, hostB: String): Boolean {
        if (hostA == hostB) return true
        val regA = hostA.split('.').takeLast(2).joinToString(".")
        val regB = hostB.split('.').takeLast(2).joinToString(".")
        return regA.isNotBlank() && regA == regB
    }

    fun scanUrl(url: String, blockedTrackerCount: Int = 0): SecurityAssessment {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || UrlHelper.isInternalUrl(trimmed)) {
            return SecurityAssessment(
                level = RiskLevel.SAFE,
                summary = "Mobcob internal page · Safe",
                tags = listOf("Verified local")
            )
        }
        if (UrlHelper.isLocalhostUrl(trimmed)) {
            return SecurityAssessment(
                level = RiskLevel.SAFE,
                summary = "Local developer server",
                tags = listOf("Localhost")
            )
        }
        if (trimmed.startsWith("file://", ignoreCase = true)) {
            return SecurityAssessment(
                level = RiskLevel.SAFE,
                summary = "Saved offline on device",
                tags = listOf("Offline")
            )
        }

        val reasons = mutableListOf<String>()
        val tags = mutableListOf<String>()
        var score = 0

        val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
        val scheme = uri?.scheme?.lowercase(Locale.US).orEmpty()
        val host = uri?.host?.lowercase(Locale.US).orEmpty()
        val path = uri?.path?.lowercase(Locale.US).orEmpty()
        val rawLower = trimmed.lowercase(Locale.US)

        if (scheme == "data" && rawLower.contains("text/html")) {
            score += 4
            reasons.add("Embedded data:HTML payload can spoof login pages offline.")
            tags.add("Data payload")
        }

        if (scheme == "http") {
            score += 2
            reasons.add("Unencrypted HTTP connection — traffic and IP metadata are exposed.")
            tags.add("Insecure HTTP")
        }

        if (uri?.userInfo != null || trimmed.substringBefore("/", trimmed).contains("@")) {
            score += 4
            reasons.add("URL contains '@' spoof pattern hiding the real destination.")
            tags.add("Spoof pattern")
        }

        if (host.contains("xn--")) {
            score += 3
            reasons.add("Uses international punycode characters (possible look-alike site).")
            tags.add("Look-alike host")
        }

        if (IP_REGEX.matches(host)) {
            score += 2
            reasons.add("Connects directly to a numeric IP address instead of a verified domain.")
            tags.add("Raw IP")
        }

        if (host in KNOWN_SHORTENERS) {
            score += 2
            reasons.add("Link shortener ($host) hides final destination before redirect.")
            tags.add("Shortener")
        }

        val isOfficial = TRUSTED_BRAND_DOMAINS.any { host == it || host.endsWith(".$it") }
        if (!isOfficial) {
            val matchedKeywords = PHISHING_KEYWORDS.filter { rawLower.contains(it) }
            val matchedKw = matchedKeywords.firstOrNull()
            // Flag credential-harvesting combinations (2+ keywords) or sensitive auth words over insecure/spoofed transports,
            // never single normal keywords on clean HTTPS indie domains or deep CDN/SaaS subdomains.
            if (matchedKeywords.size >= 2 || (matchedKw != null && (scheme == "http" || host.contains("xn--") || IP_REGEX.matches(host)))) {
                score += if (matchedKeywords.size >= 2) 4 else 3
                reasons.add("Contains credential phishing pattern (${matchedKeywords.take(3).joinToString(", ")}) on an unverified host.")
                tags.add("Phishing risk")
            }
        }

        if (trimmed.length > 600 && Regex("%[0-9a-f]{2}").findAll(rawLower).count() >= 12) {
            score += 2
            reasons.add("Very long heavily encoded URL (unusual encoding pattern).")
            tags.add("Encoded URL")
        }

        val queryKeys = runCatching { uri?.queryParameterNames.orEmpty() }.getOrDefault(emptySet())
        val trackerParamCount = queryKeys.count { k ->
            val lk = k.lowercase(Locale.US)
            lk in TRACKING_PARAMS || lk.startsWith("utm_")
        }
        if (trackerParamCount >= 2) {
            tags.add("$trackerParamCount trackers")
            reasons.add("Link carries $trackerParamCount tracking parameters.")
            if (score == 0) score += 1
        }

        if (blockedTrackerCount > 0) {
            tags.add("$blockedTrackerCount blocked")
        }

        val ext = path.substringAfterLast('.', "").takeIf { path.contains('.') }.orEmpty()
        if (ext in DANGEROUS_EXTENSIONS) {
            score += 3
            reasons.add("Points directly to an executable or installable file (.$ext).")
            tags.add(".$ext file")
        }

        return when {
            score >= 4 -> SecurityAssessment(RiskLevel.DANGER, "Caution: possible phishing or unsafe link", reasons, tags)
            score >= 2 -> SecurityAssessment(RiskLevel.CAUTION, "Unusual link pattern detected", reasons, tags)
            else -> SecurityAssessment(RiskLevel.SAFE, "Connection looks safe", reasons, tags)
        }
    }

    fun scanDownload(url: String, fileName: String, mimeType: String = ""): SecurityAssessment {
        val base = scanUrl(url)
        val reasons = base.reasons.toMutableList()
        val tags = base.tags.toMutableList()
        var score = when (base.level) {
            RiskLevel.DANGER -> 4
            RiskLevel.CAUTION -> 2
            RiskLevel.SAFE -> 0
        }

        val cleanName = fileName.trim().lowercase(Locale.US)
        val parts = cleanName.split('.').filter { it.isNotBlank() }
        val ext = if (parts.size >= 2) parts.last() else ""

        if (parts.size >= 3) {
            val prev = parts[parts.size - 2]
            if (ext in DANGEROUS_EXTENSIONS && prev in DECOY_EXTENSIONS) {
                score += 4
                reasons.add("Disguised double extension (.$prev.$ext) — common malware trick.")
                tags.add("Double ext")
            }
        }

        if (ext in DANGEROUS_EXTENSIONS) {
            score += if (ext in setOf("apk", "aab", "exe", "msi", "sh", "bat", "dex", "elf")) 3 else 2
            reasons.add("File type .$ext can execute code or install packages. Verify the publisher first.")
            if (".$ext file" !in tags) tags.add(".$ext file")
        } else if (ext in ARCHIVE_EXTENSIONS) {
            score += 1
            tags.add("Archive .$ext")
        }

        val mime = mimeType.lowercase(Locale.US)
        if (mime.contains("android.package-archive") || mime.contains("x-msdownload") || mime.contains("x-sh") || mime.contains("x-executable")) {
            if (score < 3) score += 2
            if (reasons.none { it.contains("execute code") }) {
                reasons.add("Server labels this download as an executable package.")
            }
        }

        if (url.startsWith("http://", ignoreCase = true) && !UrlHelper.isLocalhostUrl(url)) {
            if (score < 2) score = 2
            if (reasons.none { it.contains("Unencrypted HTTP") }) {
                reasons.add("Download uses insecure HTTP — file could be tampered in transit.")
            }
        }

        return when {
            score >= 4 -> SecurityAssessment(RiskLevel.DANGER, "High risk file · Scan before opening", reasons.distinct(), tags.distinct())
            score >= 2 -> SecurityAssessment(RiskLevel.CAUTION, "Caution before opening", reasons.distinct(), tags.distinct())
            else -> SecurityAssessment(RiskLevel.SAFE, "Checked · No obvious malware risk", reasons.distinct(), tags.distinct())
        }
    }
}
