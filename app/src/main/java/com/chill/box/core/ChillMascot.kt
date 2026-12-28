package com.chill.box.core

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.chill.box.R

enum class MascotPose(
    @DrawableRes val resId: Int,
    val descRu: String,
    val descEn: String
) {
    GREETING(R.drawable.mascot_greeting, "Приветствие", "Greeting"),
    TOUR(R.drawable.mascot_tour, "Тур по проекту", "App Tour"),
    PLAY_INVITE(R.drawable.mascot_play_invite, "Давай играть", "Let's Play"),
    WELL_DONE(R.drawable.mascot_well_done, "Ты молодец", "Well Done"),
    NOTIFICATION(R.drawable.mascot_notification, "Новое сообщение", "New Message"),
    HINT(R.drawable.mascot_hint, "Подсказка", "Hint"),
    NEXT_LEVEL(R.drawable.mascot_next_level, "Следующий уровень", "Next Level"),
    TRY_AGAIN(R.drawable.mascot_try_again, "Попробуй снова", "Try Again"),
    REWARD(R.drawable.mascot_reward, "Награда", "Reward"),
    LOADING(R.drawable.mascot_loading, "Загрузка", "Loading"),
    DAILY_BONUS(R.drawable.mascot_daily_bonus, "Ежедневный бонус", "Daily Bonus"),
    PAUSE(R.drawable.mascot_pause, "Пауза", "Pause");

    val contentDescription: String get() = t(descRu, descEn)
}

@Composable
fun ChillMascotImage(
    pose: MascotPose,
    size: Dp,
    modifier: Modifier = Modifier,
    animateEntrance: Boolean = true
) {
    val palette = LocalAppPalette.current
    val scaleAnim = remember(pose, animateEntrance) { Animatable(if (animateEntrance) 0.84f else 1f) }
    LaunchedEffect(pose, animateEntrance) {
        if (animateEntrance) {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val haloColor = when {
        palette.isHighContrast -> Color(0xFFFFFFFF).copy(alpha = 0.24f)
        palette.isDarkSurface -> Color(0xFFFFE5B8).copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(haloColor, Color.Transparent),
                        center = center,
                        radius = this.size.minDimension * 0.54f
                    ),
                    radius = this.size.minDimension * 0.54f,
                    center = center
                )
            }
            .graphicsLayer {
                val s = scaleAnim.value
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center
    ) {
        FoxPortrait(pose, Modifier.size(size))
    }
}

