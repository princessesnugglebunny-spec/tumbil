package com.tumbil.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.tumbil.app.ui.TumbilApp
import com.tumbil.app.ui.theme.TumbilTheme

/** The single activity hosting the Compose application. */
class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as TumbilApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TumbilTheme {
                TumbilApp(container)
            }
        }
    }

    override fun onStop() {
        container.flush()
        super.onStop()
    }
}
