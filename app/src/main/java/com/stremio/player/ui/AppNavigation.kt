package com.stremio.player.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.stremio.player.data.repository.AddonRepository
import com.stremio.player.ui.player.PlayerScreen
import com.stremio.player.ui.screens.AddAddonScreen
import com.stremio.player.ui.screens.AddonDetailScreen
import com.stremio.player.ui.screens.AddonListScreen
import com.stremio.player.ui.screens.CatalogScreen
import com.stremio.player.ui.screens.MetaDetailScreen
import com.stremio.player.ui.viewmodel.AddonsViewModel
import com.stremio.player.ui.viewmodel.CatalogViewModel
import com.stremio.player.ui.viewmodel.MetaViewModel

@Composable
fun AppNavigation(repository: AddonRepository) {
    val context = LocalContext.current

    val addonsViewModel: AddonsViewModel = viewModel(
        key = "addons",
        factory = vmFactory { AddonsViewModel(repository) }
    )

    var backStack by remember { mutableStateOf(listOf<Screen>(Screen.AddonList)) }
    val screen = backStack.last()

    fun push(s: Screen) { backStack = backStack + s }
    fun pop() { if (backStack.size > 1) backStack = backStack.dropLast(1) }

    BackHandler(enabled = backStack.size > 1, onBack = ::pop)

    Crossfade(targetState = screen, label = "screen") { current ->
        when (current) {
            is Screen.AddonList -> AddonListScreen(
                viewModel = addonsViewModel,
                onAddAddon = { push(Screen.AddAddon) },
                onOpenAddon = { push(Screen.AddonDetail(it)) }
            )

            is Screen.AddAddon -> AddAddonScreen(
                viewModel = addonsViewModel,
                onBack = ::pop,
                onInstalled = { pop() }
            )

            is Screen.AddonDetail -> AddonDetailScreen(
                addon = current.addon,
                onBack = ::pop,
                onOpenCatalog = { catalog ->
                    push(
                        Screen.Catalog(
                            addon = current.addon,
                            type = catalog.type,
                            catalogId = catalog.id,
                            title = catalog.displayName
                        )
                    )
                }
            )

            is Screen.Catalog -> {
                val key = "catalog-${current.addon.manifestUrl}-${current.type}-${current.catalogId}"
                val catalogVm: CatalogViewModel = viewModel(
                    key = key,
                    factory = vmFactory {
                        CatalogViewModel(repository, current.addon, current.type, current.catalogId, current.title)
                    }
                )
                CatalogScreen(
                    viewModel = catalogVm,
                    onBack = ::pop,
                    onOpenMeta = { type, id -> push(Screen.MetaDetail(type, id)) }
                )
            }

            is Screen.MetaDetail -> {
                val metaVm: MetaViewModel = viewModel(
                    key = "meta-${current.type}-${current.id}",
                    factory = vmFactory { MetaViewModel(repository) }
                )
                MetaDetailScreen(
                    type = current.type,
                    id = current.id,
                    viewModel = metaVm,
                    onBack = ::pop,
                    onPlay = { url, title, subtitles -> push(Screen.Player(url, title, subtitles)) },
                    onExternalPlay = { url, _ -> openExternal(context, url) }
                )
            }

            is Screen.Player -> PlayerScreen(
                url = current.url,
                title = current.title,
                subtitles = current.subtitles,
                headers = current.headers,
                onBack = ::pop
            )
        }
    }
}

fun openExternal(context: android.content.Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    runCatching { context.startActivity(intent) }
}

@Suppress("UNCHECKED_CAST")
inline fun <reified VM : ViewModel> vmFactory(crossinline create: () -> VM): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    }
