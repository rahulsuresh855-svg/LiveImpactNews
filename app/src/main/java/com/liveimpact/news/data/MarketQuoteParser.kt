package com.liveimpact.news.data

import com.liveimpact.news.domain.MarketQuote
import com.liveimpact.news.domain.MarketTickerConfig
import org.json.JSONObject

object MarketQuoteParser {

    fun parseYahooChart(
        jsonBody: String,
        config: MarketTickerConfig,
        nowMillis: Long = System.currentTimeMillis()
    ): MarketQuote? {
        if (jsonBody.isBlank()) return null
        return try {
            val root = JSONObject(jsonBody)
            val chart = root.optJSONObject("chart") ?: return null
            val resultArray = chart.optJSONArray("result") ?: return null
            if (resultArray.length() == 0) return null
            val meta = resultArray.getJSONObject(0).optJSONObject("meta") ?: return null

            val price = meta.optDouble("regularMarketPrice", Double.NaN)
            if (price.isNaN() || price <= 0.0) return null

            val prevClose = meta.optDouble("chartPreviousClose", Double.NaN).let {
                if (it.isNaN() || it <= 0.0) meta.optDouble("previousClose", price) else it
            }
            val currency = meta.optString("currency", "USD").ifBlank { "USD" }

            MarketQuote(
                symbol = config.symbol,
                displaySymbol = config.displaySymbol,
                name = config.name,
                type = config.type,
                searchKeyword = config.searchKeyword,
                price = price,
                previousClose = prevClose,
                currency = currency,
                updatedAtMillis = nowMillis
            )
        } catch (_: Exception) {
            null
        }
    }
}
