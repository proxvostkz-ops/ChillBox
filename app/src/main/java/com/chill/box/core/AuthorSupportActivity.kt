package com.chill.box.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PersistableBundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val CARD = "4002890056685054"

@Composable
internal fun AuthorSupportButton(onClick: () -> Unit) {
    val palette = LocalAppPalette.current
    val gold = when {
        palette.isHighContrast -> Color(0xFFFFDA55)
        palette.isDarkSurface -> Color(0xFFF2BB50)
        else -> Color(0xFFFFD16C)
    }
    val edge = when {
        palette.isHighContrast -> Color.Black
        palette.isDarkSurface -> Color(0xFFFFE1A0)
        else -> Color(0xFF8A580D)
    }
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(settingsButtonHeight),
        shape = palette.shape(14.dp),
        border = BorderStroke(palette.frameBorderDp(1.8.dp), edge),
        colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color.Black),
        contentPadding = PaddingValues(horizontal = 6.dp)
    ) {
        Text(tr("Угостить автора кофе", "Buy the author a coffee"),
            fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SupportActionButton(
    label: String, palette: AppPalette, top: Color, bottom: Color, ink: Color, border: Color,
    onClick: () -> Unit
) {
    val corner = 18.dp
    val shape = palette.shape(corner)
    val background = remember(palette.visualStyle, top, bottom) {
        when (palette.visualStyle) {
            VisualStyle.RETRO_8BIT -> Brush.verticalGradient(0f to top, .73f to top, .73f to bottom, 1f to bottom)
            VisualStyle.ARCADE_16BIT -> Brush.verticalGradient(0f to top, .40f to top, .40f to bottom, 1f to bottom)
            else -> Brush.verticalGradient(listOf(top, bottom))
        }
    }
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(shape)
            .background(background)
            .studioSurfaceFinish(palette, corner, accent = true),
        shape = shape,
        border = BorderStroke(palette.frameBorderDp(1.8.dp), border),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = ink)
    ) {
        Text(label, fontWeight = FontWeight.ExtraBold)
    }
}

class AuthorSupportActivity : ComponentActivity() {
    companion object {
        internal fun intent(context: Context, settings: HubSettingsState) =
            Intent(context, AuthorSupportActivity::class.java)
                .putExtra("support_language", settings.language.name)
                .putExtra("support_theme", settings.theme.name)
                .putExtra("support_style", settings.visualStyle.name)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val language = AppLanguage.entries.firstOrNull { it.name == intent.getStringExtra("support_language") }
            ?: AppLanguage.RU
        val theme = GameTheme.entries.firstOrNull { it.name == intent.getStringExtra("support_theme") }
            ?: GameTheme.PASTEL
        val style = VisualStyle.entries.firstOrNull { it.name == intent.getStringExtra("support_style") }
            ?: VisualStyle.CARTOON
        val palette = appPaletteFor(theme, style, false)
        setContent {
            CompositionLocalProvider(LocalAppLanguage provides language, LocalAppPalette provides palette) {
                MaterialTheme(typography = chillBoxTypography(style)) {
                    AuthorSupportScreen(palette, ::copyCard, ::finish)
                }
            }
        }
    }

    private fun copyCard(): Boolean = runCatching {
        val clipboard = requireNotNull(getSystemService(ClipboardManager::class.java))
        val clip = ClipData.newPlainText("Freedom Bank", CARD)
        clip.description.extras = PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
        clipboard.setPrimaryClip(clip)
    }.isSuccess
}

@Composable
private fun AuthorSupportScreen(palette: AppPalette, copy: () -> Boolean, close: () -> Unit) {
    var copyResult by remember { mutableStateOf<Boolean?>(null) }
    TactileBackground {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 460.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    tr("Угостить автора кофе", "Buy the author a coffee"),
                    color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, textAlign = TextAlign.Center
                )
                FreedomCard(palette)
                Text(
                    tr("Спасибо за поддержку ChillBox! Чаевые добровольны.", "Thanks for supporting ChillBox! Tips are optional."),
                    color = palette.textPrimary
                )
                SupportActionButton(
                    tr("Скопировать номер", "Copy card number"), palette,
                    palette.accentSage, palette.accentSage, palette.onAccent, palette.border
                ) { copyResult = copy() }
                val copied = copyResult
                if (copied != null) {
                    Text(
                        if (copied) tr("Номер скопирован", "Card number copied")
                        else tr("Не удалось скопировать номер. Попробуй ещё раз.", "Could not copy the number. Try again."),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = palette.textPrimary
                    )
                }
                OutlinedButton(
                    onClick = close,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = palette.shape(18.dp),
                    border = BorderStroke(palette.frameBorderDp(1.8.dp), palette.border),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = palette.surfaceTop, contentColor = palette.textPrimary)
                ) {
                    Text(tr("Вернуться в настройки", "Back to Settings"))
                }
            }
        }
    }
}

@Composable
private fun FreedomCard(palette: AppPalette) {
    Volumetric3DSurface(
        modifier = Modifier.fillMaxWidth(),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = 20.dp,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val badgeCorner = 8.dp
                val badgeShape = palette.shape(badgeCorner)
                Box(
                    Modifier.size(34.dp).clip(badgeShape)
                        .background(palette.accentSage)
                        .studioSurfaceFinish(palette, badgeCorner, accent = true),
                    contentAlignment = Alignment.Center
                ) {
                    Text("F", color = palette.onAccent, fontWeight = FontWeight.Black, fontSize = 18.sp)
                }
                Text("Freedom Bank", color = palette.textPrimary, fontWeight = FontWeight.Bold)
            }
            Text("•••• " + CARD.takeLast(4), color = palette.textPrimary,
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
