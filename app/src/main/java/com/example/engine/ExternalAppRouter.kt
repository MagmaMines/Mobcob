package com.example.engine

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

/**
 * Resolves and hands off intent:// links, custom app schemes (mailto:, tel:, upi:, etc.),
 * and http(s):// App Links to installed native Android apps—without breaking same-site
 * browsing or OAuth sign-ins.
 */
object ExternalAppRouter {

    private val NON_LAUNCHABLE_SCHEMES = setOf(
        "http", "https", "about", "javascript", "data", "blob", "file", "view-source", "mobcob"
    )

    private val INTERNAL_AUTH_OR_SEARCH_HOSTS = setOf(
        "accounts.google.com",
        "oauth2.googleapis.com",
        "login.microsoftonline.com",
        "login.live.com",
        "appleid.apple.com",
        "auth0.com",
        "challenges.cloudflare.com",
        "www.google.com",
        "google.com",
        "duckduckgo.com",
        "html.duckduckgo.com",
        "search.brave.com",
        "www.bing.com",
        "bing.com",
        "www.startpage.com",
        "startpage.com",
        "en.wikipedia.org"
    )

    fun parseIntentUri(rawUrl: String): Intent? {
        if (!rawUrl.startsWith("intent:", ignoreCase = true)) return null
        return runCatching {
            val parsed = Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME) ?: return@runCatching null
            parsed.addCategory(Intent.CATEGORY_BROWSABLE)
            parsed.component = null
            parsed.selector = null
            parsed.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            parsed
        }.getOrNull()
    }

    fun extractBrowserFallbackUrl(intent: Intent?): String? {
        val raw = intent?.getStringExtra("browser_fallback_url")?.trim().orEmpty()
        if (raw.isBlank()) return null
        val lower = raw.lowercase()
        return if (lower.startsWith("http://") || lower.startsWith("https://")) raw else null
    }

    fun buildPlayStoreIntent(packageName: String): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    internal fun normalizeHostForComparison(host: String?): String {
        val h = host?.trim()?.lowercase().orEmpty()
            .removePrefix("www.")
            .removePrefix("m.")
            .removePrefix("mobile.")
        return h
    }

    /**
     * Only hand off http(s) links to installed native apps when navigating/redirecting to a
     * different destination domain (e.g. Google/X/web link -> YouTube/Spotify/Reddit app),
     * while keeping intra-site browsing and login/search flows smoothly inside Mobcob.
     */
    fun isEligibleForExternalAppHandoff(currentPageUrl: String?, targetUri: Uri): Boolean {
        val scheme = targetUri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return false
        val targetHost = targetUri.host?.trim()?.lowercase().orEmpty()
        if (targetHost.isBlank() || targetHost in INTERNAL_AUTH_OR_SEARCH_HOSTS) return false
        if (targetHost.startsWith("accounts.") || targetHost.startsWith("login.") || targetHost.startsWith("oauth.")) {
            return false
        }
        val currentHost = runCatching {
            if (currentPageUrl.isNullOrBlank()) "" else Uri.parse(currentPageUrl).host.orEmpty()
        }.getOrDefault("")
        if (currentHost.isNotBlank() &&
            normalizeHostForComparison(currentHost) == normalizeHostForComparison(targetHost)
        ) {
            return false
        }
        return true
    }

    fun tryLaunchExternalUri(
        context: Context,
        uri: Uri,
        allowHttpAppLink: Boolean,
        currentPageUrl: String?,
        loadFallbackInWebView: (String) -> Unit
    ): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        val rawUrl = uri.toString()

        // 1. Android intent:// URIs
        if (scheme == "intent") {
            val intent = parseIntentUri(rawUrl)
            if (intent != null) {
                if (intent.`package`.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER)
                }
                val launched = tryStartNonSelf(context, intent)
                if (launched) return true
                val fallback = extractBrowserFallbackUrl(intent)
                if (fallback != null) {
                    loadFallbackInWebView(fallback)
                    return true
                }
                val pkg = intent.`package`?.takeIf { it.isNotBlank() }
                if (pkg != null) {
                    tryStartNonSelf(context, buildPlayStoreIntent(pkg))
                }
            }
            return true
        }

        // 2. Non-web custom app schemes (mailto:, tel:, sms:, geo:, market:, whatsapp:, tg:, upi:, etc.)
        if (scheme !in NON_LAUNCHABLE_SCHEMES) {
            val customIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartNonSelf(context, customIntent)) return true
            if (scheme == "tel") {
                tryStartNonSelf(
                    context,
                    Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } else if (scheme == "mailto") {
                tryStartNonSelf(
                    context,
                    Intent(Intent.ACTION_SENDTO, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return true
        }

        // 3. Verified http(s):// App Links when an installed non-browser app handles the destination
        if (!allowHttpAppLink || !isEligibleForExternalAppHandoff(currentPageUrl, uri)) {
            return false
        }
        return launchHttpAppLinkIfInstalled(context, uri)
    }

    fun openExplicitlyInExternalApp(context: Context, url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (uri.scheme.equals("intent", ignoreCase = true)) {
            val parsed = parseIntentUri(url) ?: return false
            return tryStartNonSelf(context, parsed)
        }
        if (launchHttpAppLinkIfInstalled(context, uri)) return true
        return tryStartNonSelf(
            context,
            Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    private fun launchHttpAppLinkIfInstalled(context: Context, uri: Uri): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val nonBrowserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER or
                        Intent.FLAG_ACTIVITY_REQUIRE_DEFAULT
                )
            }
            return try {
                context.startActivity(nonBrowserIntent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }

        return runCatching {
            val pm = context.packageManager
            val viewIntent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
            val browserProbe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            val browserPackages = pm.queryIntentActivities(browserProbe, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet() + context.packageName
            val nativeHandler = pm.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .firstOrNull { info ->
                    val pkg = info.activityInfo?.packageName
                    !pkg.isNullOrBlank() && pkg !in browserPackages
                } ?: return@runCatching false

            val directIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                `package` = nativeHandler.activityInfo.packageName
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(directIntent)
            true
        }.getOrDefault(false)
    }

    private fun tryStartNonSelf(context: Context, intent: Intent): Boolean {
        return try {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null && resolved.packageName == context.packageName) {
                return false
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
