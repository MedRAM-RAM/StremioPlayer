package com.stremio.player.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stremio.player.data.model.InstalledAddon
import com.stremio.player.data.repository.AddonRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AddonsViewModel(private val repo: AddonRepository) : ViewModel() {

    val addons: StateFlow<List<InstalledAddon>> = repo.installedAddons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _installing = MutableStateFlow(false)
    val installing: StateFlow<Boolean> = _installing.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 8)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    sealed class Event {
        data class Installed(val name: String) : Event()
        data class Removed(val name: String) : Event()
        data class Error(val message: String) : Event()
    }

    fun install(manifestUrl: String) {
        val url = manifestUrl.trim()
        if (url.isEmpty()) {
            _events.tryEmit(Event.Error("أدخل رابط الإضافة (manifest.json)."))
            return
        }
        viewModelScope.launch {
            _installing.value = true
            repo.installAddon(url)
                .onSuccess { _events.tryEmit(Event.Installed(it.manifest.name)) }
                .onFailure { _events.tryEmit(Event.Error(it.message ?: "تعذّرت إضافة الإضافة.")) }
            _installing.value = false
        }
    }

    fun refresh(addon: InstalledAddon) {
        viewModelScope.launch {
            repo.refreshAddon(addon)
                .onFailure { _events.tryEmit(Event.Error("تعذّر تحديث الإضافة: ${it.message}")) }
        }
    }

    fun remove(addon: InstalledAddon) {
        viewModelScope.launch {
            repo.removeAddon(addon.manifestUrl)
            _events.tryEmit(Event.Removed(addon.manifest.name))
        }
    }

    fun setEnabled(addon: InstalledAddon, enabled: Boolean) {
        viewModelScope.launch { repo.setEnabled(addon.manifestUrl, enabled) }
    }
}
