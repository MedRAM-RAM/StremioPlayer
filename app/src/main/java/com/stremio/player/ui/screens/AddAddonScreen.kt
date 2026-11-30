package com.stremio.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stremio.player.ui.viewmodel.AddonsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAddonScreen(
    viewModel: AddonsViewModel,
    onBack: () -> Unit,
    onInstalled: () -> Unit
) {
    var url by remember { mutableStateOf("") }
    val installing by viewModel.installing.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AddonsViewModel.Event.Installed -> {
                    snackbarHostState.showSnackbar("تمت إضافة الإضافة: ${event.name}")
                    onInstalled()
                }
                is AddonsViewModel.Event.Error -> snackbarHostState.showSnackbar(event.message)
                is AddonsViewModel.Event.Removed -> Unit
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("إضافة إضافة Stremio") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "أدخل رابط الإضافة (رابط manifest.json) أو رابط stremio://",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("رابط الإضافة") },
                placeholder = { Text("https://example.com/manifest.json") },
                singleLine = true,
                enabled = !installing
            )
            Button(
                onClick = { viewModel.install(url) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !installing && url.isNotBlank()
            ) {
                if (installing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text("جارٍ التحقق...")
                } else {
                    Text("تثبيت")
                }
            }

            Spacer(Modifier.size(8.dp))
            Text("ملاحظات", style = MaterialTheme.typography.titleSmall)
            Text(
                "• أي إضافة Stremio متوافقة تُعرض من رابطها.\n" +
                    "• الروابط بصيغة stremio:// تُحوّل تلقائيًا.\n" +
                    "• تُحفظ الإضافات محليًا على جهازك.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
