package io.github.wskeei.swipegap.ui.style

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure domain policy encoding Apple's official Liquid Glass HIG rules:
 * 1. Functional layer separation (Liquid Glass for navigation/controls, not content cells)
 * 2. No glass-on-glass stacking (nested controls inside glass downgrade to tonal fills)
 * 3. Accessibility compliance (Reduce Transparency, Reduce Motion, >= 4.5:1 WCAG AA contrast)
 */
object LiquidGlassPolicy {

    const val MinAccessibleTextContrast = 4.5
    const val PressedGelScale = 0.975f
    const val RestScale = 1f

    /** Bound the scroll-edge paint to the height actually measured by the parent window. */
    fun topBarPaintHeight(measured: Float, inset: Float, offset: Float): Float =
        (measured + offset).coerceIn(inset.coerceIn(0f, measured), measured)

    enum class GlassVariant {
        /** Primary floating navigation bars, tab bars, sheets, and alerts. */
        Regular,

        /** High-clarity floating chrome over dense or colorful backdrops. */
        Clear,

        /** Semantic accent glass for primary actions such as active pills or FABs. */
        Tinted,
    }

    enum class OpticalSurfaceRole {
        TabBar,
        TopBarChrome,
        ScrollEdge,
        ModalSurface,
    }

    enum class OpticalBlurTier {
        /** Android 13+ (API 33+): offscreen backdrop + hardware blur + AGSL vibrancy/refraction. */
        AgslRefractionBackdrop,

        /** Android 12/12L (API 31-32): offscreen backdrop + RenderEffect blur + saturation matrix. */
        RenderEffectBackdrop,

        /** Android 8-11 (API 26-30) or power-save / no backdrop source: layered analytical glass. */
        StaticLayeredGlass,

        /** Reduce Transparency enabled: opaque high-contrast accessible surface. */
        OpaqueAccessible,
    }

    data class OpticalPreset(
        val blurRadiusDp: Float,
        val saturationBoost: Float,
        val refractionBandDp: Float,
        val dispersionPx: Float,
        val backdropTintAlpha: Float,
        val downsampleScale: Float,
    )

    sealed interface EffectiveGlassMode {
        data class LiquidGlass(val variant: GlassVariant) : EffectiveGlassMode
        data object NestedOnGlass : EffectiveGlassMode
        data object OpaqueAccessible : EffectiveGlassMode
    }

    data class AccessibilityState(
        val reduceTransparency: Boolean = false,
        val reduceMotion: Boolean = false,
        val powerSaveMode: Boolean = false,
    )

    fun resolveEffectiveGlassMode(
        requested: GlassVariant,
        isInsideGlassContainer: Boolean,
        reduceTransparency: Boolean,
    ): EffectiveGlassMode = when {
        reduceTransparency -> EffectiveGlassMode.OpaqueAccessible
        isInsideGlassContainer -> EffectiveGlassMode.NestedOnGlass
        else -> EffectiveGlassMode.LiquidGlass(requested)
    }

    fun resolveOpticalBlurTier(
        sdkInt: Int,
        reduceTransparency: Boolean,
        powerSaveMode: Boolean,
        isInsideGlassContainer: Boolean,
        hasBackdropSource: Boolean,
    ): OpticalBlurTier = when {
        reduceTransparency -> OpticalBlurTier.OpaqueAccessible
        isInsideGlassContainer || powerSaveMode || !hasBackdropSource -> OpticalBlurTier.StaticLayeredGlass
        sdkInt >= 33 -> OpticalBlurTier.AgslRefractionBackdrop
        sdkInt >= 31 -> OpticalBlurTier.RenderEffectBackdrop
        else -> OpticalBlurTier.StaticLayeredGlass
    }

