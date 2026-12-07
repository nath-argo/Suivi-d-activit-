package com.nathargo.suivi.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E6B34),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2F2B7),
    onPrimaryContainer = Color(0xFF002105),
    secondary = Color(0xFF52634F),
    tertiary = Color(0xFF38656A),
)

private val DarkColors = darkColorScheme(
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceContainerLow = Color(0xFF0A0A0C),
    surfaceContainer = Color(0xFF101012),
    surfaceContainerHigh = Color(0xFF17171A),
    surfaceContainerHighest = Color(0xFF1E1E22),
    primary = Color(0xFF97D699),
    onPrimary = Color(0xFF00390F),
    primaryContainer = Color(0xFF14521F),
    onPrimaryContainer = Color(0xFFB2F2B7),
    secondary = Color(0xFFB9CCB3),
    tertiary = Color(0xFFA2CED4),
)

/**
 * Thème Material 3 : couleurs dynamiques Material You sur Android 12+ (repli
 * statique sinon). Mode sombre = noir AMOLED véritable : les surfaces sont
 * forçées au noir pur (0x000000) avec des conteneurs très sombres, seules les
 * teintes d'accent (primary/secondary/tertiary et leurs conteneurs) restent
 * celles du thème de l'appareil.
 */
@Composable
fun SuiviTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            val dynamic = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (darkTheme) dynamic.amoledBlack() else dynamic
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}

/** Surfaces du mode sombre forcées au noir AMOLED (accents Material You conservés). */
private fun androidx.compose.material3.ColorScheme.amoledBlack(): androidx.compose.material3.ColorScheme = copy(
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0C),
    surfaceContainer = Color(0xFF101012),
    surfaceContainerHigh = Color(0xFF17171A),
    surfaceContainerHighest = Color(0xFF1E1E22),
    surfaceVariant = Color(0xFF1B1B1F),
    surfaceTint = primary,
)
