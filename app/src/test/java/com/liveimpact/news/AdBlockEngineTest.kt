package com.liveimpact.news

import com.liveimpact.news.data.AdBlockEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockEngineTest {

    @Test
    fun `blocks known ad networks, trackers, and social pixels`() {
        assertTrue(AdBlockEngine.shouldBlock("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
        assertTrue(AdBlockEngine.shouldBlock("https://securepubads.g.doubleclick.net/gampad/ads"))
        assertTrue(AdBlockEngine.shouldBlock("https://www.google-analytics.com/analytics.js"))
        assertTrue(AdBlockEngine.shouldBlock("https://cdn.taboola.com/libtrc/impl.js"))
        assertTrue(AdBlockEngine.shouldBlock("https://widgets.outbrain.com/outbrain.js"))
        assertTrue(AdBlockEngine.shouldBlock("https://connect.facebook.net/en_US/fbevents.js"))
        assertTrue(AdBlockEngine.shouldBlock("https://sb.scorecardresearch.com/beacon.js"))
    }

    @Test
    fun `does not block legitimate publisher content or image CDNs`() {
        assertFalse(AdBlockEngine.shouldBlock("https://www.bbc.com/news/world-12345", isMainFrame = true))
        assertFalse(AdBlockEngine.shouldBlock("https://ichef.bbci.co.uk/news/1024/cpsprodpb/photo.jpg"))
        assertFalse(AdBlockEngine.shouldBlock("https://i.guim.co.uk/img/media/abc/master.jpg"))
        assertFalse(AdBlockEngine.shouldBlock("https://image.cnbcfm.com/api/v1/image/107.jpg"))
        assertFalse(AdBlockEngine.shouldBlock("https://media.npr.org/assets/img/2026/12/28/photo.jpg"))
    }

    @Test
    fun `never blocks main frame even if path looks like ad`() {
        assertFalse(AdBlockEngine.shouldBlock("https://doubleclick.net/something", isMainFrame = true))
    }
}
