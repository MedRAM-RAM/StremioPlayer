package com.stremio.player.data.repository

import com.stremio.player.data.local.AddonStore
import com.stremio.player.data.model.AddonManifest
import com.stremio.player.data.model.CatalogResponse
import com.stremio.player.data.model.InstalledAddon
import com.stremio.player.data.model.Meta
import com.stremio.player.data.model.Stream
import com.stremio.player.data.model.Subtitle
import com.stremio.player.data.remote.StremioAddonClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

/** One stream attributed to the addon that produced it. */
data class AttributedStream(val addonName: String, val addonId: String, val stream: Stream)

/** One subtitle attributed to the addon that produced it. */
data class AttributedSubtitle(val addonName: String, val subtitle: Subtitle)

class AddonRepository(
    private val client: StremioAddonClient,
    private val store: AddonStore
) {

    val installedAddons: Flow<List<InstalledAddon>> = store.addons

    // ---- Management -------------------------------------------------------

    suspend fun installAddon(manifestUrl: String): Result<InstalledAddon> = runCatching {
        val normalized = StremioAddonClient.normalizeManifestUrl(manifestUrl)
        val manifest: AddonManifest = client.fetchManifest(normalized)
        require(manifest.id.isNotBlank()) { "الإضافة لا تحتوي على معرّف (id) صالح." }
        val installed = InstalledAddon(
            manifestUrl = normalized,
            baseUrl = StremioAddonClient.baseUrlOf(normalized),
            manifest = manifest,
            enabled = true,
            addedAtEpochMs = System.currentTimeMillis()
        )
        store.add(installed)
        installed
    }

    suspend fun refreshAddon(addon: InstalledAddon): Result<InstalledAddon> = runCatching {
        val manifest = client.fetchManifest(addon.manifestUrl)
        val updated = addon.copy(manifest = manifest)
        store.add(updated)
        updated
    }

    suspend fun removeAddon(manifestUrl: String) = store.remove(manifestUrl)
    suspend fun setEnabled(manifestUrl: String, enabled: Boolean) = store.setEnabled(manifestUrl, enabled)

    // ---- Catalog ----------------------------------------------------------

    suspend fun catalog(
        addon: InstalledAddon,
        type: String,
        catalogId: String,
        extra: Map<String, String> = emptyMap()
    ): CatalogResponse = client.catalog(addon, type, catalogId, extra)

    // ---- Meta -------------------------------------------------------------

    /** Fetch meta from the first enabled addon that supports meta + idPrefix. */
    suspend fun meta(type: String, id: String): Meta? {
        val addons = store.current().filter { it.enabled && it.manifest.providesMeta() && idMatches(it, "meta", id) }
        for (addon in addons) {
            val meta = runCatching { client.meta(addon, type, id).meta }.getOrNull()
            if (meta != null) return meta
        }
        return null
    }

    // ---- Streams ----------------------------------------------------------

    /** Query all enabled stream-providing addons concurrently. */
    suspend fun streams(type: String, id: String): List<AttributedStream> = coroutineScope {
        val addons = store.current()
            .filter { it.enabled && it.manifest.providesStream() && idMatches(it, "stream", id) }
        addons.map { addon ->
            async {
                runCatching { client.streams(addon, type, id).streams }
                    .getOrDefault(emptyList())
                    .map { AttributedStream(addon.manifest.name, addon.manifest.id, it) }
            }
        }.awaitAll().flatten()
    }

    // ---- Subtitles --------------------------------------------------------

    suspend fun subtitles(type: String, id: String): List<AttributedSubtitle> = coroutineScope {
        val addons = store.current()
            .filter { it.enabled && it.manifest.providesSubtitles() && idMatches(it, "subtitles", id) }
        addons.map { addon ->
            async {
                runCatching { client.subtitles(addon, type, id).subtitles }
                    .getOrDefault(emptyList())
                    .map { AttributedSubtitle(addon.manifest.name, it) }
            }
        }.awaitAll().flatten()
    }

    // ---- Helpers ----------------------------------------------------------

    fun idMatches(addon: InstalledAddon, resourceName: String, id: String): Boolean {
        val prefixes = addon.manifest.idPrefixesFor(resourceName) ?: return true
        if (prefixes.isEmpty()) return true
        return prefixes.any { id.startsWith(it) }
    }
}
