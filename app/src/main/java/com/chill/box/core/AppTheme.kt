package com.chill.box.core

import androidx.compose.ui.graphics.lerp
import android.graphics.Typeface
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.chill.box.R

data class TileVisualStyle(
    val top: Color,
    val side: Color,
    val rim: Color,
    val textColor: Color
)

data class AppPalette(
    val theme: GameTheme,
    val visualStyle: VisualStyle,
    val areEffectsEnabled: Boolean,
    val isDarkSurface: Boolean,
    val isHighContrast: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val bgGlow: Color,
    val surface: Color,
    val surfaceTop: Color,
    val surfaceAlt: Color,
    val surfaceLip: Color,
    val surfaceHighlight: Color,
    val recessedFill: Color,
    val recessedShadow: Color,
    val border: Color,
    val comicInk: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentSage: Color,
    val accentSageLip: Color,
    val accentSageSoft: Color,
    val onAccent: Color,
    val accentBlue: Color,
    val accentBlueSoft: Color,
    val accentGoldSoft: Color,
    val accentRose: Color,
    val accentRoseLip: Color,
    val onRose: Color,
    val lockedCard: Color,
    val switchCheckedThumb: Color,
    val switchUncheckedThumb: Color,
    val switchUncheckedTrack: Color,
    val switchUncheckedBorder: Color,
    // Playfield canvas tokens
    val openHexTop: Color,
    val openHexHover: Color,
    val openHexPillar: Color,
    val openHexStroke: Color,
    val lockedHexFill: Color,
    val lockedHexStroke: Color,
    val lockedHexText: Color,
    val shadowColor: Color,
    val hammerHighlight: Color,
    val dragHighlight: Color,
    val sidebarAlpha: Float,
    val trayBackdropAlpha: Float,
    val tileRimAlpha: Float,
    val tileRimWidth: Float,
    val tileNumberScale: Float,
    val powerProfile: PowerProfile = PowerProfile.BALANCED,
    val warm: Boolean = false
) {
    val useShaders get() = !warm && areEffectsEnabled && !isHighContrast && powerProfile != PowerProfile.ECO
    val isRetro: Boolean get() = visualStyle == VisualStyle.RETRO_8BIT
    val isArcade16: Boolean get() = visualStyle == VisualStyle.ARCADE_16BIT
    val isLowPoly: Boolean get() = visualStyle == VisualStyle.LOW_POLY_3D
    val isCartoon: Boolean get() = visualStyle == VisualStyle.CARTOON
    val isPixelFamily: Boolean get() = isRetro || isArcade16

    fun shape(cartoonDp: Dp): CornerBasedShape = when (visualStyle) {
        VisualStyle.RETRO_8BIT -> RoundedCornerShape(2.dp)
        VisualStyle.ARCADE_16BIT -> RoundedCornerShape((cartoonDp.value * 0.30f).coerceIn(4f, 7f).dp)
        VisualStyle.LOW_POLY_3D -> CutCornerShape((cartoonDp.value * 0.42f).coerceIn(5f, 13f).dp)
        VisualStyle.CARTOON -> RoundedCornerShape(cartoonDp)
    }

    fun cornerPx(cartoonDp: Float, density: Float): CornerRadius = when (visualStyle) {
        VisualStyle.RETRO_8BIT -> CornerRadius(2f * density, 2f * density)
        VisualStyle.ARCADE_16BIT -> CornerRadius((cartoonDp * 0.30f).coerceIn(4f, 7f) * density, (cartoonDp * 0.30f).coerceIn(4f, 7f) * density)
        VisualStyle.LOW_POLY_3D -> CornerRadius((cartoonDp * 0.16f).coerceIn(2f, 5f) * density, (cartoonDp * 0.16f).coerceIn(2f, 5f) * density)
        VisualStyle.CARTOON -> CornerRadius(cartoonDp * density, cartoonDp * density)
    }

    fun frameBorderDp(cartoonDp: Dp = 2.dp): Dp = when {
        isHighContrast -> 2.5.dp
        isRetro -> 2.6.dp
        isArcade16 -> 2.4.dp
        isLowPoly -> 1.8.dp
        else -> cartoonDp
    }

    fun lipDp(cartoonDp: Dp = 4.dp): Dp = when {
        isHighContrast -> 0.dp
        isRetro -> (cartoonDp.value * 0.9f).dp
        isArcade16 -> (cartoonDp.value * 1.0f).dp
        isLowPoly -> (cartoonDp.value * 1.1f).dp
        else -> cartoonDp
    }

    // Ten immutable styles per palette. The hot draw path only indexes the array.
    private val materials = Array(TileColor.entries.size) { makeTileStyle(TileColor.entries[it]) }
    fun tileStyle(color: TileColor): TileVisualStyle = materials[color.ordinal]

    private fun makeTileStyle(color: TileColor): TileVisualStyle {
        if (theme == GameTheme.HIGH_CONTRAST) {
            val base = when (color) {
                TileColor.SAGE -> TileVisualStyle(Color(0xFF2EE64B), Color(0xFF148A27), Color(0xFFFFFFFF), Color(0xFF000000))
                TileColor.DUSTY_ROSE -> TileVisualStyle(Color(0xFFFF66B2), Color(0xFFB3246C), Color(0xFFFFFFFF), Color(0xFF000000))
                TileColor.BUTTER -> TileVisualStyle(Color(0xFFFFEA00), Color(0xFFB5A000), Color(0xFFFFFFFF), Color(0xFF000000))
                TileColor.LAVENDER -> TileVisualStyle(Color(0xFFCC80FF), Color(0xFF7B32B3), Color(0xFFFFFFFF), Color(0xFF000000))
                TileColor.POWDER_BLUE -> TileVisualStyle(Color(0xFF3399FF), Color(0xFF145CA8), Color(0xFFFFFFFF), Color(0xFF000000))
                TileColor.APRICOT -> TileVisualStyle(Color(0xFFFF8800), Color(0xFFB35800), Color(0xFFFFFFFF), Color(0xFF000000))
                TileColor.CLAY -> TileVisualStyle(Color(0xFF00E5FF), Color(0xFF008FA3), Color(0xFFFFFFFF), Color(0xFF000000))
                TileColor.CRIMSON -> TileVisualStyle(Color(0xFFFF1A1A), Color(0xFFA80000), Color(0xFFFFFFFF), Color.Black)
                TileColor.INDIGO -> TileVisualStyle(Color(0xFF0022AA), Color(0xFF001166), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
                TileColor.COCOA -> TileVisualStyle(Color(0xFF9E5929), Color(0xFF633414), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
            }
            // Keep the face and its text contrast invariant across styles.
            return when (visualStyle) {
                VisualStyle.RETRO_8BIT -> base
                VisualStyle.ARCADE_16BIT -> base.copy(side = lerp(base.side, Color.Black, .32f), rim = Color(0xFFFFF1B2))
                VisualStyle.LOW_POLY_3D -> base.copy(side = lerp(base.side, Color.Black, .49f), rim = lerp(base.top, Color.White, .64f))
                VisualStyle.CARTOON -> base.copy(side = lerp(base.side, base.top, .18f))
            }
        }

        if (isRetro) {
            // 1. Classic NES / Famicom crisp vivid 8-bit arcade colors
            return when (color) {
                TileColor.SAGE -> TileVisualStyle(Color(0xFF38D973), Color(0xFF1B8A45), Color(0xFFA6FFBF), Color(0xFF0B2B17))
                TileColor.DUSTY_ROSE -> TileVisualStyle(Color(0xFFFF5CA8), Color(0xFFB52B6E), Color(0xFFFFB5D8), Color(0xFFFFFFFF))
                TileColor.BUTTER -> TileVisualStyle(Color(0xFFFFDF38), Color(0xFFC2960A), Color(0xFFFFF6A8), Color(0xFF261D04))
                TileColor.LAVENDER -> TileVisualStyle(Color(0xFFB86BFF), Color(0xFF7632B8), Color(0xFFE6C4FF), Color(0xFFFFFFFF))
                TileColor.POWDER_BLUE -> TileVisualStyle(Color(0xFF42B6FF), Color(0xFF1B70B8), Color(0xFFA6DCFF), Color(0xFF09223B))
                TileColor.APRICOT -> TileVisualStyle(Color(0xFFFF8533), Color(0xFFBA4E0D), Color(0xFFFFCCA3), Color(0xFF2B1103))
                TileColor.CLAY -> TileVisualStyle(Color(0xFF2AE0D8), Color(0xFF138F8C), Color(0xFFA6FFF9), Color(0xFF082929))
                TileColor.CRIMSON -> TileVisualStyle(Color(0xFFE62937), Color(0xFF99121D), Color(0xFFFF8F97), Color(0xFFFFFFFF))
                TileColor.INDIGO -> TileVisualStyle(Color(0xFF263AC9), Color(0xFF132085), Color(0xFF8C9BFF), Color(0xFFFFFFFF))
                TileColor.COCOA -> TileVisualStyle(Color(0xFF915230), Color(0xFF5C3019), Color(0xFFD99E7C), Color(0xFFFFFFFF))
            }
        }

        if (isArcade16) {
            // 2. Rich SNES / 16-Bit Arcade emerald-jungle & temple jewel tones
            return when (color) {
                TileColor.SAGE -> TileVisualStyle(Color(0xFF36C96D), Color(0xFF196E3B), Color(0xFFB8FFD1), Color(0xFF092413))
                TileColor.DUSTY_ROSE -> TileVisualStyle(Color(0xFFE8568C), Color(0xFF96244F), Color(0xFFFFB3D0), Color(0xFFFFFFFF))
                TileColor.BUTTER -> TileVisualStyle(Color(0xFFF7C931), Color(0xFFAD7B0E), Color(0xFFFFF0A6), Color(0xFF2B1E02))
                TileColor.LAVENDER -> TileVisualStyle(Color(0xFFA666F2), Color(0xFF5E2B9E), Color(0xFFE0C2FF), Color(0xFFFFFFFF))
                TileColor.POWDER_BLUE -> TileVisualStyle(Color(0xFF389EE8), Color(0xFF1A588F), Color(0xFFA6DCFF), Color(0xFFFFFFFF))
                TileColor.APRICOT -> TileVisualStyle(Color(0xFFF27D35), Color(0xFFA14311), Color(0xFFFFC79E), Color(0xFF290F02))
                TileColor.CLAY -> TileVisualStyle(Color(0xFF26C9BD), Color(0xFF117570), Color(0xFFA8FAF4), Color(0xFF072624))
                TileColor.CRIMSON -> TileVisualStyle(Color(0xFFD92B3A), Color(0xFF85101B), Color(0xFFFF919A), Color(0xFFFFFFFF))
                TileColor.INDIGO -> TileVisualStyle(Color(0xFF3349C7), Color(0xFF19277A), Color(0xFF9BA8FF), Color(0xFFFFFFFF))
                TileColor.COCOA -> TileVisualStyle(Color(0xFF9E6234), Color(0xFF5E3618), Color(0xFFE6BA95), Color(0xFFFFFFFF))
            }
        }

        if (isLowPoly) {
            // 3. Low-Poly 3D architectural flat-shaded crystal tones (strong lit-vs-shadow value step!)
            return when (color) {
                TileColor.SAGE -> TileVisualStyle(Color(0xFF58D47C), Color(0xFF2B8C4A), Color(0xFFC2FAD1), Color(0xFF0D2B17))
                TileColor.DUSTY_ROSE -> TileVisualStyle(Color(0xFFF56F9B), Color(0xFFB33862), Color(0xFFFFC4D8), Color(0xFF2B0B17))
                TileColor.BUTTER -> TileVisualStyle(Color(0xFFFFD84D), Color(0xFFC49212), Color(0xFFFFF3B8), Color(0xFF2B2004))
                TileColor.LAVENDER -> TileVisualStyle(Color(0xFFB07CF7), Color(0xFF6B3DB5), Color(0xFFE3CCFF), Color(0xFFFFFFFF))
                TileColor.POWDER_BLUE -> TileVisualStyle(Color(0xFF4CA8F5), Color(0xFF2263A8), Color(0xFFBAE0FF), Color(0xFF0A2038))
                TileColor.APRICOT -> TileVisualStyle(Color(0xFFFF9248), Color(0xFFBD5315), Color(0xFFFFD4B3), Color(0xFF2B1203))
                TileColor.CLAY -> TileVisualStyle(Color(0xFF3AD4C9), Color(0xFF19857E), Color(0xFFB5F7F2), Color(0xFF072624))
                TileColor.CRIMSON -> TileVisualStyle(Color(0xFFE63946), Color(0xFF941722), Color(0xFFFFA1A8), Color(0xFFFFFFFF))
                TileColor.INDIGO -> TileVisualStyle(Color(0xFF3B52D9), Color(0xFF1E2D8C), Color(0xFFA6B4FF), Color(0xFFFFFFFF))
                TileColor.COCOA -> TileVisualStyle(Color(0xFF965E3B), Color(0xFF5C351E), Color(0xFFE0B89C), Color(0xFFFFFFFF))
            }
        }

        // 4. MODERN CARTOON 2D palette (juicy vibrant tones with crisp dark ink contrast)
        return when (theme) {
            GameTheme.PASTEL -> TileVisualStyle(
                top = color.top,
                side = color.side,
                rim = color.rim,
                textColor = if (color == TileColor.CRIMSON || color == TileColor.INDIGO || color == TileColor.COCOA) {
                    Color(0xFFFFFFFF)
                } else {
                    Color(0xFF252D3A)
                }
            )
            GameTheme.DARK -> when (color) {
                TileColor.SAGE -> TileVisualStyle(Color(0xFF6CD67A), Color(0xFF429C4F), Color(0xFFA9F2B2), Color(0xFF102414))
                TileColor.DUSTY_ROSE -> TileVisualStyle(Color(0xFFF0719A), Color(0xFFB54169), Color(0xFFFFB2CB), Color(0xFF260D16))
                TileColor.BUTTER -> TileVisualStyle(Color(0xFFF5D85B), Color(0xFFBD9F2A), Color(0xFFFFF0A8), Color(0xFF261E07))
                TileColor.LAVENDER -> TileVisualStyle(Color(0xFFB884F2), Color(0xFF7F4EBA), Color(0xFFDEC2FF), Color(0xFF1C0E2B))
                TileColor.POWDER_BLUE -> TileVisualStyle(Color(0xFF63A2F5), Color(0xFF396EB8), Color(0xFFAACFFF), Color(0xFF0D1B2E))
                TileColor.APRICOT -> TileVisualStyle(Color(0xFFF59356), Color(0xFFBA5F29), Color(0xFFFFC5A0), Color(0xFF291306))
                TileColor.CLAY -> TileVisualStyle(Color(0xFF4ED4CF), Color(0xFF2A9692), Color(0xFFA1F2EE), Color(0xFF0A2424))
                TileColor.CRIMSON -> TileVisualStyle(Color(0xFFE63946), Color(0xFFA31D28), Color(0xFFFF969E), Color(0xFFFFFFFF))
                TileColor.INDIGO -> TileVisualStyle(Color(0xFF384CE0), Color(0xFF1F2EA1), Color(0xFF99A6FF), Color(0xFFFFFFFF))
                TileColor.COCOA -> TileVisualStyle(Color(0xFF915435), Color(0xFF5E331D), Color(0xFFD9A386), Color(0xFFFFFFFF))
            }
            GameTheme.HIGH_CONTRAST -> TileVisualStyle(color.top, color.side, Color.White, Color.Black)
        }
    }
}

// =========================================================================
// 1. 8-BIT RETRO PALETTES (NES / FAMICOM SKY & UNDERGROUND)
// =========================================================================

private val RetroPastelPalette = AppPalette(
    theme = GameTheme.PASTEL,
    visualStyle = VisualStyle.RETRO_8BIT,
    areEffectsEnabled = true,
    isDarkSurface = false,
    isHighContrast = false,
    bgTop = Color(0xFF74C2FF),      // Iconic NES World 1-1 sky blue!
    bgMid = Color(0xFFA6DCFF),
    bgBottom = Color(0xFFCDEEFF),
    bgGlow = Color(0xFFFFFFFF).copy(alpha = 0.35f),
    surface = Color(0xFFEBE4CD),    // Classic retro pixel dialog cream
    surfaceTop = Color(0xFFFFFDF0),
    surfaceAlt = Color(0xFFDDD5B9),
    surfaceLip = Color(0xFF22263A), // Crisp 8-bit 3D shadow block
    surfaceHighlight = Color(0xFFFFFFFF),
    recessedFill = Color(0xFFD2D8E8),
    recessedShadow = Color(0xFF98A2BE),
    border = Color(0xFF1D2030),
    comicInk = Color(0xFF181A28),
    textPrimary = Color(0xFF181A28),
    textSecondary = Color(0xFF464D69),
    accentSage = Color(0xFF2CC966),
    accentSageLip = Color(0xFF147539),
    accentSageSoft = Color(0xFFC4F7D4),
    onAccent = Color(0xFF072613),
    accentBlue = Color(0xFF2F8FFF),
    accentBlueSoft = Color(0xFFC6E3FF),
    accentGoldSoft = Color(0xFFFFEEA0),
    accentRose = Color(0xFFF5476F),
    accentRoseLip = Color(0xFFA31D3D),
    onRose = Color(0xFFFFFFFF),
    lockedCard = Color(0xFFD7D1B8),
    switchCheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedTrack = Color(0xFFA5AFC8),
    switchUncheckedBorder = Color(0xFF1D2030),
    openHexTop = Color(0xFFFAF6E6),
    openHexHover = Color(0xFFFFFFFF),
    openHexPillar = Color(0xFF767F9B),
    openHexStroke = Color(0xFF23283B),
    lockedHexFill = Color(0xFFCDD3E3),
    lockedHexStroke = Color(0xFF5A627D),
    lockedHexText = Color(0xFF3A4158),
    shadowColor = Color(0xFF181A28),
    hammerHighlight = Color(0xFFFF3355),
    dragHighlight = Color(0xFFFFE63B),
    sidebarAlpha = 0.96f,
    trayBackdropAlpha = 0.92f,
    tileRimAlpha = 0.96f,
    tileRimWidth = 2.8f,
    tileNumberScale = 0.68f
)

private val RetroDarkPalette = AppPalette(
    theme = GameTheme.DARK,
    visualStyle = VisualStyle.RETRO_8BIT,
    areEffectsEnabled = true,
    isDarkSurface = true,
    isHighContrast = false,
    bgTop = Color(0xFF0C1124),      // Classic NES World 1-2 Underground midnight!
    bgMid = Color(0xFF121933),
    bgBottom = Color(0xFF080C1A),
    bgGlow = Color(0xFF283770).copy(alpha = 0.35f),
    surface = Color(0xFF1A2345),
    surfaceTop = Color(0xFF2D3E73),
    surfaceAlt = Color(0xFF121933),
    surfaceLip = Color(0xFF060914),
    surfaceHighlight = Color(0xFF6B86D9).copy(alpha = 0.58f),
    recessedFill = Color(0xFF0E1429),
    recessedShadow = Color(0xFF060912),
    border = Color(0xFF5C7DD1),
    comicInk = Color(0xFF070A16),
    textPrimary = Color(0xFFF0F6FF),
    textSecondary = Color(0xFF8FA8E3),
    accentSage = Color(0xFF38E577),
    accentSageLip = Color(0xFF18803F),
    accentSageSoft = Color(0xFF184230),
    onAccent = Color(0xFF052411),
    accentBlue = Color(0xFF3EA8FF),
    accentBlueSoft = Color(0xFF173659),
    accentGoldSoft = Color(0xFF473C14),
    accentRose = Color(0xFFFF527A),
    accentRoseLip = Color(0xFFA82042),
    onRose = Color(0xFFFFFFFF),
    lockedCard = Color(0xFF121830),
    switchCheckedThumb = Color(0xFF052411),
    switchUncheckedThumb = Color(0xFFC2D4FF),
    switchUncheckedTrack = Color(0xFF2A3661),
    switchUncheckedBorder = Color(0xFF5C7DD1),
    openHexTop = Color(0xFF233057),
    openHexHover = Color(0xFF34477D),
    openHexPillar = Color(0xFF0D1226),
    openHexStroke = Color(0xFF6386DE),
    lockedHexFill = Color(0xFF141B36),
    lockedHexStroke = Color(0xFF455E9E),
    lockedHexText = Color(0xFF8CA6E0),
    shadowColor = Color(0xFF04060D),
    hammerHighlight = Color(0xFFFF4066),
    dragHighlight = Color(0xFFFFEB3B),
    sidebarAlpha = 0.96f,
    trayBackdropAlpha = 0.92f,
    tileRimAlpha = 0.92f,
    tileRimWidth = 2.8f,
    tileNumberScale = 0.68f
)

// =========================================================================
// 2. 16-BIT ARCADE PALETTES (SNES JUNGLE TEMPLE & METALLIC HUD)
// =========================================================================

private val Arcade16PastelPalette = AppPalette(
    theme = GameTheme.PASTEL,
    visualStyle = VisualStyle.ARCADE_16BIT,
    areEffectsEnabled = true,
    isDarkSurface = false,
    isHighContrast = false,
    bgTop = Color(0xFFC5EBD7),      // Sunlit 16-bit tropical canopy mist
    bgMid = Color(0xFFB3E0C6),
    bgBottom = Color(0xFF8BC7A9),
    bgGlow = Color(0xFFFFF8D6).copy(alpha = 0.55f),
    surface = Color(0xFFE6E2D1),    // Carved warm temple stone / SNES HUD plate
    surfaceTop = Color(0xFFF7F4E6),
    surfaceAlt = Color(0xFFD6D1BC),
    surfaceLip = Color(0xFF5E6A61), // Deep weathered bronze-stone base
    surfaceHighlight = Color(0xFFFFFBEA),
    recessedFill = Color(0xFFC9D4CC),
    recessedShadow = Color(0xFF8C9E94),
    border = Color(0xFF223D36),     // Deep emerald-slate metallic bezel
    comicInk = Color(0xFF1A302B),
    textPrimary = Color(0xFF192E29),
    textSecondary = Color(0xFF47635B),
    accentSage = Color(0xFF2EB86B), // Lush 16-bit emerald
    accentSageLip = Color(0xFF176E3E),
    accentSageSoft = Color(0xFFC9F2D9),
    onAccent = Color(0xFFFFFFFF),
    accentBlue = Color(0xFFE89820), // Warm 16-bit arcade gold/amber accent!
    accentBlueSoft = Color(0xFFFAE7BD),
    accentGoldSoft = Color(0xFFFFEBAA),
    accentRose = Color(0xFFE3526E),
    accentRoseLip = Color(0xFF94243B),
    onRose = Color(0xFFFFFFFF),
    lockedCard = Color(0xFFD4D0BC),
    switchCheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedTrack = Color(0xFFA2B5AB),
    switchUncheckedBorder = Color(0xFF223D36),
    openHexTop = Color(0xFFF5F2E4),
    openHexHover = Color(0xFFFFFDEF),
    openHexPillar = Color(0xFF7B8E85),
    openHexStroke = Color(0xFF294A42),
    lockedHexFill = Color(0xFFC8D4CC),
    lockedHexStroke = Color(0xFF637D74),
    lockedHexText = Color(0xFF3E5951),
    shadowColor = Color(0xFF162E28),
    hammerHighlight = Color(0xFFFF4D68),
    dragHighlight = Color(0xFFFFD84D),
    sidebarAlpha = 0.94f,
    trayBackdropAlpha = 0.88f,
    tileRimAlpha = 0.94f,
    tileRimWidth = 2.6f,
    tileNumberScale = 0.68f
)

private val Arcade16DarkPalette = AppPalette(
    theme = GameTheme.DARK,
    visualStyle = VisualStyle.ARCADE_16BIT,
    areEffectsEnabled = true,
    isDarkSurface = true,
    isHighContrast = false,
    bgTop = Color(0xFF0F2124),      // 16-bit nocturnal jungle ruins!
    bgMid = Color(0xFF162F33),
    bgBottom = Color(0xFF0B171A),
    bgGlow = Color(0xFF2A5E59).copy(alpha = 0.42f),
    surface = Color(0xFF1D3439),    // Carved jade-obsidian metal plate
    surfaceTop = Color(0xFF2D4F57),
    surfaceAlt = Color(0xFF14262A),
    surfaceLip = Color(0xFF0A1417),
    surfaceHighlight = Color(0xFF78BDC2).copy(alpha = 0.48f),
    recessedFill = Color(0xFF122326),
    recessedShadow = Color(0xFF091314),
    border = Color(0xFF5FA3A6),     // Bright teal metallic rim
    comicInk = Color(0xFF081417),
    textPrimary = Color(0xFFEFFAF7),
    textSecondary = Color(0xFF9AC2BF),
    accentSage = Color(0xFF34DE83),
    accentSageLip = Color(0xFF178249),
    accentSageSoft = Color(0xFF184738),
    onAccent = Color(0xFF062113),
    accentBlue = Color(0xFFFFB533), // Glowing arcade gold!
    accentBlueSoft = Color(0xFF4A3A18),
    accentGoldSoft = Color(0xFF523F14),
    accentRose = Color(0xFFF25C7B),
    accentRoseLip = Color(0xFF9E2842),
    onRose = Color(0xFFFFFFFF),
    lockedCard = Color(0xFF142629),
    switchCheckedThumb = Color(0xFF062113),
    switchUncheckedThumb = Color(0xFFC4E3E0),
    switchUncheckedTrack = Color(0xFF28474C),
    switchUncheckedBorder = Color(0xFF5FA3A6),
    openHexTop = Color(0xFF254248),
    openHexHover = Color(0xFF345B63),
    openHexPillar = Color(0xFF102024),
    openHexStroke = Color(0xFF66B0B3),
    lockedHexFill = Color(0xFF15292E),
    lockedHexStroke = Color(0xFF47787A),
    lockedHexText = Color(0xFF93BDBB),
    shadowColor = Color(0xFF050D0F),
    hammerHighlight = Color(0xFFFF5270),
    dragHighlight = Color(0xFFFFD84D),
    sidebarAlpha = 0.94f,
    trayBackdropAlpha = 0.88f,
    tileRimAlpha = 0.88f,
    tileRimWidth = 2.6f,
    tileNumberScale = 0.68f
)

// =========================================================================
// 3. LOW-POLY 3D PALETTES (SUNLIT ALPINE FLOATING ISLANDS & FACETED GEOMETRY)
// =========================================================================

private val LowPolyPastelPalette = AppPalette(
    theme = GameTheme.PASTEL,
    visualStyle = VisualStyle.LOW_POLY_3D,
    areEffectsEnabled = true,
    isDarkSurface = false,
    isHighContrast = false,
    bgTop = Color(0xFFC7E6FF),      // Crisp sunlit low-poly alpine sky
    bgMid = Color(0xFFE4F4FA),
    bgBottom = Color(0xFFD5EED0),   // Soft sunlit faceted meadow
    bgGlow = Color(0xFFFFFFFF).copy(alpha = 0.72f),
    surface = Color(0xFFEDF3F8),    // Clean architectural matte ivory-slate
    surfaceTop = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFE0EAF3),
    surfaceLip = Color(0xFF94ACC2), // Crisp cool shaded facet lip
    surfaceHighlight = Color(0xFFFFFFFF),
    recessedFill = Color(0xFFDCE7F2),
    recessedShadow = Color(0xFFB3C5D8),
    border = Color(0xFF3E556B),     // Architectural slate polygon edge
    comicInk = Color(0xFF2D4154),
    textPrimary = Color(0xFF223344),
    textSecondary = Color(0xFF5A7086),
    accentSage = Color(0xFF42C47F),
    accentSageLip = Color(0xFF258753),
    accentSageSoft = Color(0xFFD2F5E1),
    onAccent = Color(0xFFFFFFFF),
    accentBlue = Color(0xFF3E9BF0),
    accentBlueSoft = Color(0xFFD4EBFF),
    accentGoldSoft = Color(0xFFFFF0B3),
    accentRose = Color(0xFFF06787),
    accentRoseLip = Color(0xFFB33B57),
    onRose = Color(0xFFFFFFFF),
    lockedCard = Color(0xFFE1EAF2),
    switchCheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedTrack = Color(0xFFBDD0E2),
    switchUncheckedBorder = Color(0xFF3E556B),
    openHexTop = Color(0xFFFAFCFF),
    openHexHover = Color(0xFFFFFFFF),
    openHexPillar = Color(0xFFB5C7D9),
    openHexStroke = Color(0xFF4F6982),
    lockedHexFill = Color(0xFFD9E4EE).copy(alpha = 0.86f),
    lockedHexStroke = Color(0xFF839AB0),
    lockedHexText = Color(0xFF52687D),
    shadowColor = Color(0xFF243B52),
    hammerHighlight = Color(0xFFFF5773),
    dragHighlight = Color(0xFFFFFFFF),
    sidebarAlpha = 0.92f,
    trayBackdropAlpha = 0.86f,
    tileRimAlpha = 0.90f,
    tileRimWidth = 2.2f,
    tileNumberScale = 0.68f
)

private val LowPolyDarkPalette = AppPalette(
    theme = GameTheme.DARK,
    visualStyle = VisualStyle.LOW_POLY_3D,
    areEffectsEnabled = true,
    isDarkSurface = true,
    isHighContrast = false,
    bgTop = Color(0xFF152038),      // Crisp twilight low-poly alpine night
    bgMid = Color(0xFF1D2D4D),
    bgBottom = Color(0xFF10192E),
    bgGlow = Color(0xFF385A8F).copy(alpha = 0.42f),
    surface = Color(0xFF213254),    // Faceted indigo-slate plate
    surfaceTop = Color(0xFF304775),
    surfaceAlt = Color(0xFF182540),
    surfaceLip = Color(0xFF0C1426),
    surfaceHighlight = Color(0xFF7CA1DE).copy(alpha = 0.45f),
    recessedFill = Color(0xFF142038),
    recessedShadow = Color(0xFF0B1221),
    border = Color(0xFF668AC2),
    comicInk = Color(0xFF0C1426),
    textPrimary = Color(0xFFF2F7FF),
    textSecondary = Color(0xFFA2B9DE),
    accentSage = Color(0xFF49E096),
    accentSageLip = Color(0xFF228C58),
    accentSageSoft = Color(0xFF1B473B),
    onAccent = Color(0xFF082115),
    accentBlue = Color(0xFF59B5FF),
    accentBlueSoft = Color(0xFF1D3B66),
    accentGoldSoft = Color(0xFF4D421E),
    accentRose = Color(0xFFF57196),
    accentRoseLip = Color(0xFFB33D60),
    onRose = Color(0xFF240812),
    lockedCard = Color(0xFF17233B),
    switchCheckedThumb = Color(0xFF082115),
    switchUncheckedThumb = Color(0xFFC9DBFA),
    switchUncheckedTrack = Color(0xFF2F436B),
    switchUncheckedBorder = Color(0xFF668AC2),
    openHexTop = Color(0xFF293D66),
    openHexHover = Color(0xFF3A548A),
    openHexPillar = Color(0xFF131E36),
    openHexStroke = Color(0xFF6E94CF),
    lockedHexFill = Color(0xFF192642).copy(alpha = 0.90f),
    lockedHexStroke = Color(0xFF4D6B9E),
    lockedHexText = Color(0xFF9CB5DE),
    shadowColor = Color(0xFF060B17),
    hammerHighlight = Color(0xFFFF6680),
    dragHighlight = Color(0xFFF0F6FF),
    sidebarAlpha = 0.92f,
    trayBackdropAlpha = 0.86f,
    tileRimAlpha = 0.84f,
    tileRimWidth = 2.2f,
    tileNumberScale = 0.68f
)

// =========================================================================
// 4. MODERN CARTOON 2D PALETTES
// =========================================================================

private val CartoonPastelPalette = AppPalette(
    theme = GameTheme.PASTEL,
    visualStyle = VisualStyle.CARTOON,
    areEffectsEnabled = true,
    isDarkSurface = false,
    isHighContrast = false,
    // Premium airy palette: cool periwinkle light, clean porcelain surfaces and saturated game accents.
    bgTop = Color(0xFF96D8FF),
    bgMid = Color(0xFFDCDFFF),
    bgBottom = Color(0xFFA3E8F3),
    bgGlow = Color(0xFFFFFFFF).copy(alpha = 0.70f),
    surface = Color(0xFFEDF2FF),
    surfaceTop = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFD8E6FC),
    surfaceLip = Color(0xFF859DD4),
    surfaceHighlight = Color(0xFFFFFFFF).copy(alpha = 0.98f),
    recessedFill = Color(0xFFCEDFF7),
    recessedShadow = Color(0xFF91ABD4),
    border = Color(0xFF425D92),
    comicInk = Color(0xFF1F3059),
    textPrimary = Color(0xFF132852),
    textSecondary = Color(0xFF41577C),
    accentSage = Color(0xFF28CF92),
    accentSageLip = Color(0xFF117F64),
    accentSageSoft = Color(0xFFD0F5E0),
    onAccent = Color(0xFF082B1B),
    accentBlue = Color(0xFF287AEC),
    accentBlueSoft = Color(0xFFD7E8FF),
    accentGoldSoft = Color(0xFFFFEFB5),
    accentRose = Color(0xFFD83468),
    accentRoseLip = Color(0xFF9A2459),
    onRose = Color(0xFFFFFFFF),
    lockedCard = Color(0xFFE3EAF5),
    switchCheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedTrack = Color(0xFFC0CEE1),
    switchUncheckedBorder = Color(0xFF425D92),
    openHexTop = Color(0xFFEFF8FF),
    openHexHover = Color(0xFFFFFFFF),
    openHexPillar = Color(0xFF94AADA),
    openHexStroke = Color(0xFF53709F),
    lockedHexFill = Color(0xFFD8E3F1).copy(alpha = 0.84f),
    lockedHexStroke = Color(0xFF8298B2),
    lockedHexText = Color(0xFF4F647E),
    shadowColor = Color(0xFF1D2967),
    hammerHighlight = Color(0xFFFF5C77),
    dragHighlight = Color(0xFFFFFFFF),
    sidebarAlpha = 0.90f,
    trayBackdropAlpha = 0.82f,
    tileRimAlpha = 0.92f,
    tileRimWidth = 2.6f,
    tileNumberScale = 0.68f
)

