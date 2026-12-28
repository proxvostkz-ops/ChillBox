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
    val p = LocalAppPalette.current
    if (p.powerProfile == PowerProfile.ECO) return@composed this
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

// Sample the animation clock inside the layer, not during composition.
// Time buckets bound native effect creation on 90/120/144 Hz displays.
fun Modifier.studioWaterRippleShader(
    enabled:Boolean, start:Long, duration:Long, clock:()->Long
): Modifier = composed {
    val p = LocalAppPalette.current
    if (p.powerProfile == PowerProfile.ECO) return@composed this
    if (!enabled || start<=0 || duration<=0 || Build.VERSION.SDK_INT < 33) return@composed this
    val shader=remember { runCatching { RuntimeShader(AGSL_WATER_RIPPLE) }.getOrNull() }
        ?: return@composed this
    val step=remember(start,duration) {
        androidx.compose.runtime.derivedStateOf {
            val dt=clock()-start
            if(dt<=0 || dt>=duration) -1L else dt/16_666_667L
        }
    }
    this.graphicsLayer {
        val bucket=step.value
        renderEffect=if(bucket<0 || size.minDimension<=0) null else runCatching {
            val t=bucket*16_666_667L
            val strength=kotlin.math.sin(t.toDouble()/duration*kotlin.math.PI).toFloat()*1.85f
            if(strength<=.05f) null else {
                shader.setFloatUniform("resolution",size.width,size.height)
                shader.setFloatUniform("time",GameAnimation.seconds(t).toFloat())
                shader.setFloatUniform("strength",strength)
                RenderEffect.createRuntimeShaderEffect(shader,"content").asComposeRenderEffect()
            }
        }.getOrNull()
    }
}

// Cache a small fixed set of pulse strengths per board and viewport.
// A completed pulse has no render effect and incurs no offscreen pass.
fun Modifier.studioComboBloomShader(enabled:Boolean,start:Long,clock:()->Long):Modifier = composed {
    val p = LocalAppPalette.current
    if (p.powerProfile == PowerProfile.ECO) return@composed this
    if(!enabled || start<=0 || Build.VERSION.SDK_INT < 33) return@composed this
    val shader=remember { runCatching { RuntimeShader(AGSL_COMBO_BLOOM) }.getOrNull() }
        ?: return@composed this
    val step=remember(start){
        androidx.compose.runtime.derivedStateOf {
            val p=GameAnimation.progress(clock(),start,GameAnimation.nanos(420))
            ((1-p)*(1-p)*24+.5f).toInt()
        }
    }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val layers=remember(viewport){arrayOfNulls<androidx.compose.ui.graphics.RenderEffect>(25)}
    this.onSizeChanged { if(it!=viewport)viewport=it }.graphicsLayer {
        val index=step.value
        renderEffect=if(index==0 || viewport.width<=0 || viewport.height<=0)null
        else layers[index] ?: runCatching {
            shader.setFloatUniform("resolution",viewport.width.toFloat(),viewport.height.toFloat())
            shader.setFloatUniform("intensity",index/24f)
            RenderEffect.createRuntimeShaderEffect(shader,"content").asComposeRenderEffect().also { layers[index]=it }
        }.getOrNull()
    }
}
