package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.configureAppCheck
import com.example.data.AccessoryCatalogRepository
import com.example.data.LaptopCatalogRepository
import com.example.data.SavedLaptopsStore
import com.example.ui.LaptopScoutApp
import com.example.ui.theme.LaptopScoutTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        LaptopCatalogRepository.init(applicationContext)
        AccessoryCatalogRepository.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            val prefsStore = remember { SavedLaptopsStore(applicationContext) }
            val isDarkMode by prefsStore.darkModeFlow.collectAsStateWithLifecycle(initialValue = false)
            val scope = rememberCoroutineScope()

            LaunchedEffect(isDarkMode) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkMode) {
                        SystemBarStyle.dark(android.graphics.Color.BLACK)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDarkMode) {
                        SystemBarStyle.dark(android.graphics.Color.BLACK)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            LaptopScoutTheme(darkTheme = isDarkMode) {
                LaptopScoutApp(
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = { nextDark ->
                        scope.launch { prefsStore.setDarkMode(nextDark) }
                    }
                )
            }
        }
    }
}
