package com.liveimpact.news.data

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.liveimpact.news.domain.ArticleUrlPolicy
import com.liveimpact.news.domain.ExtractedArticle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume

sealed class ReaderLoadResult {
    data class Success(val article: ExtractedArticle) : ReaderLoadResult()
    data class Failure(val reason: String) : ReaderLoadResult()
}

class ArticleReaderRepository(
    private val client: OkHttpClient
) {
    private val articleCache = LruCache<String, ExtractedArticle>(25)
    private val imageCache = LruCache<String, ImageBitmap>(12)

    suspend fun loadCleanArticle(
        url: String,
        fallbackTitle: String,
        forceRefresh: Boolean = false
    ): ReaderLoadResult {
        val cleanUrl = url.trim()
        if (!ArticleUrlPolicy.isAllowedInAppUrl(cleanUrl)) {
            return ReaderLoadResult.Failure("Only HTTPS URLs can be loaded in Clean Reader.")
        }

        if (!forceRefresh) {
            articleCache.get(cleanUrl)?.let { cached ->
                return ReaderLoadResult.Success(cached)
            }
        }

        val htmlResult = fetchHtmlSafely(cleanUrl)
        val html = htmlResult.getOrElse { err ->
            return ReaderLoadResult.Failure(err.message ?: "Unable to fetch article.")
        }

        val extracted = withContext(Dispatchers.Default) {
            ArticleExtractor.extract(html, cleanUrl, fallbackTitle)
        } ?: return ReaderLoadResult.Failure(
            "Clean Reader could not extract the full article body. Switch to Webpage view or open in browser."
        )

        articleCache.put(cleanUrl, extracted)
        return ReaderLoadResult.Success(extracted)
    }

    suspend fun loadImage(url: String): ImageBitmap? {
        val cleanUrl = url.trim()
        if (!ArticleUrlPolicy.isAllowedInAppUrl(cleanUrl)) return null
        if (AdBlockEngine.shouldBlock(cleanUrl, isMainFrame = false)) return null

        imageCache.get(cleanUrl)?.let { return it }

        val bytes = fetchBytesSafely(cleanUrl, MAX_IMAGE_BYTES) ?: return null
        val decoded = withContext(Dispatchers.Default) {
            decodeSampledBitmap(bytes, maxWidth = 1080, maxHeight = 1080)?.asImageBitmap()
        } ?: return null

        imageCache.put(cleanUrl, decoded)
        return decoded
    }

    private suspend fun fetchHtmlSafely(url: String): Result<String> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) LiveImpactNews/1.3")
            .header("Accept", "text/html,application/xhtml+xml")
            .build()

        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Publisher returned HTTP ${res.code}")))
                            }
                            return
                        }
                        val finalUrl = res.request.url.toString()
                        if (!ArticleUrlPolicy.isAllowedInAppUrl(finalUrl)) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(SecurityException("Blocked redirect to non-HTTPS URL")))
                            }
                            return
                        }
                        val contentType = res.header("Content-Type").orEmpty().lowercase()
                        if (contentType.isNotBlank() &&
                            !contentType.contains("text/html") &&
                            !contentType.contains("application/xhtml")
                        ) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Unsupported content type")))
                            }
                            return
                        }
                        val bytes = res.body?.source()?.let { source ->
                            source.request(MAX_HTML_BYTES + 1)
                            val size = minOf(source.buffer.size, MAX_HTML_BYTES)
                            source.buffer.clone().readByteArray(size)
                        }
                        val html = bytes?.toString(Charsets.UTF_8).orEmpty()
                        if (html.isBlank()) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Empty article response")))
                            }
                            return
                        }
                        if (cont.isActive) cont.resume(Result.success(html))
                    }
                }
            })
        }
    }

    private suspend fun fetchBytesSafely(url: String, maxBytes: Long): ByteArray? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "LiveImpactNews/1.3 (Android)")
            .build()

        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful || !ArticleUrlPolicy.isAllowedInAppUrl(res.request.url.toString())) {
                            if (cont.isActive) cont.resume(null)
                            return
                        }
                        val bytes = res.body?.source()?.let { source ->
                            source.request(maxBytes + 1)
                            val size = minOf(source.buffer.size, maxBytes)
                            source.buffer.clone().readByteArray(size)
                        }
                        if (cont.isActive) cont.resume(bytes)
                    }
                }
            })
        }
    }

    private fun decodeSampledBitmap(
        bytes: ByteArray,
        maxWidth: Int,
        maxHeight: Int
    ): android.graphics.Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxWidth || bounds.outHeight / sampleSize > maxHeight) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val MAX_HTML_BYTES = 2_560L * 1024L // 2.5 MB
        private const val MAX_IMAGE_BYTES = 1_536L * 1024L // 1.5 MB
    }
}
