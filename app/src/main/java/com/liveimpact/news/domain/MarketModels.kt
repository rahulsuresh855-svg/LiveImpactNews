package com.liveimpact.news.domain

enum class MarketAssetType(val label: String) {
    CRYPTO("Crypto"),
    COMMODITY("Metals"),
    INDEX("Indices"),
    STOCK("Stocks")
}

data class MarketTickerConfig(
    val symbol: String,
    val displaySymbol: String,
    val name: String,
    val type: MarketAssetType,
    val searchKeyword: String
)

data class MarketQuote(
    val symbol: String,
    val displaySymbol: String,
    val name: String,
    val type: MarketAssetType,
    val searchKeyword: String,
    val price: Double,
    val previousClose: Double,
    val currency: String,
    val updatedAtMillis: Long
) {
    val changeAmount: Double
        get() = price - previousClose

    val changePercent: Double
        get() = if (previousClose > 0.0) ((price - previousClose) / previousClose) * 100.0 else 0.0

    val isPositive: Boolean
        get() = changeAmount >= 0.0
}