    fun resolveOpticalPreset(
        role: OpticalSurfaceRole,
        isDark: Boolean,
    ): OpticalPreset = when (role) {
        OpticalSurfaceRole.TabBar -> OpticalPreset(
            blurRadiusDp = 22f,
            saturationBoost = if (isDark) 1.50f else 1.65f,
            refractionBandDp = 10f,
            dispersionPx = 1.15f,
            backdropTintAlpha = if (isDark) 0.54f else 0.62f,
            downsampleScale = 0.4f,
        )

        OpticalSurfaceRole.TopBarChrome -> OpticalPreset(
            blurRadiusDp = 18f,
            saturationBoost = if (isDark) 1.45f else 1.55f,
            refractionBandDp = 8f,
            dispersionPx = 0.95f,
            backdropTintAlpha = if (isDark) 0.52f else 0.60f,
            downsampleScale = 0.375f,
        )

        OpticalSurfaceRole.ScrollEdge -> OpticalPreset(
            blurRadiusDp = 18f,
            saturationBoost = if (isDark) 1.18f else 1.22f,
            refractionBandDp = 0f,
            dispersionPx = 0f,
            backdropTintAlpha = if (isDark) 0.42f else 0.48f,
            // 18dp Gaussian suppresses high frequencies; keep content/labels at native resolution.
            downsampleScale = 0.375f,
        )

        OpticalSurfaceRole.ModalSurface -> OpticalPreset(
            blurRadiusDp = 26f,
            saturationBoost = if (isDark) 1.35f else 1.45f,
            refractionBandDp = 6f,
            dispersionPx = 0.8f,
            backdropTintAlpha = if (isDark) 0.72f else 0.78f,
            downsampleScale = 0.45f,
        )
    }

    /**
     * Dynamically adapts glass veil opacity based on local backdrop luminance so foreground
     * ink maintains >= 4.5:1 WCAG contrast even when bright charts or dark cards scroll behind it.
     */
    fun resolveAdaptiveTintAlpha(
        baseAlpha: Float,
        backdropLuminance: Float,
        isDark: Boolean,
    ): Float {
        val clampedLum = backdropLuminance.coerceIn(0f, 1f)
        val boost = if (isDark) {
            // Bright backdrop behind dark glass -> raise veil opacity to preserve light ink contrast
            clampedLum * 0.24f
        } else {
            // Dark backdrop behind light glass -> raise veil opacity to preserve dark ink contrast
            (1f - clampedLum) * 0.22f
        }
        return (baseAlpha + boost).coerceIn(0.35f, 0.92f)
    }

    /**
     * Resolves Android 12+ cross-window blur-behind radius for OverlayServices.
     * Always returns 0 when unsupported, disabled by OEM, in Reduce Transparency, or in Power Save.
     */
    fun resolveWindowBlurBehindRadiusPx(
        density: Float,
        isCrossWindowBlurEnabled: Boolean,
        reduceTransparency: Boolean,
        powerSaveMode: Boolean,
        sdkInt: Int,
    ): Int {
        if (sdkInt < 31 || !isCrossWindowBlurEnabled || reduceTransparency || powerSaveMode) {
            return 0
        }
        val scaled = (16f * density).toInt()
        return scaled.coerceIn(24, 48)
    }

    fun shouldEnableTiltHighlight(
        reduceMotion: Boolean,
        reduceTransparency: Boolean,
        powerSaveMode: Boolean,
    ): Boolean = !reduceMotion && !reduceTransparency && !powerSaveMode

    fun resolveReduceMotion(
        userReduceMotion: Boolean,
        systemAnimatorDurationScale: Float,
    ): Boolean = userReduceMotion || systemAnimatorDurationScale <= 0f

    fun pressScaleTarget(
        pressed: Boolean,
        reduceMotion: Boolean,
    ): Float = if (pressed && !reduceMotion) PressedGelScale else RestScale

