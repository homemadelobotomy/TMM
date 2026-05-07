package com.example.bgreplace.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.example.bgreplace.ui.camera.CameraScreen
import com.example.bgreplace.ui.theme.BGReplaceTheme

/**
 * Единственная Activity приложения.
 * Устанавливает Compose-контент и полноэкранный режим (edge-to-edge).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BGReplaceTheme {
                CameraScreen()
            }
        }
    }
}
