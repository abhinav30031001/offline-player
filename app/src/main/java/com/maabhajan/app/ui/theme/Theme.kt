package com.maabhajan.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalFontScale = compositionLocalOf { 1.0f }

private val MaaBhajanColorScheme = lightColorScheme(
    primary = SaffronPrimary,
    onPrimary = Color.White,
    secondary = MaroonDeep,
    onSecondary = Color.White,
    background = CreamBackground,
    onBackground = TextPrimary,
    surface = CreamCard,
    onSurface = TextPrimary,
    outline = CreamBorder
)

@Composable
fun MaaBhajanTheme(
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val s = fontScale.coerceIn(1.0f, 1.35f)
    val typography = Typography(
        titleLarge = TextStyle(fontSize = (20 * s).sp, fontWeight = FontWeight.Bold, color = TextPrimary),
        titleMedium = TextStyle(fontSize = (16 * s).sp, fontWeight = FontWeight.SemiBold, color = TextPrimary),
        bodyMedium = TextStyle(fontSize = (14 * s).sp, color = TextSecondary),
        labelLarge = TextStyle(fontSize = (14 * s).sp, fontWeight = FontWeight.SemiBold)
    )
    CompositionLocalProvider(LocalFontScale provides s) {
        MaterialTheme(
            colorScheme = MaaBhajanColorScheme,
            typography = typography,
            content = content
        )
    }
}
