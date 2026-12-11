package com.rankly.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rankly.app.ui.RanklyRootScreen
import com.rankly.app.ui.theme.PoorksTheme

/**
 * Entry point Android: tema brand sempre scuro, contenuto edge-to-edge (obbligatorio da
 * Android 15 con targetSdk 35) e navigazione/stato gestiti dal layer Compose MVVM.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Barre di sistema trasparenti con icone chiare sul fondo navy.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            PoorksTheme {
                RanklyRootScreen()
            }
        }
    }
}
