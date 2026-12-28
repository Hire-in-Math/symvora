package com.symvora.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import com.symvora.app.data.Look
import com.symvora.app.ui.SymvoraScreens
import com.symvora.app.ui.theme.SymvoraTheme

class MainActivity : ComponentActivity() {
    private val model: SymvoraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = when (model.look) {
                Look.System -> isSystemInDarkTheme()
                Look.Light -> false
                Look.Dark -> true
            }
            // The answer has a coloured header, which needs white status icons in either theme.
            val darkTop = dark || model.screen is Screen.Result
            LaunchedEffect(darkTop) {
                val clear = Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (darkTop) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear),
                    navigationBarStyle = SystemBarStyle.dark(clear), // It always sits on the green.
                )
            }
            SymvoraTheme(dark = dark, textScale = model.textSize.scale) {
                SymvoraScreens(model)
            }
        }
    }
}
