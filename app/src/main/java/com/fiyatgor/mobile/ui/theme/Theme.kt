package com.fiyatgor.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val FiyatgorColorScheme = lightColorScheme(
    primary = FiyatgorPrimary,
    background = FiyatgorBackground,
)

@Composable
fun FiyatgorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FiyatgorColorScheme,
        typography = FiyatgorTypography,
        content = content,
    )
}
