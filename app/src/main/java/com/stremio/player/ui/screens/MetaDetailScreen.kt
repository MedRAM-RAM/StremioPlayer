package com.stremio.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stremio.player.data.model.Stream
import com.stremio.player.data.model.Subtitle
import com.stremio.player.ui.components.InfoChip
import com.stremio.player.ui.components.PosterImage
import com.stremio.player.ui.components.SectionTitle
import com.stremio.player.ui.viewmodel.MetaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetaDetailScreen(
    type: String,
    id: String,
    viewModel: MetaViewModel,
    onBack: () -> Unit,
    onPlay: (url: String, title: String, subtitles: List<Subtitle>) -> Unit,
    onExternalPlay: (url: String, title: String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var selectedEpisodeId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(type, id) { viewModel.loadMeta(type, id) }

    val meta = state.meta

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(meta?.name ?: "تفاصيل", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع") } }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(0.dp)) {
            // Background header
            item {
                Box(modifier = Modifier.fillMaxWidth().height(220.dp).background(MaterialTheme.colorScheme.surface)) {
                    meta?.background?.let {
                        AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
            item {
                Row(modifier = Modifier.padding(16.dp)) {
                    PosterImage(url = meta?.poster, contentDescription = meta?.name, modifier = Modifier.width(110.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(meta?.name ?: id, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.size(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            meta?.imdbRating?.let { item { InfoChip("★ $it") } }
                            meta?.releaseInfoText?.let { item { InfoChip(it) } }
                            meta?.runtimeText?.let { item { InfoChip(it) } }
                            item { InfoChip(type) }
                        }
                        meta?.genres?.takeIf { it.isNotEmpty() }?.let { genres ->
                            Spacer(Modifier.size(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(genres) { InfoChip(it) } }
                        }
                    }
                }
            }
            meta?.description?.let {
                item { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            }

            // Episodes (series)
            if (meta?.videos?.isNotEmpty() == true) {
                item { SectionTitle("الحلقات", modifier = Modifier.padding(horizontal = 16.dp)) }
                val sorted = meta!!.videos.sortedWith(compareBy({ it.season ?: 0 }, { it.episodeNumber ?: 0 }))
                items(sorted, key = { it.id }) { video ->
                    val epId = video.id.ifBlank { buildEpisodeId(id, video.season, video.episodeNumber) }
                    EpisodeRow(
                        title = video.displayTitle,
                        subtitle = listOfNotNull(
                            video.season?.let { "موسم $it" },
                            video.episodeNumber?.let { "حلقة $it" }
                        ).joinToString(" • "),
                        thumbnail = video.thumbnail,
                        selected = selectedEpisodeId == epId,
                        onClick = {
                            selectedEpisodeId = epId
                            viewModel.loadStreams(type, epId)
                        }
                    )
                }
            }

            // Streams
            item { SectionTitle(if (selectedEpisodeId != null) "البثوث (الحلقة)" else "البثوث", modifier = Modifier.padding(horizontal = 16.dp)) }
            if (state.loadingStreams) {
                item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else if (state.streams.isEmpty()) {
                item {
                    Text(
                        "لا توجد بثوث متاحة من الإضافات المفعّلة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            } else {
                items(state.streams, key = { it.addonId + it.stream.displayTitle + (it.stream.url ?: it.stream.infoHash ?: "") }) { attributed ->
                    StreamRow(
                        stream = attributed.stream,
                        addonName = attributed.addonName,
                        onPlay = { onPlay(it, attributed.stream.displayTitle, state.subtitles.mapNotNull { s -> s.subtitle }) },
                        onExternal = { onExternalPlay(it, attributed.stream.displayTitle) }
                    )
                }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }
}

private fun buildEpisodeId(baseId: String, season: Int?, episode: Int?): String =
    if (season != null && episode != null) "$baseId:$season:$episode" else baseId

@Composable
private fun EpisodeRow(title: String, subtitle: String, thumbnail: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!thumbnail.isNullOrBlank()) {
            AsyncImage(model = thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp)))
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StreamRow(stream: Stream, addonName: String, onPlay: (String) -> Unit, onExternal: (String) -> Unit) {
    val playable = stream.playableUrl()
    Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), shape = RoundedCornerShape(10.dp), tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(stream.displayTitle, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(addonName + " • " + kindLabel(stream.kind), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (stream.kind) {
                    Stream.Kind.URL, Stream.Kind.YOUTUBE -> {
                        Button(onClick = { playable?.let(onPlay) }, enabled = playable != null) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp)); Text("تشغيل")
                        }
                    }
                    Stream.Kind.EXTERNAL, Stream.Kind.TORRENT -> {
                        Button(onClick = { playable?.let(onExternal) }, enabled = playable != null) {
                            Text(if (stream.kind == Stream.Kind.TORRENT) "فتح التورنت" else "فتح خارجيًا")
                        }
                    }
                    Stream.Kind.UNKNOWN -> Text("بث غير مدعوم", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun kindLabel(kind: Stream.Kind): String = when (kind) {
    Stream.Kind.URL -> "رابط مباشر"
    Stream.Kind.TORRENT -> "تورنت"
    Stream.Kind.YOUTUBE -> "YouTube"
    Stream.Kind.EXTERNAL -> "خارجي"
    Stream.Kind.UNKNOWN -> "غير معروف"
}
