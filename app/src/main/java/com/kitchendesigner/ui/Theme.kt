package com.kitchendesigner.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Light or dark theme, following the phone's setting. */
@Composable
fun KitchenTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF80CBC4))
    } else {
        lightColorScheme(primary = Color(0xFF2E7D6B))
    }
    MaterialTheme(colorScheme = colors, content = content)
}
