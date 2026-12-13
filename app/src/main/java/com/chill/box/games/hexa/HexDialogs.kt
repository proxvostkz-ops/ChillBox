package com.chill.box.games.hexa

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.chill.box.core.ChillIconType
import com.chill.box.core.MascotDialogTitle
import com.chill.box.core.MascotPose
import com.chill.box.core.ChillVectorIcon
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.TactilePrimaryButton
import com.chill.box.core.TactileSecondaryButton
import com.chill.box.core.TileColor
import com.chill.box.core.tr

@Composable
fun HexaLogoGraphic(size: Dp, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.42f
        val cx = this.size.width / 2f
        val baseY = this.size.height * 0.65f
        val step = r * 0.34f
        val thickness = r * 0.22f

        if (!palette.isHighContrast) {
            drawPath(
                path = HexMath.buildHexPath(Offset(cx, baseY + thickness * 1.4f), r * 0.96f),
                color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.32f else 0.16f)
            )
        }

        val layers = listOf(
            TileColor.POWDER_BLUE,
            TileColor.DUSTY_ROSE,
            TileColor.SAGE
        )

        layers.forEachIndexed { idx, color ->
            val style = palette.tileStyle(color)
            val center = Offset(cx, baseY - idx * step)
            val sidePath = HexMath.buildHexPath(center + Offset(0f, thickness), r)
            drawPath(sidePath, color = style.side)

            val topPath = HexMath.buildHexPath(center, r)
            drawPath(topPath, color = style.top)
            drawPath(
                topPath,
                color = style.rim.copy(alpha = if (palette.isHighContrast) 1f else 0.75f),
                style = Stroke(width = if (palette.isHighContrast) 4f else 3f)
            )
        }
    }
}

@Composable
fun ClassicLeaderboardDialog(
    records: List<ClassicRecord>,
    highlightedRecordId: Long?,
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(28.dp),
        title = {
            MascotDialogTitle(
                pose = MascotPose.REWARD,
                title = tr("Таблица рекордов", "Leaderboard"),
                subtitle = tr("Гекса-стопки • Топ-10", "Hexa Stacks • Top 10"),
                mascotSize = 74.dp
            )
        },
        text = {
            if (records.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tr("Здесь пока ни следа.\nСыграй в «Классику» и поставь первый рекорд!", "No paw prints here yet.\nPlay Classic to set the first high score!"),
                        fontSize = 15.sp,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.42f).dp.coerceIn(130.dp, 340.dp)),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(records, key = { _, item -> item.id }) { index, record ->
                        val isNew = record.id == highlightedRecordId
                        val bg = when {
                            isNew -> palette.accentSageSoft
                            index == 0 -> palette.accentGoldSoft
                            else -> palette.surfaceAlt
                        }
                        val medalIcon = when (index) {
                            0 -> ChillIconType.MEDAL_GOLD
                            1 -> ChillIconType.MEDAL_SILVER
                            2 -> ChillIconType.MEDAL_BRONZE
                            else -> null
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(palette.shape(14.dp))
                                .background(bg)
                                .border(
                                    width = if (isNew || palette.isHighContrast) 2.dp else 1.dp,
                                    color = if (isNew) palette.accentSage else palette.border,
                                    shape = palette.shape(14.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.width(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (medalIcon != null) {
                                    ChillVectorIcon(type = medalIcon, size = 24.dp)
                                } else {
                                    Text(
                                        text = "${index + 1}.",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                                Text(
                                    text = record.playerName,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tr("Поле ${record.levelReached}", "Board ${record.levelReached}"),
                                    fontSize = 13.sp,
                                    color = palette.textSecondary
                                )
                            }
                            Text(
                                text = "${record.score}",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TactilePrimaryButton(
                text = tr("Закрыть", "Close"),
                onClick = onDismiss,
                modifier = Modifier.widthIn(min = 128.dp)
            )
        }
    )
}

@Composable
fun EnterRecordNameDialog(
    prompt: PendingRecordPrompt,
    initialName: String,
    onSave: (String) -> Unit,
    onSkip: () -> Unit
) {
    val palette = LocalAppPalette.current
    var name by remember(prompt) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(28.dp),
        title = {
            MascotDialogTitle(
                pose = MascotPose.REWARD,
                title = tr("Вот это рекорд!", "A new high score!"),
                subtitle = tr("Твоё место в таблице — ${prompt.rank}!", "You’re #${prompt.rank} on the leaderboard!"),
                mascotSize = 78.dp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(palette.shape(16.dp))
                        .background(palette.surfaceAlt)
                        .border(
                            width = if (palette.isHighContrast) 2.dp else 1.dp,
                            color = palette.border,
                            shape = palette.shape(16.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(tr("Очки", "Score"), fontSize = 13.sp, color = palette.textSecondary)
                        Text(
                            text = "${prompt.score}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.textPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(tr("Достигнуто", "Reached"), fontSize = 13.sp, color = palette.textSecondary)
                        Text(
                            text = tr("Поле ${prompt.levelReached}", "Board ${prompt.levelReached}"),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                }

                Text(
                    text = tr("Как подпишем твой рекорд?", "Whose name goes on this one?"),
                    fontSize = 15.sp,
                    color = palette.textPrimary
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 20) name = it },
                    singleLine = true,
                    placeholder = { Text(tr("Твоё имя", "Your name"), color = palette.textSecondary) },
                    shape = palette.shape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onSave(name) }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accentSage,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accentSage
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TactilePrimaryButton(
                text = tr("Сохранить", "Save"),
                onClick = { onSave(name) },
                modifier = Modifier.widthIn(min = 132.dp)
            )
        },
        dismissButton = {
            TactileSecondaryButton(
                text = tr("Пропустить", "Skip"),
                compact = true,
                onClick = onSkip
            )
        }
    )
}
