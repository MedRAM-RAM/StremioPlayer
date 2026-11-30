package com.stremio.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stremio.player.data.model.InstalledAddon
import com.stremio.player.ui.viewmodel.AddonsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddonListScreen(
    viewModel: AddonsViewModel,
    onAddAddon: () -> Unit,
    onOpenAddon: (InstalledAddon) -> Unit
) {
    val addons by viewModel.addons.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is AddonsViewModel.Event.Installed -> "تمت إضافة الإضافة: ${event.name}"
                is AddonsViewModel.Event.Removed -> "تمت إزالة الإضافة: ${event.name}"
                is AddonsViewModel.Event.Error -> event.message
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("الإضافات (Addons)") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddAddon,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إضافة إضافة") }
            )
        }
    ) { padding ->
        if (addons.isEmpty()) {
            EmptyAddons(modifier = Modifier.padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(addons, key = { it.manifestUrl }) { addon ->
                    AddonCard(
                        addon = addon,
                        onClick = { onOpenAddon(addon) },
                        onToggle = { viewModel.setEnabled(addon, it) },
                        onRefresh = { viewModel.refresh(addon) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAddons(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Extension,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.size(16.dp))
            Text("لا توجد إضافات مثبّتة", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(4.dp))
            Text(
                "اضغط \"إضافة إضافة\" وأدخل رابط manifest.json",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddonCard(
    addon: InstalledAddon,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onRefresh: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!addon.manifest.logo.isNullOrBlank()) {
                AsyncImage(
                    model = addon.manifest.logo,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    addon.manifest.name.ifBlank { addon.manifest.id },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "v${addon.manifest.version} • ${addon.manifest.catalogs.size} كتالوج",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                addon.manifest.description?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "تحديث") }
            Switch(checked = addon.enabled, onCheckedChange = onToggle)
        }
    }
}
