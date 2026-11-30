package com.stremio.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stremio.player.data.model.CatalogDefinition
import com.stremio.player.data.model.InstalledAddon
import com.stremio.player.ui.components.InfoChip
import com.stremio.player.ui.components.SectionTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddonDetailScreen(
    addon: InstalledAddon,
    onBack: () -> Unit,
    onOpenCatalog: (CatalogDefinition) -> Unit
) {
    val manifest = addon.manifest

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(manifest.name.ifBlank { manifest.id }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!manifest.logo.isNullOrBlank()) {
                        AsyncImage(model = manifest.logo, contentDescription = null, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        Text(manifest.name, style = MaterialTheme.typography.titleLarge)
                        Text("الإصدار ${manifest.version}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(manifest.id, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            manifest.description?.let { item { Text(it, style = MaterialTheme.typography.bodyMedium) } }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (manifest.providesCatalog()) InfoChip("catalog")
                    if (manifest.providesMeta()) InfoChip("meta")
                    if (manifest.providesStream()) InfoChip("stream")
                    if (manifest.providesSubtitles()) InfoChip("subtitles")
                }
            }

            if (manifest.catalogs.isNotEmpty()) {
                item { SectionTitle("الكتالوجات") }
                items(manifest.catalogs, key = { it.type + it.id }) { catalog ->
                    CatalogRow(catalog = catalog, onClick = { onOpenCatalog(catalog) })
                }
            } else {
                item {
                    Text(
                        "هذه الإضافة لا توفّر كتالوجات. قد توفّر فقط streams أو meta أو subtitles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogRow(catalog: CatalogDefinition, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(catalog.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${catalog.type} • id: ${catalog.id}" + if (catalog.supportsSearch()) " • بحث" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
