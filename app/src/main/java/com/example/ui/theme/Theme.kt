package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppTheme = staticCompositionLocalOf { AppTheme.CLASSIC_BENTO }
val LocalBoardThemePalette = staticCompositionLocalOf { AppTheme.CLASSIC_BENTO.getBoardColors() }

@Composable
fun SovereignTheme(
    appTheme: AppTheme = AppTheme.CLASSIC_BENTO,
    content: @Composable () -> Unit
) {
    val colorScheme = appTheme.getColorScheme()
    val boardColors = appTheme.getBoardColors()

    CompositionLocalProvider(
        LocalAppTheme provides appTheme,
        LocalBoardThemePalette provides boardColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
