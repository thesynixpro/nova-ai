package com.novaai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import com.novaai.ui.NovaNavHost
import com.novaai.ui.theme.NovaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NovaTheme {
                NovaAppRoot()
            }
        }
    }
}

@Composable
private fun NovaAppRoot() {
    NovaNavHost()
}