    /**
     * Computes WCAG 2.1 contrast ratio between two opaque ARGB colors.
     * Used to verify Apple HIG >= 4.5:1 readability across light and dark glass surfaces.
     */
    fun contrastRatio(foregroundArgb: Int, backgroundArgb: Int): Double {
        val l1 = relativeLuminance(foregroundArgb)
        val l2 = relativeLuminance(backgroundArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Composites a translucent foreground ARGB color over an opaque background ARGB color.
     */
    fun compositeOver(foregroundArgb: Int, backgroundArgb: Int): Int {
        val alpha = ((foregroundArgb ushr 24) and 0xFF) / 255.0
        val invAlpha = 1.0 - alpha
        val fr = (foregroundArgb ushr 16) and 0xFF
        val fg = (foregroundArgb ushr 8) and 0xFF
        val fb = foregroundArgb and 0xFF
        val br = (backgroundArgb ushr 16) and 0xFF
        val bg = (backgroundArgb ushr 8) and 0xFF
        val bb = backgroundArgb and 0xFF
        val r = (fr * alpha + br * invAlpha).toInt().coerceIn(0, 255)
        val g = (fg * alpha + bg * invAlpha).toInt().coerceIn(0, 255)
        val b = (fb * alpha + bb * invAlpha).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun relativeLuminance(argb: Int): Double {
        val r = linearizeChannel((argb ushr 16) and 0xFF)
        val g = linearizeChannel((argb ushr 8) and 0xFF)
        val b = linearizeChannel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearizeChannel(channel: Int): Double {
        val normalized = channel / 255.0
        return if (normalized <= 0.04045) {
            normalized / 12.92
        } else {
            ((normalized + 0.055) / 1.055).pow(2.4)
        }
    }

    enum class DropletRole {
        BottomBarDroplet,
        SegmentedDroplet,
        SwitchThumbDroplet,
        FloatingChromeDroplet,
    }

    enum class DropletRenderTier {
        AgslDropletLens,
        ClippedMagnifierFallback,
        AnalyticalDropletFallback,
        OpaqueAccessible,
    }

    data class DropletOpticalPreset(
        val sampleScale: Float,
        val centerMagnification: Float,
        val rimBandRatio: Float,
        val rimOffsetRatio: Float,
        val saturationBoost: Float,
        val dispersionPx: Float,
        val restVeilAlpha: Float,
        val activeVeilAlpha: Float,
        val shaderBaseVeilAlpha: Float,
        val primaryWashRestAlpha: Float,
        val primaryWashActiveAlpha: Float,
        val primaryCrescentRest: Float,
        val primaryCrescentActive: Float,
        val secondaryCrescentRest: Float,
        val secondaryCrescentActive: Float,
        val meniscusShadowRest: Float,
        val meniscusShadowActive: Float,
        val primaryCrescentExponent: Float,
        val secondaryCrescentExponent: Float,
        val outerRimWidthDp: Float,
        val meniscusShadowWidthDp: Float,
    ) {
        val blurRadiusDp: Float get() = 0f

        init {
            require(rimOffsetRatio >= 0f && rimOffsetRatio < 0.5f / centerMagnification)
        }
    }


    fun resolveDropletRenderTier(
        sdkInt: Int,
        reduceTransparency: Boolean,
        powerSaveMode: Boolean,
        hasLocalSource: Boolean,
    ): DropletRenderTier = when {
        reduceTransparency -> DropletRenderTier.OpaqueAccessible
        powerSaveMode || !hasLocalSource || sdkInt < 31 -> DropletRenderTier.AnalyticalDropletFallback
        sdkInt < 33 -> DropletRenderTier.ClippedMagnifierFallback
        else -> DropletRenderTier.AgslDropletLens
    }

    /** A runtime shader can fail to compile even on a supported Android version.
     * Keep live sibling ink visible by falling back to the exact clipped replay path. */
    fun resolveDropletDrawTier(
        requested: DropletRenderTier,
        sourceCaptured: Boolean,
        shaderReady: Boolean,
    ): DropletRenderTier = when {
        requested == DropletRenderTier.OpaqueAccessible -> requested
        !sourceCaptured -> DropletRenderTier.AnalyticalDropletFallback
        requested == DropletRenderTier.AgslDropletLens && !shaderReady ->
            DropletRenderTier.ClippedMagnifierFallback
        else -> requested
    }

    fun resolveDropletPreset(role: DropletRole, isDark: Boolean): DropletOpticalPreset = when (role) {
        DropletRole.BottomBarDroplet -> DropletOpticalPreset(
            sampleScale = 1f,
            centerMagnification = 1.055f,
            rimBandRatio = 0.21f,
            rimOffsetRatio = 0.38f,
            saturationBoost = if (isDark) 1.14f else 1.16f,
            dispersionPx = 0f,
            restVeilAlpha = if (isDark) 0.66f else 0.84f,
            activeVeilAlpha = if (isDark) 0.10f else 0.12f,
            shaderBaseVeilAlpha = if (isDark) 0.03f else 0.04f,
            primaryWashRestAlpha = if (isDark) 0.10f else 0.06f,
            primaryWashActiveAlpha = if (isDark) 0.05f else 0.03f,
            primaryCrescentRest = if (isDark) 0.42f else 0.58f,
            primaryCrescentActive = if (isDark) 0.74f else 0.90f,
            secondaryCrescentRest = if (isDark) 0.18f else 0.22f,
            secondaryCrescentActive = if (isDark) 0.36f else 0.42f,
            meniscusShadowRest = if (isDark) 0.22f else 0.11f,
            meniscusShadowActive = if (isDark) 0.32f else 0.17f,
            primaryCrescentExponent = 5.5f,
            secondaryCrescentExponent = 7f,
            outerRimWidthDp = 1.55f,
            meniscusShadowWidthDp = 3.8f,
        )
        DropletRole.SegmentedDroplet -> DropletOpticalPreset(
            sampleScale = 1f,
            centerMagnification = 1.048f,
            rimBandRatio = 0.20f,
            rimOffsetRatio = 0.36f,
            saturationBoost = if (isDark) 1.10f else 1.12f,
            dispersionPx = 0f,
            restVeilAlpha = if (isDark) 0.72f else 0.86f,
            activeVeilAlpha = if (isDark) 0.12f else 0.14f,
            shaderBaseVeilAlpha = if (isDark) 0.03f else 0.04f,
            primaryWashRestAlpha = if (isDark) 0.04f else 0f,
            primaryWashActiveAlpha = if (isDark) 0.04f else 0.02f,
            primaryCrescentRest = if (isDark) 0.38f else 0.54f,
            primaryCrescentActive = if (isDark) 0.68f else 0.84f,
            secondaryCrescentRest = if (isDark) 0.16f else 0.20f,
            secondaryCrescentActive = if (isDark) 0.32f else 0.38f,
            meniscusShadowRest = if (isDark) 0.20f else 0.10f,
            meniscusShadowActive = if (isDark) 0.28f else 0.15f,
            primaryCrescentExponent = 5.5f,
            secondaryCrescentExponent = 7f,
            outerRimWidthDp = 1.35f,
            meniscusShadowWidthDp = 3.2f,
        )
        DropletRole.SwitchThumbDroplet -> DropletOpticalPreset(
            sampleScale = 1f,
            centerMagnification = 1.060f,
            rimBandRatio = 0.22f,
            rimOffsetRatio = 0.40f,
            saturationBoost = if (isDark) 1.18f else 1.22f,
            dispersionPx = 0f,
            restVeilAlpha = if (isDark) 0.92f else 0.94f,
            activeVeilAlpha = if (isDark) 0.08f else 0.10f,
            shaderBaseVeilAlpha = if (isDark) 0.03f else 0.04f,
            primaryWashRestAlpha = 0f,
            primaryWashActiveAlpha = 0f,
            primaryCrescentRest = if (isDark) 0.48f else 0.64f,
            primaryCrescentActive = if (isDark) 0.78f else 0.92f,
            secondaryCrescentRest = if (isDark) 0.20f else 0.26f,
            secondaryCrescentActive = if (isDark) 0.38f else 0.46f,
            meniscusShadowRest = if (isDark) 0.24f else 0.13f,
            meniscusShadowActive = if (isDark) 0.34f else 0.19f,
            primaryCrescentExponent = 4.8f,
            secondaryCrescentExponent = 6.5f,
            outerRimWidthDp = 1.25f,
            meniscusShadowWidthDp = 2.8f,
        )
        DropletRole.FloatingChromeDroplet -> DropletOpticalPreset(
            sampleScale = 0.75f,
            centerMagnification = 1.042f,
            rimBandRatio = 0.18f,
            rimOffsetRatio = 0.34f,
            saturationBoost = if (isDark) 1.18f else 1.24f,
            dispersionPx = 0f,
            restVeilAlpha = if (isDark) 0.48f else 0.56f,
            activeVeilAlpha = if (isDark) 0.16f else 0.18f,
            shaderBaseVeilAlpha = if (isDark) 0.04f else 0.05f,
            primaryWashRestAlpha = 0f,
            primaryWashActiveAlpha = 0f,
            primaryCrescentRest = if (isDark) 0.38f else 0.52f,
            primaryCrescentActive = if (isDark) 0.68f else 0.82f,
            secondaryCrescentRest = if (isDark) 0.16f else 0.20f,
            secondaryCrescentActive = if (isDark) 0.30f else 0.36f,
            meniscusShadowRest = if (isDark) 0.20f else 0.09f,
            meniscusShadowActive = if (isDark) 0.28f else 0.14f,
            primaryCrescentExponent = 5f,
            secondaryCrescentExponent = 6.8f,
            outerRimWidthDp = 1.45f,
            meniscusShadowWidthDp = 3.4f,
        )
    }
}
