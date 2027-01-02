package io.github.wskeei.swipegap.ui.style

import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy.DropletRenderTier
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy.DropletRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DropletOpticalPolicyTest {

    @Test
    fun allDropletRolePresetsSatisfyZeroBlurSingleTapPositiveJacobianInvariants() {
        for (role in DropletRole.entries) {
            for (isDark in listOf(false, true)) {
                val p = LiquidGlassPolicy.resolveDropletPreset(role, isDark)
                assertEquals("$role/$isDark must have zero pre-blur", 0f, p.blurRadiusDp, 0f)
                assertEquals("$role/$isDark default dispersion must be 0 for 1-tap budget", 0f, p.dispersionPx, 0f)
                assertTrue("$role/$isDark sampleScale out of bounds: ${p.sampleScale}", p.sampleScale in 0.75f..1.0f)
                assertTrue("$role/$isDark centerMagnification out of bounds: ${p.centerMagnification}", p.centerMagnification in 1.03f..1.07f)
                assertTrue("$role/$isDark rimBandRatio out of bounds: ${p.rimBandRatio}", p.rimBandRatio in 0.15f..0.24f)
                val maxSafeOffset = 0.5f / p.centerMagnification
                assertTrue(
                    "$role/$isDark rimOffsetRatio (${p.rimOffsetRatio}) must stay strictly below Jacobian foldover limit ($maxSafeOffset)",
                    p.rimOffsetRatio in 0.30f..0.44f && p.rimOffsetRatio < maxSafeOffset,
                )
                assertTrue(
                    "$role/$isDark activeVeilAlpha (${p.activeVeilAlpha}) must clear below restVeilAlpha (${p.restVeilAlpha})",
                    p.activeVeilAlpha < p.restVeilAlpha,
                )
                assertTrue(
                    "$role/$isDark active primary crescent must exceed rest",
                    p.primaryCrescentActive > p.primaryCrescentRest,
                )
                assertTrue(
                    "$role/$isDark active meniscus shadow must exceed rest",
                    p.meniscusShadowActive > p.meniscusShadowRest,
                )
                assertTrue(
                    "$role/$isDark crescent exponents must taper highlights sharply",
                    p.primaryCrescentExponent >= 4.5f && p.secondaryCrescentExponent >= 6.0f,
                )
            }
        }
    }

    @Test
    fun dropletRenderTierDegradesCleanlyAcrossSdkAccessibilityAndPowerSave() {
        assertEquals(
            DropletRenderTier.AgslDropletLens,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 35,
                reduceTransparency = false,
                powerSaveMode = false,
                hasLocalSource = true,
            ),
        )
        assertEquals(
            DropletRenderTier.AgslDropletLens,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 33,
                reduceTransparency = false,
                powerSaveMode = false,
                hasLocalSource = true,
            ),
        )
        assertEquals(
            DropletRenderTier.ClippedMagnifierFallback,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 32,
                reduceTransparency = false,
                powerSaveMode = false,
                hasLocalSource = true,
            ),
        )
        assertEquals(
            DropletRenderTier.ClippedMagnifierFallback,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 31,
                reduceTransparency = false,
                powerSaveMode = false,
                hasLocalSource = true,
            ),
        )
        assertEquals(
            DropletRenderTier.AnalyticalDropletFallback,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 30,
                reduceTransparency = false,
                powerSaveMode = false,
                hasLocalSource = true,
            ),
        )
        assertEquals(
            DropletRenderTier.AnalyticalDropletFallback,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 35,
                reduceTransparency = false,
                powerSaveMode = true,
                hasLocalSource = true,
            ),
        )
        assertEquals(
            DropletRenderTier.AnalyticalDropletFallback,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 35,
                reduceTransparency = false,
                powerSaveMode = false,
                hasLocalSource = false,
            ),
        )
        // Reduce Transparency always overrides to OpaqueAccessible
        assertEquals(
            DropletRenderTier.OpaqueAccessible,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 35,
                reduceTransparency = true,
                powerSaveMode = false,
                hasLocalSource = true,
            ),
        )
        assertEquals(
            DropletRenderTier.OpaqueAccessible,
            LiquidGlassPolicy.resolveDropletRenderTier(
                sdkInt = 26,
                reduceTransparency = true,
                powerSaveMode = true,
                hasLocalSource = false,
            ),
        )
    }

    @Test
    fun unavailableRuntimeShaderRetainsCapturedSiblingReplay() {
        val tier = DropletRenderTier.AgslDropletLens
        assertEquals(tier, LiquidGlassPolicy.resolveDropletDrawTier(tier, true, true))
        assertEquals(DropletRenderTier.ClippedMagnifierFallback,
            LiquidGlassPolicy.resolveDropletDrawTier(tier, true, false))
        assertEquals(DropletRenderTier.AnalyticalDropletFallback,
            LiquidGlassPolicy.resolveDropletDrawTier(tier, false, false))
        assertEquals(DropletRenderTier.OpaqueAccessible,
            LiquidGlassPolicy.resolveDropletDrawTier(DropletRenderTier.OpaqueAccessible, true, false))
    }

    @Test
    fun existingTabBarOpticalPresetRemainsUntouchedForContractCompatibility() {
        val tabLight = LiquidGlassPolicy.resolveOpticalPreset(LiquidGlassPolicy.OpticalSurfaceRole.TabBar, isDark = false)
        assertTrue(tabLight.blurRadiusDp in 20f..24f)
        assertTrue(tabLight.downsampleScale <= 0.5f)
    }
}
