package com.brex.booster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.brex.booster.navigation.BrexApp
import com.brex.booster.ui.theme.BrexBoosterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BrexBoosterTheme {
                BrexApp()
            }
        }
    }
}
