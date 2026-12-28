package io.bitcraftmap.ru

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bitcraftmap.ru.data.ThemeMode
import io.bitcraftmap.ru.ui.BitCraftRoot
import io.bitcraftmap.ru.ui.theme.BitCraftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as BitCraftApp
        setContent {
            val theme by app.container.settings.theme.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
            BitCraftTheme(theme) {
                BitCraftRoot(app.container)
            }
        }
    }
}
