package com.stremio.player.di

import android.content.Context
import com.stremio.player.data.local.AddonStore
import com.stremio.player.data.remote.StremioAddonClient
import com.stremio.player.data.repository.AddonRepository
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Manual dependency container (no reflection, no codegen). */
class AppContainer(context: Context) {

    val json: Json = Json {
        ignoreUnknownKeys = true      // addons send many extra fields
        coerceInputValues = true      // null/invalid -> defaults
        isLenient = true              // tolerate slightly malformed JSON
        explicitNulls = false
    }

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val client = StremioAddonClient(okHttp, json)
    val store = AddonStore(context, json)
    val repository = AddonRepository(client, store)
}
