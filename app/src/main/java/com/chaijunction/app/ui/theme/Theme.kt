package com.chaijunction.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Material 3 color scheme seeded by [PrimaryBlue] per spec Section 1.4.
 *
 * Slot mapping follows spec's semantic intent:
 *   - primary         → PrimaryBlue           (brand)
 *   - primaryContainer→ LightBlue             (subtle brand tint)
 *   - secondary       → SecondaryBlue         (supporting actions)
 *   - tertiary        → SuccessGreen          (income / stock-in surfaces)
 *   - error           → DangerRed             (expense / destructive)
 *   - background      → BackgroundGray        (app backdrop)
 *   - surface         → White                 (cards)
 *
 * AlertOrange from the palette is used ad-hoc (e.g. low-stock banners) and is not
 * mapped to an M3 slot — M3 has no "warning" slot.
 *
 * MVP is light-theme only per spec (no dark-mode variant listed in Section 1.4).
 */
private val ChaiLightColorScheme = lightColorScheme(
    primary            = PrimaryBlue,
    onPrimary          = Color.White,
    primaryContainer   = LightBlue,
    onPrimaryContainer = DarkText,
    secondary          = SecondaryBlue,
    onSecondary        = Color.White,
    secondaryContainer = LightBlue,
    onSecondaryContainer = DarkText,
    tertiary           = SuccessGreen,
    onTertiary         = Color.White,
    background         = BackgroundGray,
    onBackground       = DarkText,
    surface            = Color.White,
    onSurface          = DarkText,
    surfaceVariant     = LightBlue,
    onSurfaceVariant   = DarkText,
    error              = DangerRed,
    onError            = Color.White
)

@Composable
fun ChaiJunctionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChaiLightColorScheme,
        typography  = ChaiTypography,
        content     = content
    )
}
