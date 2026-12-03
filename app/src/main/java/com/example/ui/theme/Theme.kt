package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val DarkColorScheme = darkColorScheme(
    primary = ForestPrimaryDark,
    onPrimary = OnForestDark,
    primaryContainer = ForestContainerDark,
    onPrimaryContainer = OnForestContainerDark,
    secondary = AntiqueGoldDark,
    onSecondary = OnAntiqueGoldDark,
    secondaryContainer = AntiqueGoldContainerDark,
    onSecondaryContainer = OnAntiqueGoldContainerDark,
    tertiary = SageTertiaryDark,
    onTertiary = OnSageTertiaryDark,
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = OnSageContainerDark,
    background = ArchiveBackgroundDark,
    onBackground = InkOnBackgroundDark,
    surface = ArchiveSurfaceDark,
    onSurface = InkOnBackgroundDark,
    surfaceVariant = ArchiveSurfaceVariantDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = ArchiveBackgroundDark,
    surfaceContainerLow = ArchiveSurfaceDark,
    surfaceContainer = ArchiveSurfaceHighDark,
    surfaceContainerHigh = ArchiveSurfaceHighDark,
    surfaceContainerHighest = ArchiveSurfaceVariantDark,
    outline = WarmOutlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimaryLight,
    onPrimary = OnForestLight,
    primaryContainer = ForestContainerLight,
    onPrimaryContainer = OnForestContainerLight,
    secondary = AntiqueGoldLight,
    onSecondary = OnAntiqueGoldLight,
    secondaryContainer = AntiqueGoldContainerLight,
    onSecondaryContainer = OnAntiqueGoldContainerLight,
    tertiary = SageTertiaryLight,
    onTertiary = OnSageTertiaryLight,
    tertiaryContainer = SageContainerLight,
    onTertiaryContainer = OnSageContainerLight,
    background = ParchmentBackgroundLight,
    onBackground = InkOnBackgroundLight,
    surface = ParchmentSurfaceLight,
    onSurface = InkOnBackgroundLight,
    surfaceVariant = ParchmentSurfaceVariantLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerHigh = ParchmentSurfaceHighLight,
    outline = WarmOutlineLight
)

val OpenShelfShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OpenShelfTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OpenShelfTypography,
        shapes = OpenShelfShapes,
        content = content
    )
}