private val CartoonDarkPalette = AppPalette(
    theme = GameTheme.DARK,
    visualStyle = VisualStyle.CARTOON,
    areEffectsEnabled = true,
    isDarkSurface = true,
    isHighContrast = false,
    // Deeper midnight-arcade palette with readable cool text and restrained neon accents.
    bgTop = Color(0xFF10153B),
    bgMid = Color(0xFF263767),
    bgBottom = Color(0xFF100F2F),
    bgGlow = Color(0xFF545AC2).copy(alpha = 0.54f),
    surface = Color(0xFF1A234C),
    surfaceTop = Color(0xFF334A80),
    surfaceAlt = Color(0xFF141D40),
    surfaceLip = Color(0xFF090B28),
    surfaceHighlight = Color(0xFF93CEFF).copy(alpha = 0.54f),
    recessedFill = Color(0xFF101836),
    recessedShadow = Color(0xFF050A23),
    border = Color(0xFF637FB9),
    comicInk = Color(0xFF0A1031),
    textPrimary = Color(0xFFF7FBFF),
    textSecondary = Color(0xFFC0D1F0),
    accentSage = Color(0xFF4EE8B5),
    accentSageLip = Color(0xFF20865A),
    accentSageSoft = Color(0xFF183E36),
    onAccent = Color(0xFF052216),
    accentBlue = Color(0xFF63C9FF),
    accentBlueSoft = Color(0xFF1B345C),
    accentGoldSoft = Color(0xFF4C3B19),
    accentRose = Color(0xFFFF719C),
    accentRoseLip = Color(0xFFA9335F),
    onRose = Color(0xFF1F0712),
    lockedCard = Color(0xFF121E35),
    switchCheckedThumb = Color(0xFF052216),
    switchUncheckedThumb = Color(0xFFD7E4FF),
    switchUncheckedTrack = Color(0xFF304365),
    switchUncheckedBorder = Color(0xFF637FB9),
    openHexTop = Color(0xFF314979),
    openHexHover = Color(0xFF3C5786),
    openHexPillar = Color(0xFF121A42),
    openHexStroke = Color(0xFF7E9CEA),
    lockedHexFill = Color(0xFF15213A).copy(alpha = 0.92f),
    lockedHexStroke = Color(0xFF536EAA),
    lockedHexText = Color(0xFFA9BDE5),
    shadowColor = Color(0xFF03041A),
    hammerHighlight = Color(0xFFFF6B81),
    dragHighlight = Color(0xFFF0F5FF),
    sidebarAlpha = 0.90f,
    trayBackdropAlpha = 0.84f,
    tileRimAlpha = 0.78f,
    tileRimWidth = 2.6f,
    tileNumberScale = 0.68f
)

