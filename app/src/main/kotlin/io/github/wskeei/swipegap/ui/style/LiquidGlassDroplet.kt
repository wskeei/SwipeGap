package io.github.wskeei.swipegap.ui.style

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy.DropletOpticalPreset
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy.DropletRenderTier
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy.DropletRole
import kotlin.math.abs
import kotlin.math.roundToInt

enum class DropletVeilPlacement {
    BehindLocalSource,
    OverLocalSource,
}

@Stable
class DropletSourceState(val localLayer: GraphicsLayer) {
    var isCaptured by mutableStateOf(false)
    var sizePx by mutableStateOf(Size.Zero)
    var originInRoot by mutableStateOf(Offset.Zero)
    var rootScaleX by mutableFloatStateOf(1f)
    var rootScaleY by mutableFloatStateOf(1f)
}

/** Zero-allocation mutable pose populated per frame in draw/layer phase. */
class DropletPoseOut {
    var centerXPx: Float = 0f
    var centerYPx: Float = 0f
    var translationXPx: Float = 0f
    var translationYPx: Float = 0f
    var scaleX: Float = 1f
    var scaleY: Float = 1f
    var engagement: Float = 0f
    var velocityNorm: Float = 0f
    var velocitySign: Float = 0f
}

@Composable
fun rememberDropletSource(): DropletSourceState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { DropletSourceState(layer) }
}

fun Modifier.dropletSource(
    state: DropletSourceState,
    enabled: Boolean = true,
): Modifier = composed {
    val access = LocalLiquidGlassAccessibility.current
    val capture = enabled && Build.VERSION.SDK_INT >= 31 && !access.reduceTransparency && !access.powerSaveMode
    DisposableEffect(state, capture) {
        if (!capture) {
            state.isCaptured = false
        }
        onDispose { state.isCaptured = false }
    }
    if (!capture) return@composed this
    onGloballyPositioned { coords ->
        val origin = coords.localToRoot(Offset.Zero)
        val w = coords.size.width.coerceAtLeast(1).toFloat()
        val h = coords.size.height.coerceAtLeast(1).toFloat()
        val end = coords.localToRoot(Offset(w, h))
        state.originInRoot = origin
        state.rootScaleX = ((end.x - origin.x) / w).takeIf { it.isFinite() && it > 0.01f } ?: 1f
        state.rootScaleY = ((end.y - origin.y) / h).takeIf { it.isFinite() && it > 0.01f } ?: 1f
    }.drawWithContent {
        state.sizePx = size
        if (size.width <= 1f || size.height <= 1f) {
            state.isCaptured = false
            drawContent()
        } else {
            state.localLayer.record { this@drawWithContent.drawContent() }
            if (!state.isCaptured) {
                state.isCaptured = true
            }
            drawLayer(state.localLayer)
        }
    }
}

