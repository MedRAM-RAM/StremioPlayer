package com.stremio.player.data.remote

import com.stremio.player.data.model.AddonManifest
import com.stremio.player.data.model.CatalogResponse
import com.stremio.player.data.model.InstalledAddon
import com.stremio.player.data.model.MetaResponse
import com.stremio.player.data.model.StreamResponse
import com.stremio.player.data.model.SubtitlesResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder

/** Errors surfaced from addon HTTP calls. */
class AddonException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Thin client over the Stremio addon protocol.
 *
 * Base URL = manifest URL minus a trailing "/manifest.json".
 *   manifest:   GET {base}/manifest.json
 *   catalog:    GET {base}/catalog/{type}/{id}.json
 *               GET {base}/catalog/{type}/{id}/{extra}.json
 *   meta:       GET {base}/meta/{type}/{id}.json
 *   stream:     GET {base}/stream/{type}/{id}.json
 *   subtitles:  GET {base}/subtitles/{type}/{id}.json
 *               GET {base}/subtitles/{type}/{id}/{extra}.json
 * where {extra} is `key=value&key=value` URL-encoded inside a single segment.
 */
class StremioAddonClient(
    private val okHttp: OkHttpClient,
    private val json: Json
) {

    suspend fun fetchManifest(rawManifestUrl: String): AddonManifest {
        val manifestUrl = normalizeManifestUrl(rawManifestUrl)
        return getJson(manifestUrl, AddonManifest.serializer())
    }

    suspend fun catalog(
        addon: InstalledAddon,
        type: String,
        catalogId: String,
        extra: Map<String, String> = emptyMap()
    ): CatalogResponse {
        val base = addon.baseUrl.trimEnd('/')
        val extraSegment = buildExtraSegment(extra)
        val url = buildString {
            append(base).append("/catalog/").append(enc(type)).append('/').append(enc(catalogId))
            if (extraSegment.isNotEmpty()) append('/').append(extraSegment)
            append(".json")
        }
        return getJson(url, CatalogResponse.serializer())
    }

    suspend fun meta(addon: InstalledAddon, type: String, id: String): MetaResponse {
        val base = addon.baseUrl.trimEnd('/')
        val url = "$base/meta/${enc(type)}/${enc(id)}.json"
        return getJson(url, MetaResponse.serializer())
    }

    suspend fun streams(addon: InstalledAddon, type: String, id: String): StreamResponse {
        val base = addon.baseUrl.trimEnd('/')
        val url = "$base/stream/${enc(type)}/${enc(id)}.json"
        return getJson(url, StreamResponse.serializer())
    }

    suspend fun subtitles(
        addon: InstalledAddon,
        type: String,
        id: String,
        extra: Map<String, String> = emptyMap()
    ): SubtitlesResponse {
        val base = addon.baseUrl.trimEnd('/')
        val extraSegment = buildExtraSegment(extra)
        val url = buildString {
            append(base).append("/subtitles/").append(enc(type)).append('/').append(enc(id))
            if (extraSegment.isNotEmpty()) append('/').append(extraSegment)
            append(".json")
        }
        return getJson(url, SubtitlesResponse.serializer())
    }

    // -----------------------------------------------------------------------

    private suspend fun <T> getJson(url: String, serializer: KSerializer<T>): T =
        withContext(Dispatchers.IO) {
            val httpUrl = url.toHttpUrlOrNull()
                ?: throw AddonException("URL غير صالح: $url")

            val request = Request.Builder()
                .url(httpUrl)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            try {
                okHttp.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw AddonException("HTTP ${response.code} من ${httpUrl.host} (${response.message})")
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) throw AddonException("استجابة فارغة من ${httpUrl.host}")
                    try {
                        json.decodeFromString(serializer, body)
                    } catch (e: Exception) {
                        throw AddonException("تعذّر تحليل JSON من ${httpUrl.host}: ${e.message}", e)
                    }
                }
            } catch (e: AddonException) {
                throw e
            } catch (e: IOException) {
                throw AddonException("فشل الاتصال بـ ${httpUrl.host}: ${e.message}", e)
            }
        }

    companion object {
        private const val USER_AGENT = "StremioPlayer/1.0 (Android)"

        fun enc(value: String): String =
            URLEncoder.encode(value, "UTF-8").replace("+", "%20")

        /** Build `k=v&k=v` single-segment extra (values URL-encoded). */
        fun buildExtraSegment(extra: Map<String, String>): String =
            extra.entries
                .filter { it.value.isNotEmpty() }
                .joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }

        /**
         * Normalize user input into a manifest URL:
         *  - convert `stremio://` to `https://`
         *  - add `https://` when scheme missing
         *  - append `/manifest.json` when not already present
         */
        fun normalizeManifestUrl(input: String): String {
            var url = input.trim()
            // stremio:// links (some wrap a full URL after the scheme)
            if (url.startsWith("stremio://", ignoreCase = true)) {
                url = url.substring("stremio://".length)
                if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                    url = "https://$url"
                }
            }
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                url = "https://$url"
            }
            url = url.trimEnd('/')
            val hasQueryOrHash = url.contains('?') || url.contains('#')
            val pathPart = url.substringBefore('?').substringBefore('#')
            if (!pathPart.endsWith("/manifest.json", true) && !pathPart.endsWith("manifest.json", true)) {
                val queryPart = url.substringAfter('?', "").let { if (it.isEmpty()) "" else "?$it" }
                // strip any existing query before appending, keep base clean
                val cleanBase = url.substringBefore('?').substringBefore('#').trimEnd('/')
                url = if (hasQueryOrHash) "$cleanBase/manifest.json$queryPart" else "$cleanBase/manifest.json"
            }
            return url
        }

        /** Base URL = manifest URL without trailing /manifest.json (query preserved upstream). */
        fun baseUrlOf(manifestUrl: String): String {
            val noQuery = manifestUrl.trimEnd('/')
            // keep query string (config) attached to base if present
            val path = noQuery.substringBefore('?').substringBefore('#')
            val query = noQuery.substringAfter('?', "").let { if (it.isEmpty()) "" else "?$it" }
            val strippedPath = path
                .removeSuffix("/manifest.json")
                .removeSuffix("manifest.json")
                .trimEnd('/')
            return strippedPath + query
        }
    }
}