private val HighContrastAppPalette = AppPalette(
    theme = GameTheme.HIGH_CONTRAST,
    visualStyle = VisualStyle.CARTOON,
    areEffectsEnabled = true,
    isDarkSurface = true,
    isHighContrast = true,
    bgTop = Color(0xFF000000),
    bgMid = Color(0xFF000000),
    bgBottom = Color(0xFF000000),
    bgGlow = Color.Transparent,
    surface = Color(0xFF0E0E13),
    surfaceTop = Color(0xFF14141B),
    surfaceAlt = Color(0xFF1A1A22),
    surfaceLip = Color(0xFF000000),
    surfaceHighlight = Color(0xFFFFFFFF),
    recessedFill = Color(0xFF111118),
    recessedShadow = Color(0xFF000000),
    border = Color(0xFFFFFFFF),
    comicInk = Color(0xFFFFFFFF),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFFFE97D),
    accentSage = Color(0xFFFFEA00),
    accentSageLip = Color(0xFFB5A000),
    accentSageSoft = Color(0xFF332D00),
    onAccent = Color(0xFF000000),
    accentBlue = Color(0xFF00E5FF),
    accentBlueSoft = Color(0xFF00323A),
    accentGoldSoft = Color(0xFF3D3400),
    accentRose = Color(0xFFFF6685),
    accentRoseLip = Color(0xFFB32E4B),
    onRose = Color(0xFF000000),
    lockedCard = Color(0xFF121218),
    switchCheckedThumb = Color(0xFF000000),
    switchUncheckedThumb = Color(0xFFFFFFFF),
    switchUncheckedTrack = Color(0xFF24242E),
    switchUncheckedBorder = Color(0xFFFFFFFF),
    openHexTop = Color(0xFF1E1E26),
    openHexHover = Color(0xFF383848),
    openHexPillar = Color(0xFF0B0B10),
    openHexStroke = Color(0xFFFFFFFF),
    lockedHexFill = Color(0xFF101016),
    lockedHexStroke = Color(0xFFFFEA00),
    lockedHexText = Color(0xFFFFEA00),
    shadowColor = Color(0xFF000000),
    hammerHighlight = Color(0xFFFF3B5C),
    dragHighlight = Color(0xFFFFEA00),
    sidebarAlpha = 0.96f,
    trayBackdropAlpha = 0.92f,
    tileRimAlpha = 1.0f,
    tileRimWidth = 3.2f,
    tileNumberScale = 0.74f
)