private const val DROPLET_AGSL = """
uniform shader uSource;
uniform float2 uSize;
uniform float uRadius;
uniform float uCenterMag;
uniform float uRimBandPx;
uniform float uRimOffsetPx;
uniform float uSaturation;
uniform float uDispersionPx;
uniform float uOuterRimPx;
uniform float uMeniscusShadowPx;
uniform float uMeniscusShadow;
uniform float2 uExponent;
uniform float2 uLight;
uniform float uDark;
uniform float uVeil;

half4 main(float2 coord) {
    float2 halfSize = uSize * 0.5;
    float2 p = coord - halfSize;
    float r = clamp(uRadius, 1.0, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - halfSize + float2(r);
    float2 corner = max(q, float2(0.0));
    float len = length(corner);
    float edge = max(r - len - min(max(q.x, q.y), 0.0), 0.0);
    float2 n = len > 0.0001 ? sign(p) * corner / len :
        (q.x > q.y ? float2(sign(p.x), 0.0) : float2(0.0, sign(p.y)));
    float t = clamp(1.0 - edge / max(uRimBandPx, 1.0), 0.0, 1.0);
    float bend = t * t;
    float2 hi = max(uSize - float2(0.5), float2(0.5));
    float2 uv = clamp(halfSize + p / uCenterMag - n * (bend * uRimOffsetPx), float2(0.5), hi);
    half4 samplePx = uSource.eval(uv);
    float3 rgb = float3(samplePx.rgb) / max(float(samplePx.a), 0.001);
    if (uDispersionPx > 0.05 && bend > 0.08) {
        float2 delta = n * bend * uDispersionPx;
        half4 sR = uSource.eval(clamp(uv + delta, float2(0.5), hi));
        half4 sB = uSource.eval(clamp(uv - delta, float2(0.5), hi));
        rgb.r = float(sR.r) / max(float(sR.a), 0.001);
        rgb.b = float(sB.b) / max(float(sB.a), 0.001);
    }
    rgb = clamp(rgb, 0.0, 1.0);
    float lum = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    rgb = mix(clamp(mix(float3(lum), rgb, uSaturation), 0.0, 1.0),
              mix(float3(1.0), float3(0.10, 0.10, 0.12), uDark), uVeil);
    float incident = dot(n, normalize(float2(-0.48, -0.88)));
    float k = max(incident, 0.0);
    float bounce = max(-incident, 0.0);
    float outerWidth = max(uOuterRimPx, 0.5);
    float inner = smoothstep(0.0, 1.0, edge / (outerWidth * 0.9))
        * exp(-min(edge / max(uMeniscusShadowPx, 1.0), 16.0));
    rgb *= mix(float3(1.0), float3(0.86, 0.89, 0.94), inner * (0.35 + 0.65 * bounce) * uMeniscusShadow);
    float k2 = k * k;
    float k4 = k2 * k2;
    float k5 = k4 * k;
    float keySpec = uExponent.x < 5.0
        ? mix(k4, k5, clamp(uExponent.x - 4.0, 0.0, 1.0))
        : mix(k5, k4 * k2, clamp(uExponent.x - 5.0, 0.0, 1.0));
    float b2 = bounce * bounce;
    float b6 = b2 * b2 * b2;
    float fillSpec = mix(b6, b6 * bounce, clamp(uExponent.y - 6.0, 0.0, 1.0));
    float3 key = mix(float3(1.0), float3(0.94, 0.97, 1.0), uDark);
    float3 fill = mix(float3(0.98, 0.99, 1.0), float3(0.82, 0.92, 1.0), uDark);
    rgb += exp(-min(edge / outerWidth, 16.0)) * (
        key * keySpec * uLight.x +
        fill * fillSpec * uLight.y);
    return half4(clamp(rgb, 0.0, 1.0), 1.0);
}
"""

@RequiresApi(33)
private fun createDropletRenderEffect(
    size: IntSize,
    radius: Float,
    density: Float,
    preset: DropletOpticalPreset,
    dark: Boolean,
): androidx.compose.ui.graphics.RenderEffect? = runCatching {
    val band = maxOf(2f, minOf(size.width, size.height) * preset.rimBandRatio)
    val shader = RuntimeShader(DROPLET_AGSL).apply {
        setFloatUniform("uSize", size.width.toFloat(), size.height.toFloat())
        setFloatUniform("uRadius", radius.coerceIn(1f, minOf(size.width, size.height) * 0.5f))
        setFloatUniform("uCenterMag", preset.centerMagnification)
        setFloatUniform("uRimBandPx", band)
        setFloatUniform("uRimOffsetPx", band * preset.rimOffsetRatio)
        setFloatUniform("uSaturation", preset.saturationBoost)
        setFloatUniform("uDispersionPx", preset.dispersionPx * preset.sampleScale)
        setFloatUniform("uOuterRimPx", (preset.outerRimWidthDp * density * preset.sampleScale).coerceAtLeast(0.5f))
        setFloatUniform("uMeniscusShadowPx", (preset.meniscusShadowWidthDp * density * preset.sampleScale).coerceAtLeast(1f))
        setFloatUniform("uMeniscusShadow", preset.meniscusShadowRest)
        setFloatUniform("uExponent", preset.primaryCrescentExponent, preset.secondaryCrescentExponent)
        setFloatUniform("uLight", preset.primaryCrescentRest, preset.secondaryCrescentRest)
        setFloatUniform("uDark", if (dark) 1f else 0f)
        setFloatUniform("uVeil", preset.shaderBaseVeilAlpha)
    }
    RenderEffect.createRuntimeShaderEffect(shader, "uSource").asComposeRenderEffect()
}.getOrNull()

