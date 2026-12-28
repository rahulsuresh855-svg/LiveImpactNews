package com.liveimpact.news.data

import com.liveimpact.news.domain.MarketAssetType
import com.liveimpact.news.domain.MarketQuote
import com.liveimpact.news.domain.MarketTickerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder
import kotlin.coroutines.resume

class MarketWatchRepository(
    private val storage: NewsStorage,
    private val client: OkHttpClient
) {

    val defaultTickers: List<MarketTickerConfig> = listOf(
        MarketTickerConfig("BTC-USD", "BTC", "Bitcoin", MarketAssetType.CRYPTO, "Bitcoin"),
        MarketTickerConfig("GC=F", "XAU/USD", "Gold", MarketAssetType.COMMODITY, "Gold"),
        MarketTickerConfig("SI=F", "XAG/USD", "Silver", MarketAssetType.COMMODITY, "Silver"),
        MarketTickerConfig("^GSPC", "S&P 500", "S&P 500 Index", MarketAssetType.INDEX, "S&P"),
        MarketTickerConfig("^IXIC", "NASDAQ", "Nasdaq Composite", MarketAssetType.INDEX, "Nasdaq"),
        MarketTickerConfig("^NSEI", "NIFTY 50", "Nifty 50 India", MarketAssetType.INDEX, "Nifty"),
        MarketTickerConfig("NVDA", "NVDA", "NVIDIA", MarketAssetType.STOCK, "Nvidia"),
        MarketTickerConfig("AAPL", "AAPL", "Apple", MarketAssetType.STOCK, "Apple"),
        MarketTickerConfig("MSFT", "MSFT", "Microsoft", MarketAssetType.STOCK, "Microsoft"),
        MarketTickerConfig("TSLA", "TSLA", "Tesla", MarketAssetType.STOCK, "Tesla")
    )

    private val quoteMutex = Mutex()
    @Volatile
    private var lastQuotesAtMillis: Long = 0L
    @Volatile
    private var lastQuotes: List<MarketQuote> = emptyList()

    fun loadCachedQuotes(): List<MarketQuote> = storage.loadCachedMarketQuotes()

    suspend fun fetchLiveQuotes(): List<MarketQuote> = quoteMutex.withLock {
        val now = System.currentTimeMillis()
        if (lastQuotes.isNotEmpty() && (now - lastQuotesAtMillis) < 5_000L) {
            return@withLock lastQuotes
        }
        fetchLiveQuotesInternal(now).also {
            if (it.isNotEmpty()) {
                lastQuotes = it
                lastQuotesAtMillis = now
            }
        }
    }

    private suspend fun fetchLiveQuotesInternal(now: Long): List<MarketQuote> = withContext(Dispatchers.IO) {
        val previous = storage.loadCachedMarketQuotes().associateBy { it.symbol }

        val fetched = coroutineScope {
            defaultTickers.map { ticker ->
                async {
                    ticker to fetchSingleQuote(ticker, now)
                }
            }.awaitAll()
        }

        val merged = defaultTickers.mapNotNull { ticker ->
            val fresh = fetched.firstOrNull { it.first.symbol == ticker.symbol }?.second
            fresh ?: previous[ticker.symbol]
        }

        if (merged.isNotEmpty()) {
            storage.saveMarketQuotes(merged)
        }
        merged
    }

    private suspend fun fetchSingleQuote(
        ticker: MarketTickerConfig,
        nowMillis: Long
    ): MarketQuote? {
        val encodedSymbol = URLEncoder.encode(ticker.symbol, Charsets.UTF_8.name())
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encodedSymbol?interval=1d&range=1d"
        val request = Request.Builder()
            .url(url)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("User-Agent", "Mozilla/5.0")
            .build()

        return suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            if (cont.isActive) cont.resume(null)
                            return
                        }
                        val bodyBytes = res.body?.source()?.let { source ->
                            source.request(MAX_QUOTE_BYTES + 1)
                            val size = minOf(source.buffer.size, MAX_QUOTE_BYTES)
                            source.buffer.clone().readByteArray(size)
                        }
                        val body = bodyBytes?.toString(Charsets.UTF_8).orEmpty()
                        val quote = MarketQuoteParser.parseYahooChart(body, ticker, nowMillis)
                        if (cont.isActive) cont.resume(quote)
                    }
                }
            })
        }
    }

    companion object {
        private const val MAX_QUOTE_BYTES = 512L * 1024L
    }
}
