package com.chill.box.core

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

internal val LocalFoxHub = staticCompositionLocalOf<HubSettingsViewModel?> { null }
internal val LocalOutfit = compositionLocalOf { FoxOutfit.CLASSIC }

@Composable
internal fun FoxPortrait(pose: MascotPose, modifier: Modifier, outfit: FoxOutfit = LocalOutfit.current) {
    val label = if (outfit == FoxOutfit.CLASSIC) pose.contentDescription
        else pose.contentDescription + " · " + tr(outfit.ru, outfit.en)
    Image(painterResource(outfit.portrait(pose)), label, modifier)
}
