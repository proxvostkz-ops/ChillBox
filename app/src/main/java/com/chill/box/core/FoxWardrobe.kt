package com.chill.box.core

import com.chill.box.core.hostSafePadding
import kotlinx.coroutines.launch
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun FoxSettingsChip(visible: Boolean, modifier: Modifier, toggle: () -> Unit, open: () -> Unit) {
    val p = LocalAppPalette.current
    val sound = LocalUiClickSound.current
    val label = tr("Образы Лисёнка", "Foxy outfits")
    val switchLabel = tr("Показывать Лисёнка", "Show Foxy")
    Volumetric3DSurface(modifier = modifier, faceTop = if (visible) p.accentSageSoft else p.surfaceTop,
        faceBottom = if (visible) p.accentSageSoft else p.surfaceAlt,
        lipColor = if (visible) p.accentSageLip else p.surfaceLip, borderColor = if (visible) p.accentSage else p.border,
        cornerDp = 14.dp, depthDp = 4.5.dp, isAccentFace = visible) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = label) { sound(); open() }
                .padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                FoxPortrait(MascotPose.GREETING, Modifier.size(28.dp))
                Text(tr("Лисёнок", "Foxy"), Modifier.weight(1f, fill = false), color = p.textPrimary,
                    fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(" ›", color = p.textPrimary, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.width(1.dp).height(20.dp).background(p.border))
            Box(Modifier.widthIn(min = 44.dp).heightIn(min = 34.dp)
                .clickable(role = Role.Switch) { sound(); toggle() }
                .semantics { contentDescription = switchLabel
                    toggleableState = if (visible) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off },
                contentAlignment = Alignment.Center) {
                Text(if (visible) tr("ВКЛ", "ON") else tr("ВЫКЛ", "OFF"), color = p.textPrimary,
                    fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
internal fun FoxWardrobe(hub: HubSettingsViewModel, dismiss: () -> Unit) {
    val p = LocalAppPalette.current
    val active = LocalOutfit.current
    val progress = remember(hub) { hub.foxProgress() }
    var preview by rememberSaveable { mutableStateOf(active) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val unlocked = progress.owns(preview)
    val total = FoxOutfit.entries.count { progress.owns(it) }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().hostSafePadding().padding(10.dp), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 510.dp).fillMaxWidth().clip(p.shape(22.dp))
                .background(p.surface).border(2.dp, p.border, p.shape(22.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Образы Лисёнка", "Foxy outfits"), Modifier.weight(1f),
                        color = p.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                    Text("$total / ${FoxOutfit.entries.size}", color = p.textPrimary, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().background(p.surfaceAlt, p.shape(16.dp)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        FoxPortrait(MascotPose.GREETING, Modifier.fillMaxWidth(.4f).aspectRatio(1f), preview)
                        Column(Modifier.weight(1f).padding(start = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tr(preview.ru, preview.en), color = p.textPrimary,
                                fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            Text(when {
                                active == preview -> tr("Сейчас на Лисёнке", "Currently wearing")
                                unlocked -> tr("Можно надеть", "Ready to wear")
                                else -> tr(preview.goal.ru, preview.goal.en) + " · " +
                                    "${progress.value(preview.goal)}/${preview.target}"
                            }, color = p.textSecondary, fontSize = 13.sp)
                        }
                    }
                    FriendshipCard(progress)
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val columns = if (maxWidth < 310.dp || LocalDensity.current.fontScale > 1.15f) 2 else 3
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (line in FoxOutfit.entries.chunked(columns)) {
                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (item in line) {
                                        val owned = progress.owns(item)
                                        val chosen = preview == item
                                        val status = when {
                                            active == item -> tr("Выбран", "Equipped")
                                            owned -> tr("Открыт", "Unlocked")
                                            else -> "${progress.value(item.goal)}/${item.target}"
                                        }
                                        Column(Modifier.weight(1f).fillMaxHeight().clip(p.shape(12.dp))
                                            .background(if (chosen) p.accentSageSoft else p.surfaceTop)
                                            .border(if (chosen) 2.dp else 1.dp, if (chosen) p.accentSage else p.border, p.shape(12.dp))
                                            .clickable { preview = item; scope.launch { scroll.animateScrollTo(0) } }
                                            .semantics { selected = chosen }.padding(5.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally) {
                                            FoxPortrait(MascotPose.GREETING, Modifier.size(64.dp), item)
                                            Text(tr(item.ru, item.en), fontWeight = FontWeight.Bold,
                                                color = p.textPrimary, fontSize = 12.sp, textAlign = TextAlign.Center)
                                            Text(status, fontSize = 11.sp, color = p.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TactileSecondaryButton(text = tr("Закрыть", "Close"), onClick = dismiss,
                        modifier = Modifier.weight(1f), compact = true)
                    TactileSecondaryButton(compact = true, text = if (preview == active) tr("Выбран", "Equipped")
                        else if (unlocked) tr("Надеть", "Wear") else tr("Закрыт", "Locked"),
                        enabled = unlocked && preview != active, modifier = Modifier.weight(1f),
                        onClick = { hub.wear(preview) })
                }
            }
        }
    }
}

@Composable
private fun FriendshipCard(progress: FoxProgress) {
    val p = LocalAppPalette.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rank = progress.rank
    val days = progress.friendship.days
    val next = FoxRank.entries.getOrNull(rank.ordinal + 1)
    val greeting = rank.greeting()
    val today = if (progress.friendship.last == java.time.LocalDate.now().toEpochDay())
        progress.friendship.moves else 0
    val shape = p.shape(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(p.surfaceTop)
        .border(p.frameBorderDp(1.dp), p.border, shape)
        .clickable { expanded = !expanded }.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Дружба", "Friendship") + " · ${rank.ordinal + 1}/9",
                    color = p.textSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(tr(rank.ru, rank.en), color = p.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
            FoxPortrait(MascotPose.WELL_DONE, Modifier.size(54.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (step in FoxRank.entries) {
                val filled = step.days <= days
                Box(Modifier.weight(1f).height(7.dp).clip(p.shape(3.dp))
                    .background(if (filled) p.accentSage else p.surfaceLip)
                    .border(1.dp, if (filled) p.textPrimary else p.border, p.shape(3.dp)))
            }
        }
        Text(tr(greeting.first, greeting.second), color = p.textPrimary, fontSize = 14.sp)
        Text(tr("Дней вместе", "Days together") + " · $days" +
            (next?.let { " / ${it.days}  ·  " + tr(it.ru, it.en) } ?: ""),
            color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(if (today >= 3) tr("Сегодняшний день засчитан ✓", "Today counts ✓")
            else tr("Одиночные ходы сегодня · $today/3", "Solo moves today · $today/3"),
            color = p.textSecondary, fontSize = 12.sp)
        Text(if (expanded) tr("Свернуть  ▴", "Show less  ▴") else tr("Все уровни дружбы  ▾", "All friendship ranks  ▾"),
            color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (expanded) {
            Text(tr("Три хода в любых одиночных играх за день. Пропуски не сбрасывают дружбу. Дни считаются и со скрытым Лисёнком.",
                "Make three solo moves across any games in a day. Skips never reset friendship. Days count even when Foxy is hidden."),
                color = p.textSecondary, fontSize = 12.sp)
            for (step in FoxRank.entries) {
                Row(Modifier.fillMaxWidth().background(if (rank == step) p.accentSageSoft else p.surface,
                    p.shape(9.dp)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (step.days <= days) "✓ " else "${step.ordinal+1}  ", color = p.textPrimary)
                    Text(tr(step.ru, step.en), Modifier.weight(1f), color = p.textPrimary, fontSize = 13.sp,
                        fontWeight = if (rank == step) FontWeight.ExtraBold else FontWeight.Medium)
                    Text(if (step.days == 0) tr("Старт", "Start") else tr("${step.days} дн.", "${step.days} d"),
                        color = p.textSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}
