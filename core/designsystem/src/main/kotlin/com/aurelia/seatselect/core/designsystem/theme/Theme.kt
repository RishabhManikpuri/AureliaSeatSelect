package com.aurelia.seatselect.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Scheme = darkColorScheme(
    primary = Aurelia.TextPrimary,
    onPrimary = Aurelia.Ink,
    background = Aurelia.Ink,
    surface = Aurelia.Charcoal,
    onSurface = Aurelia.TextPrimary,
)

/** The chrome is always dark charcoal over bright scenes, so there is no light scheme. */
@Composable
fun AureliaSeatSelectTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Typography, content = content)
}
