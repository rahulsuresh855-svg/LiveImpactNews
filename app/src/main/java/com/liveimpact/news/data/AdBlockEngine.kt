package com.liveimpact.news.data

import java.net.URI
import java.util.Locale

object AdBlockEngine {

    // Curated host blocklist covering major ad networks, tracking pixels, and analytics beacons.
    // Preserves publisher first-party assets and legitimate media CDNs.
    private val blockedDomains: Set<String> = hashSetOf(
        // Ad networks & exchanges
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "amazon-adsystem.com",
        "adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "revcontent.com",
        "sharethrough.com",
        "triplelift.com",
        "casalemedia.com",
        "indexww.com",
        "33across.com",
        "smartadserver.com",
        "adsrvr.org",
        "mediavine.com",
        "adthrive.com",
        "bidswitch.net",
        "teads.tv",
        "spotxchange.com",
        "yieldmo.com",
        "moatads.com",
        "adsafeprotected.com",
        "adform.net",
        "appnexus.com",
        "turn.com",
        "media.net",
        "zedo.com",
        "advertising.com",
        "admob.com",
        // Trackers & analytics
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "scorecardresearch.com",
        "quantserve.com",
        "chartbeat.com",
        "chartbeat.net",
        "omtrdc.net",
        "demdex.net",
        "krxd.net",
        "bluekai.com",
        "rlcdn.com",
        "branch.io",
        "adjust.com",
        "appsflyer.com",
        "mixpanel.com",
        "segment.io",
        "segment.com",
        "amplitude.com",
        "hotjar.com",
        "fullstory.com",
        "mouseflow.com",
        "clarity.ms",
        "nr-data.net",
        "newrelic.com",
        "permutive.com",
        "cxense.com",
        "parsely.com",
        "browsi.com",
        "connatix.com",
        "nativo.com",
        "zemanta.com",
        "imrworldwide.com",
        "mathtag.com",
        "bounceexchange.com",
        // Social pixels & ad beacons
        "connect.facebook.net",
        "pixel.facebook.com",
        "analytics.twitter.com",
        "ads-twitter.com",
        "px.ads.linkedin.com",
        "snap.licdn.com",
        "ct.pinterest.com",
        "analytics.tiktok.com",
        "bat.bing.com"
    )

    private val trackingPathRegex = Regex(
        "(/pagead/|/ads/ga-audiences|/pixel\\.gif|/1x1\\.gif|/adserver/|/doubleclick/|/prebid)",
        RegexOption.IGNORE_CASE
    )

    fun shouldBlock(url: String?, isMainFrame: Boolean = false): Boolean {
        if (isMainFrame || url.isNullOrBlank()) return false
        val uri = try {
            URI(url.trim())
        } catch (_: Exception) {
            return false
        }
        val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return false
        if (isDomainBlocked(host)) return true

        val path = uri.rawPath.orEmpty()
        return trackingPathRegex.containsMatchIn(path)
    }

    fun isDomainBlocked(host: String): Boolean {
        var current = host.lowercase(Locale.ROOT)
        while (current.isNotEmpty()) {
            if (blockedDomains.contains(current)) return true
            val dot = current.indexOf('.')
            if (dot < 0) break
            current = current.substring(dot + 1)
        }
        return false
    }

    fun blockedDomainCount(): Int = blockedDomains.size
}
