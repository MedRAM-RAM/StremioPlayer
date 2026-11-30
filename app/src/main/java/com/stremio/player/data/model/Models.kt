package com.stremio.player.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

// ---------------------------------------------------------------------------
// Flexible serializers: Stremio addons are inconsistent; numbers may arrive as
// strings, strings as numbers, lists may be null. We stay tolerant.
// ---------------------------------------------------------------------------

object NullableIntSerializer : KSerializer<Int?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("NullableInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int? {
        val jsonDecoder = decoder as? JsonDecoder ?: return runCatching { decoder.decodeInt() }.getOrNull()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonPrimitive) {
            if (element.contentOrNull == null) return null
            element.contentOrNull?.toIntOrNull()?.let { return it }
            element.contentOrNull?.toDoubleOrNull()?.toInt()?.let { return it }
        }
        return null
    }

    override fun serialize(encoder: Encoder, value: Int?) {
        if (value == null) encoder.encodeNull() else encoder.encodeInt(value)
    }
}

/** A "resource" in a manifest can be a plain string ("stream") or an object. */
@Serializable(with = ResourceSerializer::class)
data class Resource(
    val name: String,
    val types: List<String> = emptyList(),
    val idPrefixes: List<String>? = null
)

object ResourceSerializer : KSerializer<Resource> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("Resource")

    override fun deserialize(decoder: Decoder): Resource {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return Resource(name = decoder.decodeString())
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> Resource(name = element.contentOrNull ?: "")
            is JsonObject -> Resource(
                name = element["name"]?.jsonPrimitive?.contentOrNull ?: "",
                types = (element["types"] as? JsonArray)
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                idPrefixes = (element["idPrefixes"] as? JsonArray)
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
            )
            else -> Resource(name = "")
        }
    }

    override fun serialize(encoder: Encoder, value: Resource) {
        // Not needed for our read-only use, but keep symmetry.
        encoder.encodeString(value.name)
    }
}

// ---------------------------------------------------------------------------
// Manifest
// ---------------------------------------------------------------------------

@Serializable
data class ExtraProp(
    val name: String = "",
    val isRequired: Boolean = false,
    val options: List<String> = emptyList(),
    val optionsLimit: Int? = null
)

@Serializable
data class CatalogDefinition(
    val type: String = "",
    val id: String = "",
    val name: String? = null,
    val extra: List<ExtraProp> = emptyList(),
    @SerialName("extraSupported") val extraSupported: List<String> = emptyList(),
    @SerialName("extraRequired") val extraRequired: List<String> = emptyList(),
    val pageSize: Int? = null
) {
    val displayName: String get() = name ?: id

    /** Names of supported extra filters (search, skip, genre, ...). */
    fun supportedExtras(): Set<String> {
        val fromExtra = extra.map { it.name }
        val required = extraRequired
        return (fromExtra + extraSupported + required).filter { it.isNotBlank() }.toSet()
    }

    fun supportsSearch(): Boolean = supportedExtras().any { it.equals("search", ignoreCase = true) }
    fun supportsSkip(): Boolean = supportedExtras().any { it.equals("skip", ignoreCase = true) }
    fun supportsGenre(): Boolean = supportedExtras().any { it.equals("genre", ignoreCase = true) }
}

@Serializable
data class AddonBehaviorHints(
    val configurable: Boolean = false,
    val configurationRequired: Boolean = false,
    val adult: Boolean = false,
    val p2p: Boolean = false,
    val configurableExtension: Boolean? = null
)

@Serializable
data class AddonManifest(
    val id: String = "",
    val version: String = "",
    val name: String = "",
    val description: String? = null,
    val logo: String? = null,
    val background: String? = null,
    val resources: List<Resource> = emptyList(),
    val types: List<String> = emptyList(),
    val catalogs: List<CatalogDefinition> = emptyList(),
    @SerialName("addonCatalogs") val addonCatalogs: List<CatalogDefinition> = emptyList(),
    val idPrefixes: List<String>? = null,
    val behaviorHints: AddonBehaviorHints? = null,
    val contactEmail: String? = null,
    val stremioAddonsConfig: JsonElement? = null
) {
    fun resourceNames(): Set<String> = resources.map { it.name }.toSet()
    fun providesCatalog(): Boolean = resourceNames().contains("catalog")
    fun providesMeta(): Boolean = resourceNames().contains("meta")
    fun providesStream(): Boolean = resourceNames().contains("stream")
    fun providesSubtitles(): Boolean = resourceNames().contains("subtitles")
    fun providesAddonCatalog(): Boolean = resourceNames().contains("addon_catalog")

    /** idPrefixes declared globally or per-resource; null means "all". */
    fun idPrefixesFor(resourceName: String): List<String>? {
        val perResource = resources.firstOrNull { it.name == resourceName }?.idPrefixes
        return perResource ?: idPrefixes
    }
}

// ---------------------------------------------------------------------------
// Meta / Catalog
// ---------------------------------------------------------------------------

@Serializable
data class Video(
    val id: String = "",
    val title: String? = null,
    val name: String? = null,
    @Serializable(with = NullableIntSerializer::class) val season: Int? = null,
    @Serializable(with = NullableIntSerializer::class) val episode: Int? = null,
    val number: Int? = null,
    val released: String? = null,
    val firstAired: String? = null,
    val thumbnail: String? = null,
    val overview: String? = null,
    val description: String? = null,
    val streams: List<Stream> = emptyList(),
    val available: Boolean? = null
) {
    val displayTitle: String get() = title ?: name ?: id
    val episodeNumber: Int? get() = episode ?: number
}

