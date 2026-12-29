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
 * On-device heuristic safety scanner for URLs, trackers, and downloads.
 * Honest local pattern analysis (does not claim cloud antivirus signatures).
 */
object SecurityScanner {

    private val DANGEROUS_EXTENSIONS = setOf(
        "apk", "aab", "exe", "msi", "bat", "cmd", "scr", "ps1", "vbs",
        "js", "jse", "jar", "sh", "dex", "so", "dmg", "pkg", "iso", "com", "pif"
    )
    private val ARCHIVE_EXTENSIONS = setOf("zip", "rar", "7z", "tar", "gz", "tgz")
    private val RISKY_TLDS = setOf(
        ".zip", ".mov", ".tk", ".ml", ".ga", ".cf", ".gq",
        ".top", ".click", ".work", ".loan", ".rest", ".cfd", ".buzz", ".xyz"
    )
    private val PHISHING_KEYWORDS = listOf(
        "login", "signin", "verify", "secure-account", "update-account",
        "password", "wallet", "banking", "paypal", "appleid", "google-verify",
        "microsoft-login", "netflix-bill", "amazon-verify", "free-gift", "claim-prize"
    )
    private val TRUSTED_BRAND_DOMAINS = setOf(
        "google.com", "youtube.com", "apple.com", "microsoft.com",
        "github.com", "paypal.com", "amazon.com", "netflix.com",
        "wikipedia.org", "mozilla.org", "duckduckgo.com", "brave.com"
    )
    private val TRACKING_PARAMS = setOf(
        "fbclid", "gclid", "dclid", "msclkid", "ttclid", "yclid",
        "igshid", "mc_eid", "oly_anon_id", "mkt_tok"
    )
    private val IP_REGEX = Regex("^(\\d{1,3}\\.){3}\\d{1,3}$")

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

        // 1. Transport security
        if (scheme == "http") {
            score += 2
            reasons.add("Unencrypted HTTP connection — data can be intercepted.")
            tags.add("Insecure HTTP")
        }

        // 2. Credential spoof via '@' in authority
        if (uri?.userInfo != null || trimmed.substringBefore("/", trimmed).contains("@")) {
            score += 4
            reasons.add("URL contains '@' spoof pattern hiding the real destination.")
            tags.add("Spoof pattern")
        }

        // 3. Punycode / look-alike domain
        if (host.contains("xn--")) {
            score += 3
            reasons.add("Uses international punycode characters (possible look-alike site).")
            tags.add("Look-alike host")
        }

        // 4. Raw IP host
        if (IP_REGEX.matches(host)) {
            score += 2
            reasons.add("Connects directly to a numeric IP address instead of a domain.")
            tags.add("Raw IP")
        }

        // 5. Risky TLD
        if (RISKY_TLDS.any { host.endsWith(it) }) {
            score += 2
            reasons.add("Uses a high-abuse domain extension (${host.substringAfterLast('.')}).")
            tags.add("Risky TLD")
        }

        // 6. Deep subdomain obfuscation
        val dotCount = host.count { it == '.' }
        if (dotCount >= 4) {
            score += 2
            reasons.add("Unusually deep subdomain chain ($dotCount dots).")
            tags.add("Long host")
        }

        // 7. Brand phishing heuristic
        val isOfficial = TRUSTED_BRAND_DOMAINS.any { host == it || host.endsWith(".$it") }
        if (!isOfficial) {
            val matchedKw = PHISHING_KEYWORDS.firstOrNull { rawLower.contains(it) }
            if (matchedKw != null && (scheme == "http" || dotCount >= 3 || host.contains('-'))) {
                score += 2
                reasons.add("Contains sensitive keyword \"$matchedKw\" on an unverified domain.")
                tags.add("Phishing risk")
            }
        }

        // 8. Data-collection / tracker URL parameters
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

        // 9. Active tracking scripts blocked on this page
        if (blockedTrackerCount >= 5) {
            score += 2
            tags.add("$blockedTrackerCount scripts blocked")
            reasons.add("Blocked $blockedTrackerCount ad/data-collection requests on this page.")
        } else if (blockedTrackerCount in 1..4) {
            tags.add("$blockedTrackerCount blocked")
        }

        // 10. Direct executable path
        val ext = path.substringAfterLast('.', "").takeIf { path.contains('.') }.orEmpty()
        if (ext in DANGEROUS_EXTENSIONS) {
            score += 2
            reasons.add("Points directly to an executable or installable file (.$ext).")
            tags.add(".$ext file")
        }

        return when {
            score >= 4 -> SecurityAssessment(RiskLevel.DANGER, "High risk link detected", reasons, tags)
            score >= 2 -> SecurityAssessment(RiskLevel.CAUTION, "Suspicious link · Check details", reasons, tags)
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

        // Double extension check (e.g., invoice.pdf.exe, photo.jpg.apk)
        if (parts.size >= 3) {
            val prev = parts[parts.size - 2]
            if (ext in DANGEROUS_EXTENSIONS && prev in setOf("pdf", "jpg", "jpeg", "png", "mp4", "mp3", "doc", "docx", "txt", "zip")) {
                score += 4
                reasons.add("Disguised double extension (.$prev.$ext) — common malware trick.")
                tags.add("Double ext")
            }
        }

        if (ext in DANGEROUS_EXTENSIONS) {
            score += if (ext == "apk" || ext == "exe" || ext == "msi" || ext == "sh" || ext == "bat") 3 else 2
            reasons.add("File type .$ext can run code or install apps. Only open if you trust the sender.")
            if (".$ext file" !in tags) tags.add(".$ext file")
        } else if (ext in ARCHIVE_EXTENSIONS) {
            tags.add("Archive .$ext")
        }

        val mime = mimeType.lowercase(Locale.US)
        if (mime.contains("android.package-archive") || mime.contains("x-msdownload") || mime.contains("x-sh")) {
            if (score < 3) score += 2
            if (reasons.none { it.contains("run code") }) {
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
            score >= 4 -> SecurityAssessment(RiskLevel.DANGER, "High risk file · Scan advised", reasons.distinct(), tags.distinct())
            score >= 2 -> SecurityAssessment(RiskLevel.CAUTION, "Caution before opening", reasons.distinct(), tags.distinct())
            else -> SecurityAssessment(RiskLevel.SAFE, "Checked · No obvious risk", reasons.distinct(), tags.distinct())
        }
    }
}
