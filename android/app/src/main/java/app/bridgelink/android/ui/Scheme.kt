package app.bridgelink.android.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

/** Maps the fixed BridgeLink colours onto Material 3 roles. Colours live in BridgeTheme.kt. */
internal fun scheme(c: BridgeColors) = if (c.dark) {
    darkColorScheme(
        primary = c.teal,
        onPrimary = c.onTeal,
        primaryContainer = c.mint,
        onPrimaryContainer = c.ink,
        secondaryContainer = c.mint,
        onSecondaryContainer = c.teal,
        background = c.bg,
        onBackground = c.ink,
        surface = c.card,
        onSurface = c.ink,
        surfaceVariant = c.card,
        onSurfaceVariant = c.muted,
        surfaceContainer = c.card,
        surfaceContainerHigh = c.card,
        surfaceContainerHighest = c.card,
        surfaceContainerLow = c.card,
        outline = c.line,
        outlineVariant = c.line,
    )
} else {
    lightColorScheme(
        primary = c.teal,
        onPrimary = c.onTeal,
        primaryContainer = c.mint,
        onPrimaryContainer = c.tealDeep,
        secondaryContainer = c.mint,
        onSecondaryContainer = c.tealDeep,
        background = c.bg,
        onBackground = c.ink,
        surface = c.card,
        onSurface = c.ink,
        surfaceVariant = c.card,
        onSurfaceVariant = c.muted,
        surfaceContainer = c.card,
        surfaceContainerHigh = c.card,
        surfaceContainerHighest = c.card,
        surfaceContainerLow = c.card,
        outline = c.line,
        outlineVariant = c.line,
    )
}

internal val LightColors = scheme(LightBridge)
internal val DarkColors = scheme(DarkBridge)
