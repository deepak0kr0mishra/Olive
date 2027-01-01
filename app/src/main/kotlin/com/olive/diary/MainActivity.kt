package com.olive.diary

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.olive.diary.ui.theme.LocalOlivePalette
import com.olive.diary.ui.theme.OliveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as OliveApplication).repository

        setContent {
            val themeMode by repository.themeMode.collectAsStateWithLifecycle()
            OliveTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = LocalOlivePalette.current.background,
                ) {
                    OliveNavigation(
                        repository = repository,
                        onSecureWindowChanged = { secure ->
                            if (secure) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as? OliveApplication ?: return
        app.repository.triggerAutoCalendarSync()
    }
}