@Serializable
data class Link(
    val name: String? = null,
    val category: String? = null,
    val url: String? = null
)

@Serializable
data class Meta(
    val id: String = "",
    val type: String = "",
    val name: String = "",
    val poster: String? = null,
    val posterShape: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: JsonElement? = null,
    val released: String? = null,
    val runtime: JsonElement? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val writer: List<String> = emptyList(),
    @SerialName("imdbRating") val imdbRatingRaw: JsonElement? = null,
    @SerialName("imdb_id") val imdbId: String? = null,
    val country: String? = null,
    val language: String? = null,
    val year: JsonElement? = null,
    val videos: List<Video> = emptyList(),
    val links: List<Link> = emptyList(),
    val trailers: List<JsonElement> = emptyList(),
    val behaviorHints: JsonElement? = null,
    val slug: String? = null,
    val status: String? = null
) {
    val imdbRating: String?
        get() = (imdbRatingRaw as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    val releaseInfoText: String?
        get() = when (val r = releaseInfo) {
            is JsonPrimitive -> r.contentOrNull
            else -> null
        }

    val runtimeText: String?
        get() = when (val r = runtime) {
            is JsonPrimitive -> r.contentOrNull
            else -> null
        }

    fun primaryTitle(): String = name
}

@Serializable
data class CatalogResponse(
    val metas: List<Meta> = emptyList(),
    val metasDetailed: List<Meta> = emptyList(),
    val cacheMaxAge: Int? = null,
    val staleRevalidate: Int? = null,
    val staleError: Int? = null
) {
    fun allMetas(): List<Meta> = if (metas.isNotEmpty()) metas else metasDetailed
}

@Serializable
data class MetaResponse(
    val meta: Meta? = null,
    val cacheMaxAge: Int? = null
)

// ---------------------------------------------------------------------------
// Streams
// ---------------------------------------------------------------------------

@Serializable
data class StreamBehaviorHints(
    val countryWhitelist: List<String> = emptyList(),
    val notWebReady: Boolean? = null,
    val bingeGroup: String? = null,
    val proxyHeaders: JsonElement? = null,
    val videoSize: Long? = null,
    val filename: String? = null
)

@Serializable
data class Stream(
    val url: String? = null,
    val ytId: String? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val sources: List<String> = emptyList(),
    val title: String? = null,
    val name: String? = null,
    val description: String? = null,
    val subtitles: List<Subtitle> = emptyList(),
    val behaviorHints: StreamBehaviorHints? = null,
    val externalUrl: String? = null,
    val androidTvUrl: String? = null,
    val sequence: Int? = null,
    val seeders: Int? = null,
    val peers: Int? = null
) {
    enum class Kind { URL, TORRENT, YOUTUBE, EXTERNAL, UNKNOWN }

    val kind: Kind
        get() = when {
            !url.isNullOrBlank() -> Kind.URL
            !infoHash.isNullOrBlank() -> Kind.TORRENT
            !ytId.isNullOrBlank() -> Kind.YOUTUBE
            !externalUrl.isNullOrBlank() -> Kind.EXTERNAL
            else -> Kind.UNKNOWN
        }

    val displayTitle: String
        get() = name?.takeIf { it.isNotBlank() }
            ?: title?.takeIf { it.isNotBlank() }
            ?: description?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: when (kind) {
                Kind.URL -> url ?: "Direct stream"
                Kind.TORRENT -> "Torrent"
                Kind.YOUTUBE -> "YouTube"
                Kind.EXTERNAL -> externalUrl ?: "External"
                Kind.UNKNOWN -> "Stream"
            }

    /** The playable URL for direct streams, or a magnet link for torrents. */
    fun playableUrl(): String? = when (kind) {
        Kind.URL -> url
        Kind.EXTERNAL -> externalUrl ?: url
        Kind.YOUTUBE -> ytId?.let { "https://www.youtube.com/watch?v=$it" }
        Kind.TORRENT -> infoHash?.let { hash ->
            val trackers = sources
                .filter { it.startsWith("tracker:", ignoreCase = true) }
                .map { it.removePrefix("tracker:").removePrefix("TRACKER:") }
                .joinToString("") { "&tr=${urlEncode(it)}" }
            "magnet:?xt=urn:btih:$hash$trackers"
        }
        Kind.UNKNOWN -> null
    }

    fun urlEncode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

@Serializable
data class StreamResponse(
    val streams: List<Stream> = emptyList(),
    val cacheMaxAge: Int? = null
)

// ---------------------------------------------------------------------------
// Subtitles
// ---------------------------------------------------------------------------

@Serializable
data class Subtitle(
    val id: String? = null,
    val url: String? = null,
    val lang: String? = null,
    val label: String? = null,
    @SerialName("SubEncoding") val subEncoding: String? = null
)

@Serializable
data class SubtitlesResponse(
    val subtitles: List<Subtitle> = emptyList(),
    val cacheMaxAge: Int? = null
)

// ---------------------------------------------------------------------------
// Locally persisted installed addon
// ---------------------------------------------------------------------------

@Serializable
data class InstalledAddon(
    val manifestUrl: String,
    val baseUrl: String,
    val manifest: AddonManifest,
    val enabled: Boolean = true,
    val addedAtEpochMs: Long = 0L
)
