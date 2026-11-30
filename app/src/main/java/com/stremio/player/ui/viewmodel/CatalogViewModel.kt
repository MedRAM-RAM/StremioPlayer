package com.stremio.player.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stremio.player.data.model.InstalledAddon
import com.stremio.player.data.model.Meta
import com.stremio.player.data.repository.AddonRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CatalogViewModel(
    private val repo: AddonRepository,
    private val addon: InstalledAddon,
    private val type: String,
    private val catalogId: String,
    title: String
) : ViewModel() {

    data class State(
        val title: String = "",
        val items: List<Meta> = emptyList(),
        val loading: Boolean = false,
        val loadingMore: Boolean = false,
        val error: String? = null,
        val query: String = "",
        val canLoadMore: Boolean = true,
        val searchSupported: Boolean = false
    )

    private val _state = MutableStateFlow(State(title = title))
    val state: StateFlow<State> = _state.asStateFlow()

    private var loadJob: Job? = null

    // Detect search support from the catalog definition.
    private val catalogDef = addon.manifest.catalogs.firstOrNull { it.type == type && it.id == catalogId }
    val pageSize: Int = catalogDef?.pageSize ?: DEFAULT_PAGE_SIZE

    init {
        _state.update { it.copy(searchSupported = catalogDef?.supportsSearch() ?: false) }
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, items = emptyList(), canLoadMore = true) }
            loadPage(skip = 0, append = false)
            _state.update { it.copy(loading = false) }
        }
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
        if (query.length >= MIN_QUERY || query.isEmpty()) refresh()
    }

    fun loadMore() {
        val s = _state.value
        if (s.loadingMore || !s.canLoadMore || s.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loadingMore = true) }
            loadPage(skip = s.items.size, append = true)
            _state.update { it.copy(loadingMore = false) }
        }
    }

    private suspend fun loadPage(skip: Int, append: Boolean) {
        val s = _state.value
        val extra = buildMap {
            if (s.query.isNotBlank() && s.searchSupported) put("search", s.query.trim())
            if (skip > 0) put("skip", skip.toString())
        }
        try {
            val response = repo.catalog(addon, type, catalogId, extra)
            val metas = response.allMetas()
            val merged = if (append) s.items + metas else metas
            // De-duplicate by id+type, preserve order.
            val deduped = merged.distinctBy { it.type to it.id }
            _state.update {
                it.copy(
                    items = deduped,
                    canLoadMore = metas.isNotEmpty() && metas.size >= (pageSize.takeIf { p -> p > 0 } ?: DEFAULT_PAGE_SIZE),
                    error = null
                )
            }
        } catch (e: Exception) {
            _state.update { it.copy(error = e.message ?: "تعذّر تحميل الكتالوج.") }
        }
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 20
        const val MIN_QUERY = 2
    }
}
