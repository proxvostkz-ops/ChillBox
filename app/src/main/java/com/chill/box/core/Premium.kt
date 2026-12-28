package com.chill.box.core

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chill.box.city.Action
import com.chill.box.city.Label
import com.chill.box.city.PremiumCheckout

internal val LocalPremium = compositionLocalOf { false }
internal val LocalCloud = staticCompositionLocalOf<() -> Unit> { {} }
internal val LocalOpenPremium = staticCompositionLocalOf<() -> Unit> { {} }

@Composable internal fun Crown() {
    val desc = tr("Премиум", "Premium")
    Canvas(Modifier.size(30.dp, 24.dp).semantics { contentDescription = desc }) {
        val x = size.width / 32f
        val gold = Brush.verticalGradient(listOf(Color(0xffffef96), Color(0xffffbd35), Color(0xffdb7409)))
        val shape = Path().apply {
            moveTo(x, 5 * x); lineTo(9 * x, 11 * x); lineTo(16 * x, 2 * x); lineTo(23 * x, 11 * x)
            lineTo(31 * x, 5 * x); lineTo(27 * x, 22 * x); lineTo(5 * x, 22 * x); close()
        }
        drawPath(shape, gold)
        drawPath(shape, Color(0xff9d5414), style = androidx.compose.ui.graphics.drawscope.Stroke(1.4f * x))
        drawLine(Color(0xffffed8b), Offset(5 * x, 19 * x), Offset(27 * x, 19 * x), 2 * x)
        drawCircle(Color(0xffb82854), 2.5f * x, Offset(16 * x, 13 * x))
    }
}

@Composable internal fun Sheet(close: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    val safePad = rememberSafeDialogPadding()
    val maxW = rememberDialogMaxWidth()
    val openedAtMs = remember { android.os.SystemClock.uptimeMillis() }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val p = LocalAppPalette.current
        val backdropInteraction = remember { MutableInteractionSource() }
        val cardInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = {
                        if (android.os.SystemClock.uptimeMillis() - openedAtMs > 420L) {
                            close()
                        }
                    }
                )
                .padding(safePad),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxW)
                    .fillMaxWidth()
                    .clip(p.shape(24.dp))
                    .background(p.surface)
                    .border(2.dp, p.border, p.shape(24.dp))
                    .clickable(interactionSource = cardInteraction, indication = null, onClick = {})
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = body
            )
        }
    }
}

