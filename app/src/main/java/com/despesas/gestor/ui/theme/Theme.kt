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

// Paleta "Ameixa & Pêssego": um roxo-ameixa profundo como cor principal,
// pêssego como acento quente, sobre um fundo cor de papel. Calma e limpa,
// mas com personalidade própria.
val Plum900 = Color(0xFF241A5C)
val Plum700 = Color(0xFF3D2C8D)
val Plum500 = Color(0xFF6E56F0)
val Plum200 = Color(0xFFB9AEFF)
val Plum50 = Color(0xFFEEEAFF)
val Peach = Color(0xFFFF7A59)
val PeachSoft = Color(0xFFFFE3D9)
val Mint = Color(0xFF22A57A)
val Danger = Color(0xFFE5484D)

private val LightColors = lightColorScheme(
    primary = Plum700,
    onPrimary = Color.White,
    primaryContainer = Plum50,
    onPrimaryContainer = Plum900,
    secondary = Plum500,
    onSecondary = Color.White,
    tertiary = Peach,
    onTertiary = Color.White,
    tertiaryContainer = PeachSoft,
    onTertiaryContainer = Color(0xFF5C1C08),
    background = Color(0xFFF7F4EF),
    onBackground = Color(0xFF1D1B26),
    surface = Color.White,
    onSurface = Color(0xFF1D1B26),
    surfaceVariant = Color(0xFFF1EDF6),
    onSurfaceVariant = Color(0xFF6B6780),
    error = Danger,
    outline = Color(0xFFDCD6E4),
    outlineVariant = Color(0xFFEAE5EF)
)

private val DarkColors = darkColorScheme(
    primary = Plum200,
    onPrimary = Color(0xFF23185E),
    primaryContainer = Color(0xFF3A2E7A),
    onPrimaryContainer = Plum50,
    secondary = Plum200,
    onSecondary = Color(0xFF23185E),
    tertiary = Color(0xFFFF9B7E),
    onTertiary = Color(0xFF4A1505),
    tertiaryContainer = Color(0xFF5C2A1A),
    onTertiaryContainer = PeachSoft,
    background = Color(0xFF121019),
    onBackground = Color(0xFFECE9F5),
    surface = Color(0xFF1C1926),
    onSurface = Color(0xFFECE9F5),
    surfaceVariant = Color(0xFF2A2638),
    onSurfaceVariant = Color(0xFFB4AEC8),
    error = Color(0xFFFF6B6F),
    outline = Color(0xFF3B3650),
    outlineVariant = Color(0xFF2E2A3D)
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
    get() = Brush.linearGradient(listOf(Plum700, Plum500))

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