@Composable
fun MascotDialogTitle(
    pose: MascotPose,
    title: String,
    subtitle: String? = null,
    mascotSize: Dp = 74.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ChillMascotImage(pose = pose, size = mascotSize)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 24.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = palette.accentSage,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val MASCOT_CHEER_QUOTES_RU = listOf(
    "Выбирай игру. Я уже проверил все восемь — рекламы ни в одной. Даже под плитками!",
    "Какие фишки тебе больше нравятся — пиксельные или объёмные? В ⚙️ можно примерить все четыре стиля!",
    "На двоих у нас восемь игр и один болельщик. Это я! Дуэли есть в Premium.",
    "Лапа соскользнула? Глянь на бустеры. Иногда одного хватает, чтобы спасти партию.",
    "Интернет ушёл гулять? Пусть гуляет! Игры и твой прогресс здесь, на устройстве."
)

private val MASCOT_CHEER_QUOTES_EN = listOf(
    "Pick any game. I checked all eight for ads. Couldn’t find a single one, even under the tiles!",
    "Chunky pixels or a little 3D? Try all four styles in Settings ⚙️ and see which one feels right.",
    "Eight games, two players, one very loud fan. That’s me! Duels are in Premium.",
    "Paw slipped? Take a look at your boosters. One might save the round.",
    "Internet gone for a walk? Let it roam! Your games and progress are right here on your device."
)

@Composable
fun DailyBonusDialog(
    streakDay: Int,
    rewardStars: Int,
    bonusAvailable: Boolean,
    onClaim: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    val lang = LocalAppLanguage.current
    val pillShape = palette.shape(16.dp)
    val quote = remember(streakDay, bonusAvailable, lang) {
        val list = if (lang == AppLanguage.EN) MASCOT_CHEER_QUOTES_EN else MASCOT_CHEER_QUOTES_RU
        list[(streakDay.coerceAtLeast(0)) % list.size]
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(28.dp),
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ChillMascotImage(
                    pose = if (bonusAvailable) MascotPose.DAILY_BONUS else MascotPose.GREETING,
                    size = 108.dp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (bonusAvailable) tr("Я кое-что принёс!", "I brought you something!") else tr("Снова привет!", "Hey, you’re back!"),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (bonusAvailable) {
                    Text(
                        text = tr(
                            "День №$streakDay! Я нёс тебе звёзды и всю дорогу звенел. Держи!",
                            "Day $streakDay! I carried these stars all the way here. You should’ve heard me jingle!"
                        ),
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(palette.accentSageSoft)
                            .border(1.8.dp, palette.accentSage, pillShape)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        ChillVectorIcon(type = ChillIconType.STAR, size = 22.dp, tint = palette.textPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tr("+$rewardStars в копилку", "+$rewardStars for your star bank"),
                            color = palette.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeDot = ((streakDay - 1) % 7) + 1
                        for (d in 1..7) {
                            val reached = d <= activeDot
                            val dotShape = if (palette.isRetro) palette.shape(2.dp) else CircleShape
                            Box(
                                modifier = Modifier
                                    .weight(1f).height(26.dp)
                                    .clip(dotShape)
                                    .background(if (reached) palette.accentSage else palette.surfaceAlt)
                                    .border(1.4.dp, if (reached) palette.comicInk else palette.border, dotShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$d",
                                    color = if (reached) palette.onAccent else palette.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(pillShape)
                            .background(palette.surfaceAlt)
                            .border(palette.frameBorderDp(1.4.dp), palette.border, pillShape)
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = quote,
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )
                    }
                    Text(
                        text = tr(
                            "Сегодняшние звёзды уже в копилке. Подарков собрано — $streakDay. Завтра принесу ещё!",
                            "Today’s stars are in the bank. You’ve collected $streakDay gifts. I’ll bring more tomorrow."
                        ),
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                }
            }
        },
        confirmButton = {
            if (bonusAvailable) {
                TactilePrimaryButton(
                    text = tr("🎁 Забрать +$rewardStars ⭐", "🎁 Claim +$rewardStars ⭐"),
                    onClick = onClaim,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                TactilePrimaryButton(
                    text = tr("Спасибо! Играем!", "Thanks! Let’s play!"),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}


private data class ClippyTip(
    val pose: MascotPose,
    val textRu: String,
    val textEn: String,
    val actionLabelRu: String? = null,
    val actionLabelEn: String? = null,
    val actionKind: String? = null
)

/**
 * Floating, draggable "Office Clippy"-style Fox assistant widget for the Main Hub ONLY.
 * - Can be dragged anywhere on the Home screen (position saved automatically).
 * - Tap opens a smart speech bubble styled for all 4 graphic themes (helpful tips, daily gift, quick actions).
 * - Can be closed completely via the '×' corner button or inside the bubble (restorable anytime in Settings).
 * - Zero infinite animations -> 0 idle battery impact on LTPO displays.
 */
@Composable
fun FloatingMascotAssistant(
    xFrac: Float,
    yFrac: Float,
    bonusAvailable: Boolean,
    rewardStars: Int,
    summary: HubProgressSummary,
    onPositionCommitted: (Float, Float) -> Unit,
    onHideWidget: () -> Unit,
    onOpenDailyBonus: () -> Unit,
    onOpenDuelLobby: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAppTour: () -> Unit,
    onLaunchGame: (HubGame) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val uiClickSound = LocalUiClickSound.current

    var bubbleOpen by rememberSaveable { mutableStateOf(false) }
    var tipIndex by rememberSaveable { mutableIntStateOf(0) }

    val premium = LocalPremium.current
    val rank = LocalFoxHub.current?.friendRank?.collectAsState()?.value ?: FoxRank.NEW
    val tips = remember(bonusAvailable, rewardStars, summary, premium, rank) {
        buildList {
            if (bonusAvailable) {
                add(
                    ClippyTip(
                        pose = MascotPose.DAILY_BONUS,
                        textRu = "У меня в лапах +$rewardStars ⭐. Заберёшь, пока я не рассыпал?",
                        textEn = "$rewardStars ⭐ in my paws! Grab them before I drop one!",
                        actionLabelRu = "🎁 Забрать",
                        actionLabelEn = "🎁 Claim",
                        actionKind = "BONUS"
                    )
                )
            }
            val greeting = rank.greeting()
            add(ClippyTip(MascotPose.GREETING, greeting.first, greeting.second))
            add(
                ClippyTip(
                    pose = MascotPose.PLAY_INVITE,
                    textRu = if (premium) "Зови друга в сетевую игру — по Wi-Fi, Bluetooth или Онлайн!" else "Есть с кем сыграть рядом? Заходи в сетевую игру по Wi-Fi или Bluetooth!",
                    textEn = if (premium) "Challenge a friend over Wi-Fi, Bluetooth, or Online!" else "Got a friend nearby? Play head-to-head over Wi-Fi or Bluetooth!",
                    actionLabelRu = "⚔️ В лобби",
                    actionLabelEn = "⚔️ 2P Lobby",
                    actionKind = "DUEL"
                )
            )
            add(
                ClippyTip(
                    pose = MascotPose.HINT,
                    textRu = "Примерим «16-Бит»? В настройках ⚙️ есть ещё три стиля, три темы и музыка!",
                    textEn = "Fancy a 16-Bit look? Settings ⚙️ has three more styles, three themes and music, too!",
                    actionLabelRu = "⚙️ Настройки",
                    actionLabelEn = "⚙️ Settings",
                    actionKind = "SETTINGS"
                )
            )
            if (summary.blockBlastBest == 0) {
                add(
                    ClippyTip(
                        pose = MascotPose.TOUR,
                        textRu = "Давай в «Блоки 8×8»? Люблю, когда одна фигурка убирает сразу две линии!",
                        textEn = "How about Blocks 8×8? I love it when one little piece clears two whole lines.",
                        actionLabelRu = "▶ Сыграть",
                        actionLabelEn = "▶ Play",
                        actionKind = "GAME_BB"
                    )
                )
            } else if (summary.match3Best == 0) {
                add(
                    ClippyTip(
                        pose = MascotPose.TOUR,
                        textRu = "В «Три в ряд» можно колоть лёд самоцветами. Слышишь хруст?",
                        textEn = "You can crack the ice with gems in Match 3. Hear that crunch?",
                        actionLabelRu = "▶ Сыграть",
                        actionLabelEn = "▶ Play",
                        actionKind = "GAME_M3"
                    )
                )
            }
            add(
                ClippyTip(
                    pose = MascotPose.GREETING,
                    textRu = "Заслоняю игру? Перетащи меня в уголок. Спрячешь крестиком — вернёшь через ⚙️.",
                    textEn = "In the way? Drag me to a corner. If you tap × to hide me, bring me back in Settings ⚙️.",
                    actionLabelRu = "✨ Тур",
                    actionLabelEn = "✨ Tour",
                    actionKind = "TOUR"
                )
            )
        }
    }

    val activeTip = tips[tipIndex % tips.size]
    val badgeSide = foxWidgetSide(62f)
    val avatarSizeDp = badgeSide + 8.dp

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val avatarPx = with(density) { avatarSizeDp.toPx() }
        val marginPx = with(density) { 10.dp.toPx() }
        val topSafePx = with(density) { 64.dp.toPx() }
        val maxX = (constraints.maxWidth.toFloat() - avatarPx - marginPx).coerceAtLeast(marginPx)
        val maxY = (constraints.maxHeight.toFloat() - avatarPx - marginPx).coerceAtLeast(topSafePx)
        val spanX = (maxX - marginPx).coerceAtLeast(1f)
        val spanY = (maxY - topSafePx).coerceAtLeast(1f)

        var posX by remember(maxX) { mutableFloatStateOf((marginPx + xFrac.coerceIn(0f, 1f) * spanX).coerceIn(marginPx, maxX)) }
        var posY by remember(maxY) { mutableFloatStateOf((topSafePx + yFrac.coerceIn(0f, 1f) * spanY).coerceIn(topSafePx, maxY)) }

        // Keep bubble nicely positioned above or below the fox without ever leaving the viewport
        val bubbleWidthDp = minOf(if (density.fontScale > 1.1f) 340.dp else 264.dp, (maxWidth - 20.dp).coerceAtLeast(1.dp))
        val bubbleWpx = with(density) { bubbleWidthDp.toPx() }
        val gap = with(density) { 8.dp.toPx() }
        val above = posY - gap - marginPx
        val below = constraints.maxHeight - posY - avatarPx - gap - marginPx
        val showBubbleAbove = above >= below
        val room = maxOf(above, below, 1f)
        val bubbleX = (posX + avatarPx / 2f - bubbleWpx * .72f).coerceIn(marginPx, (constraints.maxWidth - bubbleWpx - marginPx).coerceAtLeast(marginPx))
        val bubbleY = if (showBubbleAbove) marginPx else posY + avatarPx + gap

        // Dismiss bubble on outside tap when open
        if (bubbleOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { bubbleOpen = false }
                    )
            )
        }

        // Clippy-style Speech Bubble (styled across all 4 graphic themes!)
        AnimatedVisibility(
            visible = bubbleOpen,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut() + scaleOut(targetScale = 0.90f),
            modifier = Modifier.offset { IntOffset(bubbleX.roundToInt(), bubbleY.roundToInt()) }
        ) {
            Box(Modifier.height(with(density) { room.toDp() }), contentAlignment = if (showBubbleAbove) Alignment.BottomStart else Alignment.TopStart) {
            Volumetric3DSurface(
                modifier = Modifier.width(bubbleWidthDp).heightIn(max = with(density) { room.toDp() }),
                faceTop = palette.surfaceTop,
                faceBottom = palette.surface,
                lipColor = palette.surfaceLip,
                borderColor = palette.accentSage,
                cornerDp = 18.dp,
                depthDp = 5.dp,
                showSpecular = false,
                contentPadding = PaddingValues(11.dp)
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Лисёнок-помощник", "Foxy Assistant"), modifier = Modifier.weight(1f),
                            color = palette.accentSage,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "✕",
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clickable {
                                    uiClickSound()
                                    bubbleOpen = false
                                }
                                .padding(horizontal = 4.dp)
                        )
                    }

                    Text(
                        text = tr(activeTip.textRu, activeTip.textEn),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val actRu = activeTip.actionLabelRu
                        val actEn = activeTip.actionLabelEn
                        if (actRu != null && actEn != null) {
                            Volumetric3DSurface(
                                modifier = Modifier.weight(1.15f),
                                faceTop = brightenForCap(palette.accentSage, 0.14f),
                                faceBottom = darkenForLip(palette.accentSage, 0.08f),
                                lipColor = palette.accentSageLip,
                                borderColor = if (palette.isHighContrast || palette.isRetro) palette.border else palette.comicInk,
                                cornerDp = 12.dp,
                                depthDp = 3.5.dp,
                                isAccentFace = true,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                onClick = {
                                    bubbleOpen = false
                                    when (activeTip.actionKind) {
                                        "BONUS" -> onOpenDailyBonus()
                                        "DUEL" -> onOpenDuelLobby()
                                        "SETTINGS" -> onOpenSettings()
                                        "TOUR" -> onOpenAppTour()
                                        "GAME_BB" -> onLaunchGame(HubGame.BLOCK_BLAST)
                                        "GAME_M3" -> onLaunchGame(HubGame.MATCH_THREE)
                                    }
                                }
                            ) {
                                Text(
                                    text = tr(actRu, actEn),
                                    color = palette.onAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        TactileSecondaryButton(
                            modifier = Modifier.weight(1f),
                            text = tr("Ещё", "Next"),
                            compact = true,
                            onClick = { tipIndex = (tipIndex + 1) % tips.size }
                        )

                        TactileSecondaryButton(
                            modifier = Modifier.weight(1f),
                            text = tr("Скрыть", "Hide"),
                            compact = true,
                            onClick = {
                                bubbleOpen = false
                                onHideWidget()
                            }
                        )
                    }
                }
            }
            }
        }

        // Draggable Floating Fox Avatar + Tiny Close '×' Button
        Box(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .size(avatarSizeDp)
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragStart = { bubbleOpen = false },
                        onDragEnd = {
                            val nx = ((posX - marginPx) / spanX).coerceIn(0f, 1f)
                            val ny = ((posY - topSafePx) / spanY).coerceIn(0f, 1f)
                            onPositionCommitted(nx, ny)
                        },
                        onDragCancel = {
                            val nx = ((posX - marginPx) / spanX).coerceIn(0f, 1f)
                            val ny = ((posY - topSafePx) / spanY).coerceIn(0f, 1f)
                            onPositionCommitted(nx, ny)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            posX = (posX + dragAmount.x).coerceIn(marginPx, maxX)
                            posY = (posY + dragAmount.y).coerceIn(topSafePx, maxY)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // Fox Avatar Circle/CutCorner Badge (tappable to toggle Clippy bubble)
            val badgeShape = palette.shape(24.dp)
            Box(
                modifier = Modifier
                    .size(badgeSide)
                    .clip(badgeShape)
                    .background(palette.surfaceTop.copy(alpha = 0.92f))
                    .border(
                        width = palette.frameBorderDp(2.dp),
                        color = if (bonusAvailable || bubbleOpen) palette.accentSage else palette.border,
                        shape = badgeShape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            uiClickSound()
                            if (bonusAvailable && !bubbleOpen) {
                                tipIndex = 0
                            }
                            bubbleOpen = !bubbleOpen
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                ChillMascotImage(
                    pose = when {
                        bubbleOpen -> activeTip.pose
                        bonusAvailable -> MascotPose.DAILY_BONUS
                        else -> MascotPose.GREETING
                    },
                    size = badgeSide,
                    animateEntrance = false
                )
            }

            // Tiny '×' close badge on top-right corner so user can dismiss the widget in 1 tap
            val closeShape = if (palette.isRetro) palette.shape(3.dp) else CircleShape
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(closeShape)
                    .background(palette.surfaceAlt)
                    .border(1.3.dp, palette.border, closeShape)
                    .clickable {
                        uiClickSound()
                        bubbleOpen = false
                        onHideWidget()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "×",
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Red notification dot on top-left when Daily Gift is waiting
            if (bonusAvailable) {
                val dotShape = if (palette.isRetro) palette.shape(2.dp) else CircleShape
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(13.dp)
                        .clip(dotShape)
                        .background(palette.accentRose)
                        .border(1.5.dp, Color.White, dotShape)
                )
            }
        }
    }
}
