package com.mahadigiweb.rakshak.engine

import com.mahadigiweb.rakshak.data.local.PhishingDomainDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI

enum class UrlVerdict { SAFE, CAUTION, PHISHING_RISK }

data class UrlAnalysisResult(
    val normalizedUrl: String,
    val host: String,
    val verdict: UrlVerdict,
    val reasons: List<String>,
    val recommendations: List<String>
)

/**
 * Privacy-preserving local URL & phishing analyzer.
 * Evaluates URLs entirely on-device without uploading user browsing history.
 */
class PhishingProtectionEngine(private val phishingDao: PhishingDomainDao) {

    private val suspiciousTlds = setOf("zip", "mov", "xyz", "top", "tk", "ml", "ga", "cf", "gq", "work", "click")
    private val protectedBrandTokens = listOf(
        "sbi", "onlinesbi", "hdfcbank", "icicibank", "axisbank", "paytm", "phonepe",
        "google", "uidai", "incometax", "mahadigiweb", "whatsapp", "amazon", "paypal"
    )

    suspend fun evaluateUrl(rawInput: String): UrlAnalysisResult = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        val candidate = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = runCatching { URI(candidate) }.getOrNull()
        val host = uri?.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return@withContext UrlAnalysisResult(
                normalizedUrl = trimmed,
                host = "Invalid host",
                verdict = UrlVerdict.CAUTION,
                reasons = listOf("Unable to parse a valid domain host from input."),
                recommendations = listOf("Verify the link spelling before opening it in a browser.")
            )
        }

        val reasons = mutableListOf<String>()
        var riskPoints = 0

        // 1. Local phishing database check
        val dbHit = phishingDao.findDomain(host)
        if (dbHit != null) {
            riskPoints += 100
            reasons.add("Host matches local phishing blocklist (${dbHit.category} · ${dbHit.source}).")
        }

        // 2. Cleartext HTTP
        if (uri?.scheme.equals("http", ignoreCase = true)) {
            riskPoints += 25
            reasons.add("Uses unencrypted HTTP instead of HTTPS.")
        }

        // 3. Embedded credentials (user:pass@host)
        if (!uri?.userInfo.isNullOrBlank()) {
            riskPoints += 60
            reasons.add("Contains embedded '@' credential userInfo often used to mask the real host.")
        }

        // 4. Direct IP address host
        if (host.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) {
            riskPoints += 50
            reasons.add("Links directly to an IPv4 address instead of a verified domain.")
        }

        // 5. IDN Punycode homograph indicator
        if (host.contains("xn--")) {
            riskPoints += 45
            reasons.add("Contains Punycode (xn--) internationalized label; inspect carefully for lookalike characters.")
        }

        // 6. Suspicious TLD or excessive subdomains
        val tld = host.substringAfterLast('.', "")
        if (tld in suspiciousTlds) {
            riskPoints += 25
            reasons.add("Uses high-abuse top-level domain '.$tld'.")
        }
        if (host.split('.').size >= 5) {
            riskPoints += 25
            reasons.add("Excessive subdomain nesting detected (${host.split('.').size} labels).")
        }

        // 7. Brand impersonation heuristic
        val hitBrand = protectedBrandTokens.firstOrNull { token ->
            host.contains(token) && !host.endsWith("$token.com") && !host.endsWith("$token.co.in") && !host.endsWith("$token.gov.in") && !host.endsWith("$token.in")
        }
        if (hitBrand != null) {
            riskPoints += 45
            reasons.add("Contains brand keyword '$hitBrand' on an unofficial domain structure.")
        }

        val verdict = when {
            riskPoints >= 60 -> UrlVerdict.PHISHING_RISK
            riskPoints >= 25 -> UrlVerdict.CAUTION
            else -> UrlVerdict.SAFE
        }

        val recommendations = when (verdict) {
            UrlVerdict.PHISHING_RISK -> listOf(
                "Do not enter passwords, OTPs, UPI PINs, or card details on this site.",
                "Navigate manually using the official app or bookmarked domain."
            )
            UrlVerdict.CAUTION -> listOf(
                "Verify domain ownership and HTTPS certificate before proceeding."
            )
            UrlVerdict.SAFE -> listOf(
                "No local phishing indicators triggered. Always verify HTTPS padlock for sensitive logins."
            )
        }

        if (reasons.isEmpty()) {
            reasons.add("No local phishing indicators detected for '$host'.")
        }

        UrlAnalysisResult(
            normalizedUrl = candidate,
            host = host,
            verdict = verdict,
            reasons = reasons,
            recommendations = recommendations
        )
    }
}
