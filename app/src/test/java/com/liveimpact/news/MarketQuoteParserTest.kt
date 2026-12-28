package com.liveimpact.news

import com.liveimpact.news.data.MarketQuoteParser
import com.liveimpact.news.domain.MarketAssetType
import com.liveimpact.news.domain.MarketTickerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MarketQuoteParserTest {

    @Test
    fun `parses valid Yahoo chart JSON for BTC and calculates change`() {
        val json = """
            {
              "chart": {
                "result": [
                  {
                    "meta": {
                      "currency": "USD",
                      "symbol": "BTC-USD",
                      "regularMarketPrice": 48500.38,
                      "chartPreviousClose": 48000.00
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val config = MarketTickerConfig("BTC-USD", "BTC", "Bitcoin", MarketAssetType.CRYPTO, "Bitcoin")
        val quote = MarketQuoteParser.parseYahooChart(json, config, nowMillis = 12345L)

        assertNotNull(quote)
        assertEquals(48500.38, quote!!.price, 0.001)
        assertEquals(500.38, quote.changeAmount, 0.01)
        assertEquals(true, quote.isPositive)
    }

    @Test
    fun `returns null for invalid or empty JSON`() {
        val config = MarketTickerConfig("GC=F", "XAU/USD", "Gold", MarketAssetType.COMMODITY, "Gold")
        assertNull(MarketQuoteParser.parseYahooChart("", config))
        assertNull(MarketQuoteParser.parseYahooChart("{}", config))
    }
}