fun appPaletteFor(
    theme: GameTheme,
    visualStyle: VisualStyle = VisualStyle.CARTOON,
    areEffectsEnabled: Boolean = true
): AppPalette {
    val base = when (theme) {
        GameTheme.HIGH_CONTRAST -> HighContrastAppPalette
        GameTheme.PASTEL -> when (visualStyle) {
            VisualStyle.RETRO_8BIT -> RetroPastelPalette
            VisualStyle.ARCADE_16BIT -> Arcade16PastelPalette
            VisualStyle.LOW_POLY_3D -> LowPolyPastelPalette
            VisualStyle.CARTOON -> CartoonPastelPalette
        }
        GameTheme.DARK -> when (visualStyle) {
            VisualStyle.RETRO_8BIT -> RetroDarkPalette
            VisualStyle.ARCADE_16BIT -> Arcade16DarkPalette
            VisualStyle.LOW_POLY_3D -> LowPolyDarkPalette
            VisualStyle.CARTOON -> CartoonDarkPalette
        }
    }
    return base.copy(visualStyle = visualStyle, areEffectsEnabled = areEffectsEnabled)
}

private val CartoonStudioFontFamily = FontFamily(
    Font(R.font.chill_cartoon_semibold, FontWeight.Normal),
    Font(R.font.chill_cartoon_semibold, FontWeight.Medium),
    Font(R.font.chill_cartoon_semibold, FontWeight.SemiBold),
    Font(R.font.chill_cartoon_bold, FontWeight.Bold),
    Font(R.font.chill_cartoon_heavy, FontWeight.ExtraBold),
    Font(R.font.chill_cartoon_heavy, FontWeight.Black)
)

private val RetroStudioFontFamily = FontFamily(
    Font(R.font.chill_retro_bold, FontWeight.Normal),
    Font(R.font.chill_retro_bold, FontWeight.Medium),
    Font(R.font.chill_retro_bold, FontWeight.SemiBold),
    Font(R.font.chill_retro_bold, FontWeight.Bold),
    Font(R.font.chill_retro_bold, FontWeight.ExtraBold),
    Font(R.font.chill_retro_bold, FontWeight.Black)
)

@Composable
fun rememberStudioTypeface(isRetro: Boolean): Typeface {
    val context = LocalContext.current
    return remember(isRetro, context) {
        val resId = if (isRetro) R.font.chill_retro_bold else R.font.chill_cartoon_heavy
        runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
            ?: Typeface.create(if (isRetro) Typeface.MONOSPACE else Typeface.DEFAULT, Typeface.BOLD)
    }
}

fun chillBoxTypography(visualStyle: VisualStyle): Typography {
    val family = if (visualStyle == VisualStyle.RETRO_8BIT) RetroStudioFontFamily else CartoonStudioFontFamily
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family)
    )
}

val LocalAppPalette = staticCompositionLocalOf { CartoonPastelPalette }