private fun DrawScope.replayLayerCentered(
    layer: GraphicsLayer,
    cx: Float,
    cy: Float,
    sx: Float,
    sy: Float,
) {
    translate(size.width * 0.5f, size.height * 0.5f) {
        scale(sx, sy, Offset.Zero) {
            translate(-cx, -cy) { drawLayer(layer) }
        }
    }
}

private fun DrawScope.paintDropletVeil(
    preset: DropletOpticalPreset,
    rest: Color,
    active: Color,
    wash: Color,
    engagement: Float,
    restAlphaOverride: Float? = null,
    activeAlphaOverride: Float? = null,
) {
    val restA = restAlphaOverride ?: preset.restVeilAlpha
    val activeA = activeAlphaOverride ?: preset.activeVeilAlpha
    val alpha = (restA + engagement * (activeA - restA)).coerceIn(0f, 1f)
    if (alpha > 0.002f) {
        drawRect(lerp(rest, active, engagement), alpha = alpha)
    }
    if (wash.alpha > 0f) {
        val washAlpha = (preset.primaryWashRestAlpha +
            engagement * (preset.primaryWashActiveAlpha - preset.primaryWashRestAlpha))
            .coerceIn(0f, 1f)
        if (washAlpha > 0.002f) {
            drawRect(wash, alpha = washAlpha)
        }
    }
}

private class DropletViewportCache {
    var cx = Float.NaN
    var cy = Float.NaN
    var sx = Float.NaN
    var sy = Float.NaN
    var engagement = Float.NaN
    var baseArgb = 0
    var restArgb = 0
    var activeArgb = 0
    var washArgb = 0
    var hasLocal = false
    var hasBackdrop = false
    var sourceOrigin = Offset.Unspecified
    var backdropOrigin = Offset.Unspecified
    var rootScaleX = Float.NaN
    var rootScaleY = Float.NaN

    fun needsRecord(
        cx: Float,
        cy: Float,
        sx: Float,
        sy: Float,
        engagement: Float,
        baseArgb: Int,
        restArgb: Int,
        activeArgb: Int,
        washArgb: Int,
        hasLocal: Boolean,
        hasBackdrop: Boolean,
        sourceOrigin: Offset,
        backdropOrigin: Offset,
        rootScaleX: Float,
        rootScaleY: Float,
    ): Boolean {
        val changed = this.cx != cx ||
            this.cy != cy ||
            this.sx != sx ||
            this.sy != sy ||
            abs(this.engagement - engagement) > 0.002f ||
            this.baseArgb != baseArgb ||
            this.restArgb != restArgb ||
            this.activeArgb != activeArgb ||
            this.washArgb != washArgb ||
            this.hasLocal != hasLocal ||
            this.hasBackdrop != hasBackdrop ||
            this.sourceOrigin != sourceOrigin ||
            this.backdropOrigin != backdropOrigin ||
            this.rootScaleX != rootScaleX ||
            this.rootScaleY != rootScaleY
        if (changed) {
            this.cx = cx
            this.cy = cy
            this.sx = sx
            this.sy = sy
            this.engagement = engagement
            this.baseArgb = baseArgb
            this.restArgb = restArgb
            this.activeArgb = activeArgb
            this.washArgb = washArgb
            this.hasLocal = hasLocal
            this.hasBackdrop = hasBackdrop
            this.sourceOrigin = sourceOrigin
            this.backdropOrigin = backdropOrigin
            this.rootScaleX = rootScaleX
            this.rootScaleY = rootScaleY
        }
        return changed
    }
}

