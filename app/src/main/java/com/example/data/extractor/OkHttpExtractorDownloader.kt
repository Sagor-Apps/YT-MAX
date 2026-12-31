package com.example.data.extractor

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * OkHttp-backed NewPipeExtractor Downloader with custom desktop User-Agent,
 * cookie persistence (including YouTube consent cookie), and transient retry support.
 */
class OkHttpExtractorDownloader(
    private val okHttpClient: OkHttpClient
) : Downloader() {

    private val youtubeCookies = ConcurrentHashMap<String, String>().apply {
        // Bypass EU consent wall for reliable extraction without user sign-in
        put("CONSENT", "YES+cb")
        put("SOCS", "CAI")
    }

    private fun buildCookieHeader(): String =
        youtubeCookies.entries.joinToString("; ") { (name, value) -> "$name=$value" }

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val body = if (dataToSend != null) {
            val contentType = headers["Content-Type"]?.firstOrNull()
                ?: "application/json; charset=utf-8"
            dataToSend.toRequestBody(contentType.toMediaTypeOrNull())
        } else if (httpMethod.equals("POST", ignoreCase = true) ||
            httpMethod.equals("PUT", ignoreCase = true)
        ) {
            ByteArray(0).toRequestBody(null)
        } else {
            null
        }

        val builder = okhttp3.Request.Builder()
            .url(url)
            .method(httpMethod, body)

        // Apply stored cookies for YouTube domains if not explicitly set
        val isYouTube = url.contains("youtube.com", ignoreCase = true) ||
            url.contains("youtube-nocookie.com", ignoreCase = true)
        if (!headers.keys.any { it.equals("Cookie", ignoreCase = true) } && isYouTube) {
            val cookieHeader = buildCookieHeader()
            if (cookieHeader.isNotBlank()) {
                builder.header("Cookie", cookieHeader)
            }
        }

        // Apply every header the extractor itself set for this specific request
        // (this includes a per-client User-Agent, e.g. for ANDROID/IOS client spoofing —
        // overriding it broke the match between the client declared in the request body
        // and the client implied by the User-Agent, which YouTube uses to reject requests).
        headers.forEach { (headerName, headerValues) ->
            builder.removeHeader(headerName)
            headerValues.forEach { value ->
                builder.addHeader(headerName, value)
            }
        }

        // Only fall back to our default desktop User-Agent if the extractor didn't set one.
        val extractorUserAgent = headers.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value?.firstOrNull()
        if (extractorUserAgent == null) {
            builder.header("User-Agent", USER_AGENT)
        } else if (url.contains("youtubei/v1/player", ignoreCase = true)) {
            // This is the call that returns the direct video/audio CDN URLs. The CDN checks
            // the playback request's User-Agent against the client this UA identifies
            // (e.g. ANDROID/IOS), so remember it for YtMaxCacheManager's playback requests.
            lastKnownStreamingUserAgent = extractorUserAgent
        }

        var lastIoException: IOException? = null
        val maxAttempts = 2
        val okRequest = builder.build()
        for (attempt in 1..maxAttempts) {
            try {
                okHttpClient.newCall(okRequest).execute().use { okResponse ->
                    if (okResponse.code == 429) {
                        throw ReCaptchaException("reCaptcha Challenge requested", url)
                    }
                    // Merge updated cookies incrementally without wiping out CONSENT/SOCS
                    val setCookies = okResponse.headers("Set-Cookie")
                    if (setCookies.isNotEmpty() && isYouTube) {
                        setCookies.forEach { rawCookie ->
                            val nameValue = rawCookie.substringBefore(";").trim()
                            val eqIdx = nameValue.indexOf('=')
                            if (eqIdx > 0) {
                                val name = nameValue.substring(0, eqIdx).trim()
                                val value = nameValue.substring(eqIdx + 1).trim()
                                if (name.isNotBlank()) {
                                    if (value.isEmpty() || value.equals("deleted", ignoreCase = true)) {
                                        youtubeCookies.remove(name)
                                    } else {
                                        youtubeCookies[name] = value
                                    }
                                }
                            }
                        }
                    }

                    val responseBody = okResponse.body?.string().orEmpty()
                    val latestUrl = okResponse.request.url.toString()
                    return Response(
                        okResponse.code,
                        okResponse.message,
                        okResponse.headers.toMultimap(),
                        responseBody,
                        latestUrl
                    )
                }
            } catch (e: ReCaptchaException) {
                throw e
            } catch (e: IOException) {
                lastIoException = e
                if (attempt == maxAttempts) throw e
            }
        }
        throw lastIoException ?: IOException("Unknown network error")
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

        // Updated whenever the extractor calls the player endpoint with a non-default
        // (e.g. ANDROID/IOS client) User-Agent. YtMaxCacheManager reads this so that the
        // actual stream playback request matches the client the stream URL was issued to.
        @Volatile
        var lastKnownStreamingUserAgent: String? = null
            private set
    }
}
