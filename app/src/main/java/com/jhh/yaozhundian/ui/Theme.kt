package com.jhh.yaozhundian.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Primary = Color(0xFF2E7D5B)
private val PrimaryDark = Color(0xFF81C4A4)

private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8EFD9),
    onPrimaryContainer = Color(0xFF0B3B28),
    secondary = Color(0xFF4F6D60),
)

private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = Color(0xFF003825),
    primaryContainer = Color(0xFF0B3B28),
    onPrimaryContainer = Color(0xFFC8EFD9),
    secondary = Color(0xFFB4CCBE),
)

@Composable
fun YaoZhunDianTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
