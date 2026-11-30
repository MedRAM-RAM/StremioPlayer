package com.stremio.player

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.stremio.player.ui.AppNavigation
import com.stremio.player.ui.theme.StremioPlayerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val app: StremioApplication get() = application as StremioApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Support stremio:// addon-install links passed to the activity.
        handleAddonDeepLink(intent)

        setContent {
            StremioPlayerTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavigation(repository = app.container.repository)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAddonDeepLink(intent)
    }

    private fun handleAddonDeepLink(intent: Intent?) {
        val data: android.net.Uri = intent?.data ?: return
        val raw = data.toString()
        // stremio://...  -> install, or https://.../manifest.json -> install
        val looksLikeAddon = raw.startsWith("stremio://", true) || raw.endsWith("manifest.json", true)
        if (looksLikeAddon) {
            lifecycleScope.launch {
                app.container.repository.installAddon(raw)
            }
        }
    }
}
