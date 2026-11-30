package com.stremio.player.ui

import com.stremio.player.data.model.InstalledAddon
import com.stremio.player.data.model.Subtitle

sealed class Screen {
    data object AddonList : Screen()
    data object AddAddon : Screen()
    data class AddonDetail(val addon: InstalledAddon) : Screen()
    data class Catalog(
        val addon: InstalledAddon,
        val type: String,
        val catalogId: String,
        val title: String
    ) : Screen()
    data class MetaDetail(val type: String, val id: String) : Screen()
    data class Player(
        val url: String,
        val title: String,
        val subtitles: List<Subtitle> = emptyList(),
        val headers: Map<String, String> = emptyMap()
    ) : Screen()
}
