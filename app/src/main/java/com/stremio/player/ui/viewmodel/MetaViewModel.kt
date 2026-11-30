package com.stremio.player.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stremio.player.data.model.Meta
import com.stremio.player.data.model.Subtitle
import com.stremio.player.data.repository.AddonRepository
import com.stremio.player.data.repository.AttributedStream
import com.stremio.player.data.repository.AttributedSubtitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MetaViewModel(private val repo: AddonRepository) : ViewModel() {

    data class State(
        val meta: Meta? = null,
        val streams: List<AttributedStream> = emptyList(),
        val subtitles: List<AttributedSubtitle> = emptyList(),
        val loadingMeta: Boolean = false,
        val loadingStreams: Boolean = false,
        val loadingSubtitles: Boolean = false,
        val error: String? = null
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    // Streams/subtitles id used for the current selection (e.g. series episode "tt123:1:2").
    private var currentStreamId: String? = null
    private var currentType: String = ""

    fun loadMeta(type: String, id: String) {
        currentType = type
        currentStreamId = id
        viewModelScope.launch {
            _state.update { it.copy(loadingMeta = true, error = null) }
            val meta = runCatching { repo.meta(type, id) }.getOrNull()
            _state.update { it.copy(meta = meta, loadingMeta = false) }
        }
        // For movies, immediately resolve streams for the same id.
        // For series, streams are requested per-episode via [loadStreams].
        loadStreams(type, id)
    }

    fun loadStreams(type: String, id: String) {
        currentType = type
        currentStreamId = id
        viewModelScope.launch {
            _state.update { it.copy(loadingStreams = true, loadingSubtitles = true, streams = emptyList(), subtitles = emptyList()) }
            val streams = runCatching { repo.streams(type, id) }.getOrDefault(emptyList())
            val subtitles = runCatching { repo.subtitles(type, id) }.getOrDefault(emptyList())
            // Also include subtitles embedded directly in streams.
            val embedded = streams.flatMap { attr -> attr.stream.subtitles.map { AttributedSubtitle(attr.addonName, it) } }
            _state.update {
                it.copy(
                    streams = streams.sortedByDescending { s -> s.stream.kind == com.stremio.player.data.model.Stream.Kind.URL },
                    subtitles = (subtitles + embedded).distinctBy { s -> s.subtitle.url },
                    loadingStreams = false,
                    loadingSubtitles = false
                )
            }
        }
    }

    fun subtitlesForPlayer(): List<Subtitle> = _state.value.subtitles.mapNotNull { it.subtitle }
}