/**
 * Single-pass zero-blur living water-droplet lens modifier:
 * - API 33+: 1-tap positive-Jacobian convex + meniscus AGSL RenderEffect (built once per geometry),
 *   same-frame inverse-scaled local source replay, dual-crescent Fresnel highlights + meniscus shadow.
 * - API 31-32: Clipped local-source geometric magnifier + analytical dual-crescent speculars.
 * - API 26-30 / Power Save / uncaptured source: Zero-capture analytical layered liquid glass.
 * - Reduce Transparency: High-contrast opaque accessible pill with outline hairline.
 *
 * When [veilPlacement] is [DropletVeilPlacement.BehindLocalSource] (BottomBar, SegmentedControl),
 * automatically orders above the sibling label row (`zIndex = 1f`) only while actively replaying
 * the captured local source, and drops behind (`zIndex = -1f`) on non-replaying fallbacks so
 * foreground ink is never occluded.
 */
fun Modifier.dropletLens(
    source: DropletSourceState?,
    role: DropletRole,
    shape: Shape = CircleShape,
    cornerRadiusHint: Dp = 28.dp,
    backingBackdrop: LiquidGlassBackdropState? = null,
    baseColor: Color = Color.Transparent,
    restVeilColor: Color = Color.White,
    activeVeilColor: Color = Color.White,
    primaryWashColor: Color = Color.Transparent,
    restVeilAlphaOverride: Float? = null,
    activeVeilAlphaOverride: Float? = null,
    veilPlacement: DropletVeilPlacement = DropletVeilPlacement.BehindLocalSource,
    elevationRest: Dp = 3.dp,
    elevationActive: Dp = 10.dp,
    enabled: Boolean = true,
    poseProvider: (DropletPoseOut) -> Unit,
): Modifier = composed {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val latestPoseProvider by rememberUpdatedState(poseProvider)

    val preset = remember(role, palette.isDark) {
        LiquidGlassPolicy.resolveDropletPreset(role = role, isDark = palette.isDark)
    }
    val hasSourceCandidate = enabled && (source != null || backingBackdrop != null)
    val renderTier = LiquidGlassPolicy.resolveDropletRenderTier(
        sdkInt = Build.VERSION.SDK_INT,
        reduceTransparency = a11y.reduceTransparency,
        powerSaveMode = a11y.powerSaveMode,
        hasLocalSource = hasSourceCandidate,
    )

    val useAgsl = Build.VERSION.SDK_INT >= 33 && renderTier == DropletRenderTier.AgslDropletLens
    val useClippedMagnifier = Build.VERSION.SDK_INT >= 31 && renderTier == DropletRenderTier.ClippedMagnifierFallback
    val sampleLayer = if (useAgsl) rememberGraphicsLayer() else null
    val layerPose = remember { DropletPoseOut() }
    val drawPose = remember { DropletPoseOut() }

    var selfOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var selfRootScaleX by remember { mutableFloatStateOf(1f) }
    var selfRootScaleY by remember { mutableFloatStateOf(1f) }

    val localCaptured = source?.isCaptured == true
    val backdropCaptured = backingBackdrop?.isCaptured == true
    val replaysLocalSibling = (useAgsl || useClippedMagnifier) &&
        veilPlacement == DropletVeilPlacement.BehindLocalSource &&
        source != null &&
        localCaptured
    val autoZ = if (veilPlacement == DropletVeilPlacement.BehindLocalSource && source != null) {
        if (replaysLocalSibling) 1f else -1f
    } else {
        0f
    }

    val selfPositionMod = if (source == null && backingBackdrop != null && (useAgsl || useClippedMagnifier)) {
        Modifier.onGloballyPositioned { coords ->
            val origin = coords.localToRoot(Offset.Zero)
            val w = coords.size.width.coerceAtLeast(1).toFloat()
            val h = coords.size.height.coerceAtLeast(1).toFloat()
            val end = coords.localToRoot(Offset(w, h))
            selfOriginInRoot = origin
            selfRootScaleX = ((end.x - origin.x) / w).takeIf { it.isFinite() && it > 0.01f } ?: 1f
            selfRootScaleY = ((end.y - origin.y) / h).takeIf { it.isFinite() && it > 0.01f } ?: 1f
        }
    } else {
        Modifier
    }

    this
        .then(if (autoZ != 0f) Modifier.zIndex(autoZ) else Modifier)
        .then(selfPositionMod)
        .glassMotionFrameRate()
        .graphicsLayer {
            latestPoseProvider(layerPose)
            val e = layerPose.engagement.coerceIn(0f, 1f)
            translationX = layerPose.translationXPx
            translationY = layerPose.translationYPx
            scaleX = layerPose.scaleX.takeIf { it.isFinite() && it > 0.05f } ?: 1f
            scaleY = layerPose.scaleY.takeIf { it.isFinite() && it > 0.05f } ?: 1f
            val elevDp = if (!enabled || renderTier == DropletRenderTier.OpaqueAccessible) {
                if (renderTier == DropletRenderTier.OpaqueAccessible) elevationRest * 0.5f else 0.dp
            } else {
                elevationRest + (elevationActive - elevationRest) * e
            }
            shadowElevation = elevDp.toPx().coerceAtLeast(0f)
            ambientShadowColor = palette.ambientShadow
            spotShadowColor = palette.ambientShadow
            this.shape = shape
            clip = true
        }
        .drawWithCache {
            val minDim = minOf(size.width, size.height)
            val radiusPx = if (shape == CircleShape) {
                minDim * 0.5f
            } else {
                cornerRadiusHint.toPx().coerceAtMost(minDim * 0.5f)
            }.coerceAtLeast(1f)
            val cornerRadius = CornerRadius(radiusPx, radiusPx)
            val sampleScale = preset.sampleScale.coerceIn(0.5f, 1f)
            val sampleSize = IntSize(
                (size.width * sampleScale).roundToInt().coerceAtLeast(2),
                (size.height * sampleScale).roundToInt().coerceAtLeast(2),
            )
            val agslEffect = if (Build.VERSION.SDK_INT >= 33 && useAgsl) {
                createDropletRenderEffect(
                    size = sampleSize,
                    radius = radiusPx * sampleScale,
                    density = density,
                    preset = preset,
                    dark = palette.isDark,
                )
            } else {
                null
            }
            if (sampleLayer != null) {
                // Clear an earlier effect if a new geometry cannot construct its shader.
                sampleLayer.renderEffect = agslEffect
            }
            val viewportCache = DropletViewportCache()

            // Pre-cached dual-crescent Fresnel & inner meniscus shadow strokes (zero per-frame alloc)
            val rimStrokePx = (preset.outerRimWidthDp * 0.72f).dp.toPx().coerceAtLeast(1f)
            val rimStroke = Stroke(width = rimStrokePx)
            val rimInset = Offset(rimStrokePx * 0.5f, rimStrokePx * 0.5f)
            val rimSize = Size(
                (size.width - rimStrokePx).coerceAtLeast(0f),
                (size.height - rimStrokePx).coerceAtLeast(0f),
            )
            val innerStrokePx = (preset.meniscusShadowWidthDp * 0.48f).dp.toPx().coerceAtLeast(1f)
            val innerStroke = Stroke(width = innerStrokePx)
            val innerOffset = rimStrokePx + innerStrokePx * 0.45f
            val innerInset = Offset(innerOffset, innerOffset)
            val innerSize = Size(
                (size.width - innerOffset * 2f).coerceAtLeast(0f),
                (size.height - innerOffset * 2f).coerceAtLeast(0f),
            )
            val innerRadius = CornerRadius(
                (radiusPx - innerOffset).coerceAtLeast(1f),
                (radiusPx - innerOffset).coerceAtLeast(1f),
            )

            val primaryHighlightTint = palette.dropletPrimaryCrescent
            val secondaryBounceTint = palette.dropletSecondaryCrescent
            val meniscusDarkTint = palette.dropletMeniscusShadow

            val primaryCrescentBrush = Brush.linearGradient(
                0f to primaryHighlightTint,
                0.24f to primaryHighlightTint.copy(alpha = 0.40f),
                0.44f to Color.Transparent,
                1f to Color.Transparent,
                start = Offset.Zero,
                end = Offset(size.width * 0.72f, size.height),
            )
            val secondaryCrescentBrush = Brush.linearGradient(
                0f to Color.Transparent,
                0.60f to Color.Transparent,
                0.82f to secondaryBounceTint.copy(alpha = 0.34f),
                1f to secondaryBounceTint,
                start = Offset(size.width * 0.28f, 0f),
                end = Offset(size.width, size.height),
            )
            val meniscusShadowBrush = Brush.linearGradient(
                0f to meniscusDarkTint.copy(alpha = 0.16f),
                0.45f to Color.Transparent,
                0.78f to meniscusDarkTint.copy(alpha = 0.42f),
                1f to meniscusDarkTint.copy(alpha = 0.85f),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val outlineStrokePx = 1.dp.toPx()
            val outlineStroke = Stroke(width = outlineStrokePx)
            val outlineInset = Offset(outlineStrokePx * 0.5f, outlineStrokePx * 0.5f)
            val outlineSize = Size(
                (size.width - outlineStrokePx).coerceAtLeast(0f),
                (size.height - outlineStrokePx).coerceAtLeast(0f),
            )
            val opaqueBase = if (baseColor.alpha >= 0.99f) {
                baseColor
            } else {
                palette.scrollEdgeColor.copy(alpha = 1f)
            }

            fun DrawScope.drawCrescentBoost(
                engagement: Float,
                includeRestBaseline: Boolean,
                velocityShiftPx: Float = 0f,
            ) {
                val primaryAlpha = if (includeRestBaseline) {
                    preset.primaryCrescentRest + engagement * (preset.primaryCrescentActive - preset.primaryCrescentRest)
                } else {
                    engagement * (preset.primaryCrescentActive - preset.primaryCrescentRest)
                }.coerceIn(0f, 1f)
                val secondaryAlpha = if (includeRestBaseline) {
                    preset.secondaryCrescentRest + engagement * (preset.secondaryCrescentActive - preset.secondaryCrescentRest)
                } else {
                    engagement * (preset.secondaryCrescentActive - preset.secondaryCrescentRest)
                }.coerceIn(0f, 1f)
                val shadowAlpha = if (includeRestBaseline) {
                    preset.meniscusShadowRest + engagement * (preset.meniscusShadowActive - preset.meniscusShadowRest)
                } else {
                    engagement * (preset.meniscusShadowActive - preset.meniscusShadowRest)
                }.coerceIn(0f, 1f)

                if (shadowAlpha > 0.005f && innerSize.width > 1f && innerSize.height > 1f) {
                    drawRoundRect(
                        brush = meniscusShadowBrush,
                        topLeft = innerInset,
                        size = innerSize,
                        cornerRadius = innerRadius,
                        alpha = shadowAlpha,
                        style = innerStroke,
                    )
                }
                if (primaryAlpha > 0.005f && rimSize.width > 1f && rimSize.height > 1f) {
                    translate(left = velocityShiftPx) {
                        drawRoundRect(
                            brush = primaryCrescentBrush,
                            topLeft = rimInset,
                            size = rimSize,
                            cornerRadius = cornerRadius,
                            alpha = primaryAlpha,
                            style = rimStroke,
                        )
                    }
                }
                if (secondaryAlpha > 0.005f && rimSize.width > 1f && rimSize.height > 1f) {
                    translate(left = -velocityShiftPx * 0.6f) {
                        drawRoundRect(
                            brush = secondaryCrescentBrush,
                            topLeft = rimInset,
                            size = rimSize,
                            cornerRadius = cornerRadius,
                            alpha = secondaryAlpha,
                            style = rimStroke,
                        )
                    }
                }
            }

            onDrawBehind {
                if (size.width <= 1f || size.height <= 1f) return@onDrawBehind
                latestPoseProvider(drawPose)
                val engagement = drawPose.engagement.coerceIn(0f, 1f)
                val sx = drawPose.scaleX.takeIf { it.isFinite() && it > 0.05f } ?: 1f
                val sy = drawPose.scaleY.takeIf { it.isFinite() && it > 0.05f } ?: 1f
                val cx = drawPose.centerXPx.takeIf { it.isFinite() && it > 0f } ?: (size.width * 0.5f)
                val cy = drawPose.centerYPx.takeIf { it.isFinite() && it > 0f } ?: (size.height * 0.5f)

                // Tier 0: Reduce Transparency -> Opaque high-contrast accessible surface
                if (renderTier == DropletRenderTier.OpaqueAccessible) {
                    val opaqueFill = when (role) {
                        DropletRole.BottomBarDroplet -> primaryContainer
                        DropletRole.SwitchThumbDroplet,
                        DropletRole.FloatingChromeDroplet -> restVeilColor.copy(alpha = 1f)
                        DropletRole.SegmentedDroplet -> palette.opaqueAccessibleFill
                    }
                    val opaqueBorder = if (role == DropletRole.BottomBarDroplet) {
                        primaryColor.copy(alpha = if (palette.isDark) 0.45f else 0.30f)
                    } else {
                        outlineVariant
                    }
                    drawRoundRect(color = opaqueFill, cornerRadius = cornerRadius)
                    drawRoundRect(
                        color = opaqueBorder,
                        topLeft = outlineInset,
                        size = outlineSize,
                        cornerRadius = cornerRadius,
                        style = outlineStroke,
                    )
                    return@onDrawBehind
                }

                val liveLocal = source?.takeIf { it.isCaptured }
                val liveBackdrop = backingBackdrop?.takeIf { it.isCaptured }
                val drawTier = LiquidGlassPolicy.resolveDropletDrawTier(
                    requested = renderTier,
                    sourceCaptured = liveLocal != null || liveBackdrop != null,
                    shaderReady = agslEffect != null && sampleLayer != null,
                )
                val velocityShiftPx = drawPose.velocitySign * drawPose.velocityNorm * (size.width * 0.04f)

                // Tier 1: API 33+ Single-Pass Zero-Blur AGSL Droplet Lens
                if (drawTier == DropletRenderTier.AgslDropletLens && sampleLayer != null) {
                    val refOrigin = source?.originInRoot ?: selfOriginInRoot
                    val refScaleX = source?.rootScaleX ?: selfRootScaleX
                    val refScaleY = source?.rootScaleY ?: selfRootScaleY
                    val bgOrigin = liveBackdrop?.rootOriginInRoot ?: Offset.Zero

                    if (viewportCache.needsRecord(
                            cx = cx,
                            cy = cy,
                            sx = sx,
                            sy = sy,
                            engagement = engagement,
                            baseArgb = opaqueBase.toArgb(),
                            restArgb = restVeilColor.toArgb(),
                            activeArgb = activeVeilColor.toArgb(),
                            washArgb = primaryWashColor.toArgb(),
                            hasLocal = liveLocal != null,
                            hasBackdrop = liveBackdrop != null,
                            sourceOrigin = refOrigin,
                            backdropOrigin = bgOrigin,
                            rootScaleX = refScaleX,
                            rootScaleY = refScaleY,
                        )
                    ) {
                        sampleLayer.record(size = sampleSize) {
                            drawRect(opaqueBase)
                            if (liveBackdrop != null) {
                                val bgCx = refOrigin.x + cx * refScaleX - bgOrigin.x
                                val bgCy = refOrigin.y + cy * refScaleY - bgOrigin.y
                                replayLayerCentered(
                                    layer = liveBackdrop.contentLayer,
                                    cx = bgCx,
                                    cy = bgCy,
                                    sx = sampleScale / (sx * refScaleX),
                                    sy = sampleScale / (sy * refScaleY),
                                )
                            }
                            if (veilPlacement == DropletVeilPlacement.BehindLocalSource) {
                                paintDropletVeil(
                                    preset, restVeilColor, activeVeilColor, primaryWashColor,
                                    engagement, restVeilAlphaOverride, activeVeilAlphaOverride,
                                )
                            }
                            if (liveLocal != null) {
                                replayLayerCentered(
                                    layer = liveLocal.localLayer,
                                    cx = cx,
                                    cy = cy,
                                    sx = sampleScale / sx,
                                    sy = sampleScale / sy,
                                )
                            }
                            if (veilPlacement == DropletVeilPlacement.OverLocalSource) {
                                paintDropletVeil(
                                    preset, restVeilColor, activeVeilColor, primaryWashColor,
                                    engagement, restVeilAlphaOverride, activeVeilAlphaOverride,
                                )
                            }
                        }
                    }

                    val invScaleX = size.width / sampleSize.width.toFloat()
                    val invScaleY = size.height / sampleSize.height.toFloat()
                    scale(invScaleX, invScaleY, Offset.Zero) {
                        drawLayer(sampleLayer)
                    }
                    if (engagement > 0.01f) {
                        drawCrescentBoost(
                            engagement = engagement,
                            includeRestBaseline = false,
                            velocityShiftPx = velocityShiftPx,
                        )
                    }
                    return@onDrawBehind
                }

                // Tier 2: API 31-32 or rejected AGSL: clipped geometric magnifier (zero blur)
                if (drawTier == DropletRenderTier.ClippedMagnifierFallback) {
                    val mag = preset.centerMagnification
                    val refOrigin = source?.originInRoot ?: selfOriginInRoot
                    val refScaleX = source?.rootScaleX ?: selfRootScaleX
                    val refScaleY = source?.rootScaleY ?: selfRootScaleY
                    drawRect(opaqueBase)
                    if (liveBackdrop != null) {
                        val bgCx = refOrigin.x + cx * refScaleX - liveBackdrop.rootOriginInRoot.x
                        val bgCy = refOrigin.y + cy * refScaleY - liveBackdrop.rootOriginInRoot.y
                        replayLayerCentered(
                            layer = liveBackdrop.contentLayer,
                            cx = bgCx,
                            cy = bgCy,
                            sx = mag / (sx * refScaleX),
                            sy = mag / (sy * refScaleY),
                        )
                    }
                    if (veilPlacement == DropletVeilPlacement.BehindLocalSource) {
                        paintDropletVeil(
                            preset, restVeilColor, activeVeilColor, primaryWashColor,
                            engagement, restVeilAlphaOverride, activeVeilAlphaOverride,
                        )
                    }
                    if (liveLocal != null) {
                        replayLayerCentered(
                            layer = liveLocal.localLayer,
                            cx = cx,
                            cy = cy,
                            sx = mag / sx,
                            sy = mag / sy,
                        )
                    }
                    if (veilPlacement == DropletVeilPlacement.OverLocalSource) {
                        paintDropletVeil(
                            preset, restVeilColor, activeVeilColor, primaryWashColor,
                            engagement, restVeilAlphaOverride, activeVeilAlphaOverride,
                        )
                    }
                    drawCrescentBoost(
                        engagement = engagement,
                        includeRestBaseline = true,
                        velocityShiftPx = velocityShiftPx,
                    )
                    return@onDrawBehind
                }

                // Tier 3: API 26-30 / Power Save / uncaptured source -> Analytical Liquid Glass
                paintDropletVeil(
                    preset, restVeilColor, activeVeilColor, primaryWashColor,
                    engagement, restVeilAlphaOverride, activeVeilAlphaOverride,
                )
                drawCrescentBoost(
                    engagement = engagement,
                    includeRestBaseline = true,
                    velocityShiftPx = velocityShiftPx,
                )
            }
        }
}
