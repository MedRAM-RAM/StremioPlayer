package com.stremio.player.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stremio.player.data.model.InstalledAddon
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.addonDataStore: DataStore<Preferences> by preferencesDataStore(name = "stremio_addons")

/** Persists installed addons as JSON in Jetpack DataStore. */
class AddonStore(context: Context, private val json: Json) {

    private val dataStore = context.applicationContext.addonDataStore
    private val key = stringPreferencesKey(KEY_ADDONS)
    private val listSerializer = ListSerializer(InstalledAddon.serializer())

    val addons: Flow<List<InstalledAddon>> = dataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs -> decode(prefs[key]) }

    suspend fun current(): List<InstalledAddon> = addons.first()

    suspend fun add(addon: InstalledAddon) {
        update { list ->
            val withoutDup = list.filterNot { it.manifestUrl.equals(addon.manifestUrl, true) }
            (withoutDup + addon).sortedBy { it.manifest.name.lowercase() }
        }
    }

    suspend fun remove(manifestUrl: String) {
        update { list -> list.filterNot { it.manifestUrl.equals(manifestUrl, true) } }
    }

    suspend fun setEnabled(manifestUrl: String, enabled: Boolean) {
        update { list -> list.map { if (it.manifestUrl.equals(manifestUrl, true)) it.copy(enabled = enabled) else it } }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private suspend fun update(transform: (List<InstalledAddon>) -> List<InstalledAddon>) {
        dataStore.edit { prefs ->
            val current = decode(prefs[key])
            prefs[key] = encode(transform(current))
        }
    }

    private fun decode(raw: String?): List<InstalledAddon> =
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString(listSerializer, raw) }.getOrDefault(emptyList())

    private fun encode(list: List<InstalledAddon>): String = json.encodeToString(listSerializer, list)

    companion object {
        private const val KEY_ADDONS = "installed_addons_v1"
    }
}