@Composable internal fun PremiumDialogs(
    hub: HubSettingsViewModel,
    open: Boolean,
    startOnCheckout: Boolean = false,
    cloud: Boolean,
    ready: Boolean,
    close: () -> Unit,
    showCloud: (Boolean) -> Unit,
    canRestoreCloud: Boolean = true,
    onOpenTownDemo: () -> Unit = {},
    onPremiumJustUnlocked: () -> Unit = {}
) {
    val prefs = LocalContext.current.getSharedPreferences("premium_ui", Context.MODE_PRIVATE)
    val active = LocalPremium.current
    var showWelcome by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(active) {
        if (active) {
            hub.claimPremiumWelcomeStars()
            close()
        }
    }

    LaunchedEffect(active, ready) {
        if (active && ready && !prefs.getBoolean("welcome_shown", false)) {
            prefs.edit().putBoolean("welcome_shown", true).apply()
            hub.claimPremiumWelcomeStars()
            onPremiumJustUnlocked()
            showWelcome = true
        }
    }

    if (active && showWelcome && ready) {
        Sheet(close = { showWelcome = false }) {
            ChillMascotImage(MascotPose.WELL_DONE, 96.dp)
            Label(tr("Добро пожаловать в Premium!", "Welcome to Premium!"), true)
            Label(tr("В подарок начислено +${StarEconomy.PREMIUM_GIFT} ⭐!", "+${StarEconomy.PREMIUM_GIFT} ⭐ welcome gift added!"), true)
            Label(
                tr(
                    "Спасибо за поддержку проекта! В копилку уже добавлено ${StarEconomy.PREMIUM_GIFT} звёзд. Теперь ты можешь строить свой город — нажми на подсвеченную кнопку «ChillTown» в верхнем левом углу.\n\nА кнопка сетевой игры в шапке ведёт в лобби, где можно играть по Wi-Fi и Bluetooth. Онлайн-дуэли через интернет появятся после запуска сервера.",
                    "Thanks for supporting ChillBox! ${StarEconomy.PREMIUM_GIFT} stars have been added to your bank. Tap the highlighted ChillTown button in the top-left corner to build your city.\n\nAnd the multiplayer button in the top bar opens the lobby for Wi-Fi and Bluetooth duels. Internet duels will arrive when the server launches."
                )
            )
            Action(tr("Отлично, поехали!", "Awesome, let’s go!"), true) {
                showWelcome = false
            }
        }
    }

    if (active && cloud && !showWelcome) {
        CloudDialog(hub = hub, canRestore = canRestoreCloud) {
            prefs.edit().putBoolean("offered", true).apply()
            showCloud(false)
        }
    }

    if (open && !active) {
        var page by rememberSaveable(startOnCheckout) {
            mutableIntStateOf(if (startOnCheckout || prefs.getBoolean("tour", false)) 2 else 0)
        }
        Sheet(close) {
            Crown()
            Label("ChillBox Premium", true)
            Action(tr("Попробовать квартал", "Try a city block"), click = onOpenTownDemo)
            AnimatedContent(
                targetState = page,
                transitionSpec = { (fadeIn() + slideInHorizontally { it / 3 }) togetherWith fadeOut() },
                label = "Premium"
            ) { step ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChillMascotImage(listOf(MascotPose.GREETING, MascotPose.PLAY_INVITE, MascotPose.REWARD)[step], 92.dp)
                    when (step) {
                        0 -> {
                            Label(tr("Немного о проекте", "A note from the author"), true)
                            Label(
                                tr(
                                    "Все восемь головоломок ChillBox навсегда останутся бесплатными и без рекламы. Потраченное на их создание время уже не вернуть, но его можно частично компенсировать.\n\nНебольшой ежемесячный донат поможет проекту развиваться — средства пойдут на содержание игрового сервера и кофе для автора.",
                                    "All eight ChillBox puzzles will always stay free and ad-free. The time invested in building them can’t be returned, but it can be partly offset.\n\nA small monthly contribution keeps the project growing — funding the game server and coffee for the author."
                                )
                            )
                        }
                        1 -> {
                            Label(tr("Чиллтаун и облако Google", "ChillTown & Google Drive"), true)
                            Label(
                                tr(
                                    "Подписка сразу дарит +${StarEconomy.PREMIUM_GIFT} ⭐ в копилку, открывает градостроитель ChillTown (57 обычных и 8 коллекционных построек до 24×24), и облачные сохранения Google Диска. Онлайн-дуэли через интернет готовятся.\n\nЛокальные дуэли по Wi-Fi и Bluetooth остаются бесплатными во всех играх.",
                                    "Subscribing immediately grants +${StarEconomy.PREMIUM_GIFT} ⭐ and unlocks the ChillTown city builder (57 regular buildings and 8 collectibles up to 24×24), and Google Drive cloud saves. Internet duels are planned.\n\nLocal Wi-Fi and Bluetooth duels stay free across all games."
                                )
                            )
                        }
                        else -> {
                            Label(tr("Подписка Premium", "Premium Subscription"), true)
                            Label(
                                tr(
                                    "Выбери удобный тариф — месячную или годовую подписку. Сразу начисляется подарок +${StarEconomy.PREMIUM_GIFT} ⭐ и открываются ChillTown и облачные сохранения Google Диска.",
                                    "Choose a monthly or yearly subscription. Immediately receive +${StarEconomy.PREMIUM_GIFT} ⭐ and unlock ChillTown and Google Drive cloud saves."
                                )
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) {
                    Box(
                        Modifier
                            .size(if (it == page) 22.dp else 7.dp, 7.dp)
                            .background(
                                if (it == page) LocalAppPalette.current.accentBlue else LocalAppPalette.current.border,
                                RoundedCornerShape(4.dp)
                            )
                    )
                }
            }
            if (page < 2) {
                Action(tr("Дальше", "Next"), true) {
                    page++
                    if (page == 2) prefs.edit().putBoolean("tour", true).apply()
                }
            } else {
                PremiumCheckout(hub.townStore)
            }
            if (page > 0) Action(tr("Назад", "Back")) { page-- }
            Action(tr("Закрыть", "Close"), click = close)
        }
    }
}
