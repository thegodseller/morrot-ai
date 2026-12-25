package com.morrot.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.morrot.ai.ui.screens.MorRotRootScreen
import com.morrot.ai.ui.theme.MorRotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MorRotTheme {
                MorRotRootScreen()
            }
        }
    }
}
