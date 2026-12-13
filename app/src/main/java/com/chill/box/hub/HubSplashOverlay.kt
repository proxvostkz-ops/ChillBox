package com.chill.box.hub

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.chill.box.R
import com.chill.box.core.ChillMascotImage
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.MascotPose
import com.chill.box.core.TactileBackground
import com.chill.box.core.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HubSplashOverlay(onFinished: () -> Unit) {
    val palette = LocalAppPalette.current
    var exiting by remember { mutableStateOf(false) }

    val enterScale = remember { Animatable(0.88f) }
    val enterAlpha = remember { Animatable(0f) }
    val screenAlpha = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    fun finishIntro() {
        if (exiting) return
        exiting = true
        scope.launch {
            screenAlpha.animateTo(0f, animationSpec = tween(260, easing = FastOutSlowInEasing))
            onFinished()
        }
    }

    LaunchedEffect(Unit) {
        enterAlpha.animateTo(1f, animationSpec = tween(300, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        enterScale.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing))
        delay(1800L)
        finishIntro()
    }

    TactileBackground(
        modifier = Modifier
            .alpha(screenAlpha.value)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { finishIntro() }
            )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            val isTablet = minOf(maxWidth, maxHeight) >= 600.dp
            // +20% larger than the original splash mascot (176dp -> 212dp phone, 220dp -> 264dp tablet)
            val mascotSize = if (isTablet) 264.dp else 212.dp

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .scale(enterScale.value)
                    .alpha(enterAlpha.value)
            ) {
                AnimatedSplashFox(size = mascotSize)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    color = palette.textPrimary,
                    fontSize = if (isTablet) 46.sp else 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = tr("Сборник спокойных головоломок", "Calm Offline Puzzle Collection"),
                    color = palette.textSecondary,
                    fontSize = if (isTablet) 20.sp else 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun AnimatedSplashFox(size: Dp) {
    val palette = LocalAppPalette.current
    val haloColor = when {
        palette.isHighContrast -> Color(0xFFFFFFFF).copy(alpha = 0.14f)
        palette.isDarkSurface -> Color(0xFF8CC8FF).copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.50f)
    }
    val shadowColor = when {
        palette.isHighContrast -> Color.Transparent
        palette.isDarkSurface -> Color.Black.copy(alpha = 0.34f)
        else -> Color(0xFF1E293B).copy(alpha = 0.14f)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val context = LocalContext.current
        val animatedDrawable = remember(context) {
            runCatching {
                val source = ImageDecoder.createSource(context.resources, R.raw.mascot_splash_anim)
                ImageDecoder.decodeDrawable(source) as? AnimatedImageDrawable
            }.getOrNull()
        }

        if (animatedDrawable != null) {
            DisposableEffect(animatedDrawable) {
                animatedDrawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                animatedDrawable.start()
                onDispose {
                    animatedDrawable.stop()
                }
            }

            val boxWidth = size * 0.88f
            Box(
                modifier = Modifier
                    .size(width = boxWidth, height = size)
                    .drawBehind {
                        // Gentle ambient halo behind the mascot
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(haloColor, Color.Transparent),
                                center = Offset(this.size.width * 0.5f, this.size.height * 0.48f),
                                radius = this.size.minDimension * 0.54f
                            ),
                            radius = this.size.minDimension * 0.54f,
                            center = Offset(this.size.width * 0.5f, this.size.height * 0.48f)
                        )
                        // Clean native grounding shadow under the shoes (replaces GIF paper smudge)
                        if (shadowColor.alpha > 0f) {
                            val ovalW = this.size.width * 0.52f
                            val ovalH = this.size.height * 0.055f
                            drawOval(
                                color = shadowColor,
                                topLeft = Offset((this.size.width - ovalW) * 0.46f, this.size.height * 0.905f),
                                size = Size(ovalW, ovalH)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageDrawable(animatedDrawable)
                        }
                    },
                    update = { view ->
                        if (view.drawable !== animatedDrawable) {
                            view.setImageDrawable(animatedDrawable)
                        }
                        if (!animatedDrawable.isRunning) {
                            animatedDrawable.start()
                        }
                    }
                )
            }
            return
        }
    }

    // Graceful fallback on Android 8.0–8.1 (API 26–27)
    ChillMascotImage(
        pose = MascotPose.LOADING,
        size = size,
        animateEntrance = false
    )
}
