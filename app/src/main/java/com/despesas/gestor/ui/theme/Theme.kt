package com.despesas.gestor.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

// Paleta "Oceano": azul profundo como cor principal e verde-água como
// acento, sobre um fundo branco-azulado. Fresca, limpa e calma.
val Navy900 = Color(0xFF0B2545)
val Ocean700 = Color(0xFF1B5FC1)
val Ocean500 = Color(0xFF2F86EB)
val Ocean200 = Color(0xFFA6CBFF)
val Ocean50 = Color(0xFFE5F0FF)
val Aqua = Color(0xFF0FB5A6)
val AquaDeep = Color(0xFF0A8F86)
val AquaSoft = Color(0xFFD2F5F0)
val Mint = Color(0xFF22A57A)
val Danger = Color(0xFFE5484D)

private val LightColors = lightColorScheme(
    primary = Ocean700,
    onPrimary = Color.White,
    primaryContainer = Ocean50,
    onPrimaryContainer = Navy900,
    secondary = Ocean500,
    onSecondary = Color.White,
    tertiary = AquaDeep,
    onTertiary = Color.White,
    tertiaryContainer = AquaSoft,
    onTertiaryContainer = Color(0xFF00413B),
    background = Color(0xFFF2F7FA),
    onBackground = Color(0xFF14202B),
    surface = Color.White,
    onSurface = Color(0xFF14202B),
    surfaceVariant = Color(0xFFEAF1F6),
    onSurfaceVariant = Color(0xFF5E6D7A),
    error = Danger,
    outline = Color(0xFFD3DEE7),
    outlineVariant = Color(0xFFE3EBF1)
)

private val DarkColors = darkColorScheme(
    primary = Ocean200,
    onPrimary = Color(0xFF0A2A57),
    primaryContainer = Color(0xFF173E73),
    onPrimaryContainer = Ocean50,
    secondary = Ocean200,
    onSecondary = Color(0xFF0A2A57),
    tertiary = Color(0xFF5FE0D2),
    onTertiary = Color(0xFF003733),
    tertiaryContainer = Color(0xFF0D4A45),
    onTertiaryContainer = AquaSoft,
    background = Color(0xFF0C141B),
    onBackground = Color(0xFFE6EEF4),
    surface = Color(0xFF15202A),
    onSurface = Color(0xFFE6EEF4),
    surfaceVariant = Color(0xFF213040),
    onSurfaceVariant = Color(0xFFA9B9C7),
    error = Color(0xFFFF6B6F),
    outline = Color(0xFF33475A),
    outlineVariant = Color(0xFF263646)
)

private val AppTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 36.sp, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.8.sp)
)

private val AppShapes = Shapes(
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(26.dp)
)

/** Gradiente de assinatura da app (cartões de destaque). */
val SignatureGradient: Brush
    get() = Brush.linearGradient(listOf(Ocean700, AquaDeep))

/**
 * Verdadeiro quando o ecrã é largo (PC, tablet, telemóvel deitado): a app usa
 * uma barra lateral e layouts em várias colunas.
 */
val LocalWideLayout = compositionLocalOf { false }

@Composable
fun GestorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
