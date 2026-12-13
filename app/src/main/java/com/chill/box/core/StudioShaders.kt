package com.chill.box.core

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize

private const val AGSL_RETRO_CRT = """
    uniform shader content;
    uniform float2 resolution;
    half4 main(float2 fragCoord) {
        half4 c = content.eval(fragCoord);
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float scan = 0.965 + 0.035 * sin(fragCoord.y * 1.45);
        float2 d = uv - float2(0.5, 0.5);
        float vig = clamp(1.0 - dot(d, d) * 0.24, 0.86, 1.0);
        return half4(c.rgb * half(scan * vig), c.a);
    }
"""

private const val AGSL_WATER_RIPPLE = """
    uniform shader content;
    uniform float2 resolution;
    uniform float time;
    uniform float strength;
    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float wave = sin(uv.y * 28.0 - time * 14.0) * strength;
        float2 shifted = float2(
            clamp(fragCoord.x + wave, 0.0, max(resolution.x - 1.0, 0.0)),
            fragCoord.y
        );
        half4 c = content.eval(shifted);
        float sheen = max(0.0, sin(uv.y * 28.0 - time * 14.0)) * (strength * 0.018);
        return half4(min(half3(1.0), c.rgb + half3(sheen)), c.a);
    }
"""

private const val AGSL_COMBO_BLOOM = """
    uniform shader content;
    uniform float2 resolution;
    uniform float intensity;
    half4 main(float2 fragCoord) {
        half4 base = content.eval(fragCoord);
        float2 uv = fragCoord / max(resolution, float2(1.0, 1.0));
        float2 d = uv - float2(0.5, 0.45);
        float radial = clamp(1.0 - length(d) * 1.35, 0.0, 1.0);
        float lift = radial * intensity * 0.14;
        return half4(min(half3(1.0), base.rgb + half3(lift, lift * 0.96, lift * 0.72)), base.a);
    }
"""

/**
 * Cached native AGSL CRT phosphor shader on Android 13+ for 8-Bit Retro mode.
 * Zero per-frame allocations: RenderEffect is built once per viewport size.
 */
fun Modifier.studioRetroCrtShader(enabled: Boolean): Modifier = composed {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed this
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val shader = remember { runCatching { RuntimeShader(AGSL_RETRO_CRT) }.getOrNull() }
    if (shader == null) return@composed this

    val cachedEffect = remember(shader, boxSize) {
        if (boxSize.width > 0 && boxSize.height > 0) {
            runCatching {
                shader.setFloatUniform("resolution", boxSize.width.toFloat(), boxSize.height.toFloat())
                RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
            }.getOrNull()
        } else {
            null
        }
    }

    this
        .onSizeChanged { if (it != boxSize) boxSize = it }
        .graphicsLayer {
            renderEffect = cachedEffect
        }
}

/**
 * Active-only AGSL liquid refraction ripple shader during Water Sort pouring (Android 13+).
 * Zero idle overhead: becomes a complete no-op when strengthPx <= 0.05f.
 */
fun Modifier.studioWaterRippleShader(
    enabled: Boolean,
    timeSec: Float,
    strengthPx: Float
): Modifier = composed {
    if (!enabled || strengthPx <= 0.05f || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed this
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val shader = remember { runCatching { RuntimeShader(AGSL_WATER_RIPPLE) }.getOrNull() }
    if (shader == null) return@composed this

    this
        .onSizeChanged { if (it != boxSize) boxSize = it }
        .graphicsLayer {
            renderEffect = if (boxSize.width > 0 && boxSize.height > 0) {
                runCatching {
                    shader.setFloatUniform("resolution", boxSize.width.toFloat(), boxSize.height.toFloat())
                    shader.setFloatUniform("time", timeSec)
                    shader.setFloatUniform("strength", strengthPx.coerceIn(0f, 3.5f))
                    RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
                }.getOrNull()
            } else {
                null
            }
        }
}

/**
 * Active-only AGSL radial bloom pulse during combo bursts (Android 13+).
 * Zero idle overhead: becomes a complete no-op when intensity <= 0.02f.
 */
fun Modifier.studioComboBloomShader(
    enabled: Boolean,
    intensity: Float
): Modifier = composed {
    if (!enabled || intensity <= 0.02f || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@composed this
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val shader = remember { runCatching { RuntimeShader(AGSL_COMBO_BLOOM) }.getOrNull() }
    if (shader == null) return@composed this

    this
        .onSizeChanged { if (it != boxSize) boxSize = it }
        .graphicsLayer {
            renderEffect = if (boxSize.width > 0 && boxSize.height > 0) {
                runCatching {
                    shader.setFloatUniform("resolution", boxSize.width.toFloat(), boxSize.height.toFloat())
                    shader.setFloatUniform("intensity", intensity.coerceIn(0f, 1f))
                    RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
                }.getOrNull()
            } else {
                null
            }
        }
}
