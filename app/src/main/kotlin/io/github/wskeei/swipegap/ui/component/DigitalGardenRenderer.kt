package io.github.wskeei.swipegap.ui.component

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import io.github.wskeei.swipegap.util.AnnualReportPolicy
import io.github.wskeei.swipegap.util.DigitalGardenEngine.AnnualGardenScroll
import io.github.wskeei.swipegap.util.DigitalGardenEngine.BloomHue
import io.github.wskeei.swipegap.util.DigitalGardenEngine.ForestCanopyTree
import io.github.wskeei.swipegap.util.DigitalGardenEngine.ForestTier
import io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenBloom
import io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenStem
import io.github.wskeei.swipegap.util.DigitalGardenEngine.LightAtmosphere
import io.github.wskeei.swipegap.util.DigitalGardenEngine.MonthGardenScene
import io.github.wskeei.swipegap.util.DigitalGardenEngine.PlantSpecies
import io.github.wskeei.swipegap.util.DigitalGardenEngine.SeasonTone
import io.github.wskeei.swipegap.util.DigitalGardenEngine.SeasonalParticle
import io.github.wskeei.swipegap.util.DigitalGardenEngine.SeasonalParticleKind
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Unified Obsidian Botanical Herbarium 2.0 renderer.
 * Draws identically onto live Jetpack Compose canvases, the Android Live Wallpaper service,
 * the home screen widget bitmap, HD phone wallpapers (1440×3200), annual scrolls, and
 * Annual Digital Life Yearbook posters.
 */
object DigitalGardenRenderer {

    private data class AtmosphereColors(
        val skyTop: Int,
        val skyMid: Int,
        val ground: Int,
        val glow: Int,
        val hillFar: Int,
        val hillNear: Int,
        val forestSilhouette: Int,
        val stemPrimary: Int,
        val stemDeep: Int,
        val leafTint: Int,
        val accentGold: Int,
    )

    private fun paletteFor(
        atmosphere: LightAtmosphere,
        season: SeasonTone,
    ): AtmosphereColors {
        val base = when (atmosphere) {
            LightAtmosphere.DAWN_MIST -> AtmosphereColors(
                skyTop = 0xFF0A1418.toInt(),
                skyMid = 0xFF12282B.toInt(),
                ground = 0xFF080E10.toInt(),
                glow = 0x4E5EEAD4,
                hillFar = 0xFF0F2124.toInt(),
                hillNear = 0xFF0B181A.toInt(),
                forestSilhouette = 0xFF153433.toInt(),
                stemPrimary = 0xFF69E7C4.toInt(),
                stemDeep = 0xFF288B72.toInt(),
                leafTint = 0xAA7FF0CF.toInt(),
                accentGold = 0xFFFFD180.toInt(),
            )

            LightAtmosphere.DAY_CANOPY -> AtmosphereColors(
                skyTop = 0xFF0A1512.toInt(),
                skyMid = 0xFF142C24.toInt(),
                ground = 0xFF080D0B.toInt(),
                glow = 0x5068F0C4,
                hillFar = 0xFF10241D.toInt(),
                hillNear = 0xFF0B1A15.toInt(),
                forestSilhouette = 0xFF173A2C.toInt(),
                stemPrimary = 0xFF56E2B6.toInt(),
                stemDeep = 0xFF237D5E.toInt(),
                leafTint = 0xAA86F5D3.toInt(),
                accentGold = 0xFFFFD873.toInt(),
            )

            LightAtmosphere.DUSK_AMBER -> AtmosphereColors(
                skyTop = 0xFF150F15.toInt(),
                skyMid = 0xFF281B17.toInt(),
                ground = 0xFF0B0A0D.toInt(),
                glow = 0x52FF9B5E,
                hillFar = 0xFF1F1618.toInt(),
                hillNear = 0xFF141014.toInt(),
                forestSilhouette = 0xFF2B1F20.toInt(),
                stemPrimary = 0xFF5AD9B3.toInt(),
                stemDeep = 0xFF297861.toInt(),
                leafTint = 0xAA8BE4C7.toInt(),
                accentGold = 0xFFFFB266.toInt(),
            )

            LightAtmosphere.NIGHT_INDIGO -> AtmosphereColors(
                skyTop = 0xFF080B16.toInt(),
                skyMid = 0xFF111A2E.toInt(),
                ground = 0xFF07090F.toInt(),
                glow = 0x46818CF8,
                hillFar = 0xFF0E1626.toInt(),
                hillNear = 0xFF0A101D.toInt(),
                forestSilhouette = 0xFF132238.toInt(),
                stemPrimary = 0xFF50E4BC.toInt(),
                stemDeep = 0xFF216E5D.toInt(),
                leafTint = 0x997CEBD0.toInt(),
                accentGold = 0xFFE8D595.toInt(),
            )
        }
        return when (season) {
            SeasonTone.SPRING -> base.copy(
                leafTint = 0xAA8FF7D0.toInt(),
                accentGold = 0xFFFFB8CF.toInt(),
            )
            SeasonTone.SUMMER -> base.copy(
                stemPrimary = 0xFF4BE8B0.toInt(),
                leafTint = 0xB275F4C4.toInt(),
            )
            SeasonTone.AUTUMN -> base.copy(
                leafTint = 0xB4EBB874.toInt(),
                accentGold = 0xFFFFAA5C.toInt(),
            )
            SeasonTone.WINTER -> base.copy(
                stemPrimary = 0xFF7AD8E0.toInt(),
                leafTint = 0xA8B5E6EC.toInt(),
                accentGold = 0xFFD9F2FF.toInt(),
            )
        }
    }

    private fun bloomColor(hue: BloomHue): Pair<Int, Int> = when (hue) {
        BloomHue.MINT -> 0xFF6DF2CC.toInt() to 0xFFD9FFF3.toInt()
        BloomHue.CORAL -> 0xFFFF9671.toInt() to 0xFFFFDFD3.toInt()
        BloomHue.AMBER_GOLD -> 0xFFFFC966.toInt() to 0xFFFFF2CC.toInt()
        BloomHue.LAVENDER -> 0xFFB8A4FF.toInt() to 0xFFEDE8FF.toInt()
    }

    fun drawMonthScene(
        canvas: Canvas,
        width: Float,
        height: Float,
        scene: MonthGardenScene,
        selectedDay: Int? = null,
        showDayAxisMarkers: Boolean = false,
        footerTitle: String? = null,
        footerMeta: String? = null,
        phaseFraction: Float = 0f,
        isWallpaperLayout: Boolean = false,
    ) {
        if (width <= 1f || height <= 1f) return
        val pal = paletteFor(scene.atmosphere, scene.season)
        val groundY = height * when {
            isWallpaperLayout -> 0.86f
            footerTitle != null -> 0.84f
            else -> 0.90f
        }
        val sway = sin(phaseFraction * 2.0 * PI).toFloat()

        // 1. Deep Obsidian + Atmospheric Sky Gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height,
                intArrayOf(pal.skyTop, pal.skyMid, pal.ground),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        // 2. Soft Ambient Celestial Glow + Sun/Moon Celestial Disc
        val glowCenterX = when (scene.atmosphere) {
            LightAtmosphere.DAWN_MIST -> width * 0.24f
            LightAtmosphere.DAY_CANOPY -> width * 0.50f
            LightAtmosphere.DUSK_AMBER -> width * 0.78f
            LightAtmosphere.NIGHT_INDIGO -> width * 0.74f
        }
        val glowCenterY = height * (if (isWallpaperLayout) 0.30f else 0.24f)
        val glowRadius = maxOf(width, height) * 0.65f
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                glowCenterX, glowCenterY, glowRadius,
                intArrayOf(pal.glow, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width, height, glowPaint)

        drawCelestialBody(canvas, width, height, scene, pal, isWallpaperLayout)

        // 3. Subtle Botanical Herbarium Framing (omitted on full-bleed wallpapers)
        val inset = minOf(width, height) * 0.035f
        if (!isWallpaperLayout) {
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x1AFFFFFF
                style = Paint.Style.STROKE
                strokeWidth = (minOf(width, height) * 0.0025f).coerceAtLeast(1f)
            }
            canvas.drawRoundRect(
                RectF(inset, inset, width - inset, height - inset),
                inset * 0.6f,
                inset * 0.6f,
                framePaint,
            )
        }

        // 4. Night Veil Starlight (from sleep mode events)
        if (scene.nightStars.isNotEmpty() || scene.atmosphere == LightAtmosphere.NIGHT_INDIGO) {
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            scene.nightStars.forEachIndexed { idx, star ->
                val sx = star.xFraction * width
                val sy = star.yFraction * groundY
                val sr = (star.radiusFraction * minOf(width, height)).coerceAtLeast(1.4f)
                val twinkle = 0.82f + 0.18f * sin((phaseFraction * 2.0 * PI) + idx).toFloat()
                starPaint.color = Color.argb(
                    (star.alpha * twinkle * 255).toInt().coerceIn(40, 235),
                    232, 238, 255,
                )
                drawFourPointStar(canvas, sx, sy, sr * 1.9f, starPaint)
            }
        }

        // 5. Distinct Monthly Rolling Terrain Silhouettes
        drawTerrainHills(canvas, width, groundY, scene, pal)

        // 6. Long-Term Cumulative Forest Canopy Silhouettes (ForestTier)
        if (scene.forestTrees.isNotEmpty()) {
            drawForestCanopy(canvas, width, groundY, scene.forestTrees, scene.forestTier, pal, sway)
        }

        // 7. Horizon / Soil Line
        val horizonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                inset, groundY, width - inset, groundY,
                intArrayOf(Color.TRANSPARENT, 0x4550E4BC, Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            strokeWidth = (minOf(width, height) * 0.003f).coerceAtLeast(1.2f)
        }
        canvas.drawLine(inset * 1.4f, groundY, width - inset * 1.4f, groundY, horizonPaint)

        // 8. Selected Day Highlight Band (interactive inspection)
        if (selectedDay != null) {
            val daysInMonth = scene.yearMonth.lengthOfMonth().coerceAtLeast(28)
            val dayX = (0.08f + ((selectedDay - 1).toFloat() / (daysInMonth - 1).coerceAtLeast(1)) * 0.84f) * width
            val bandW = (width * 0.84f / daysInMonth).coerceAtLeast(16f)
            val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    dayX, inset, dayX, groundY,
                    intArrayOf(Color.TRANSPARENT, 0x2650E4BC, 0x3350E4BC),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(dayX - bandW / 2f, inset * 1.2f, dayX + bandW / 2f, groundY, bandPaint)
        }

        // 9. Ground Moss & Firefly Dew Motes (from resisted requests)
        val dewPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (mote in scene.dewMotes) {
            val mx = mote.xFraction * width + if (!mote.isMossCluster) sway * width * 0.005f else 0f
            val my = if (mote.isMossCluster) {
                groundY - (1f - mote.yFraction) * height * 0.08f
            } else {
                mote.yFraction * groundY
            }
            val mr = (mote.radiusFraction * minOf(width, height)).coerceAtLeast(2f)
            val isHighlighted = selectedDay == null || selectedDay == mote.dayOfMonth
            val alphaScale = if (isHighlighted) 1f else 0.30f
            if (mote.isMossCluster) {
                dewPaint.color = Color.argb((mote.alpha * alphaScale * 210).toInt().coerceIn(20, 220), 80, 228, 188)
                canvas.drawCircle(mx, my, mr, dewPaint)
                canvas.drawCircle(mx - mr * 0.9f, my + mr * 0.3f, mr * 0.72f, dewPaint)
                canvas.drawCircle(mx + mr * 0.85f, my + mr * 0.35f, mr * 0.65f, dewPaint)
            } else {
                dewPaint.color = Color.argb((mote.alpha * alphaScale * 95).toInt().coerceIn(10, 110), 140, 248, 220)
                canvas.drawCircle(mx, my, mr * 2.4f, dewPaint)
                dewPaint.color = Color.argb((mote.alpha * alphaScale * 245).toInt().coerceIn(30, 245), 220, 255, 245)
                canvas.drawCircle(mx, my, mr * 0.85f, dewPaint)
            }
        }

        // 10. Focus Plants (5 species shaped by focus category)
        for (stem in scene.stems) {
            val isHighlighted = selectedDay == null || selectedDay == stem.dayOfMonth
            drawSpeciesPlant(
                canvas = canvas,
                width = width,
                groundY = groundY,
                stem = stem,
                pal = pal,
                alphaScale = if (isHighlighted) 1f else 0.28f,
                sway = sway,
            )
        }

        // 11. Early-Exit Blooms (from saved time / early exits)
        for (bloom in scene.blooms) {
            val isHighlighted = selectedDay == null || selectedDay == bloom.dayOfMonth
            drawBloom(canvas, width, groundY, bloom, alphaScale = if (isHighlighted) 1f else 0.28f, sway = sway)
        }

        // 12. Seasonal Atmospheric Drift Particles (petals, fireflies, autumn leaves, snow)
        drawSeasonalParticles(canvas, width, groundY, scene.seasonalParticles, pal, phaseFraction)

        // 13. Subtle Calm Seed Marker when Empty
        if (scene.isEmpty) {
            val cx = width * 0.5f
            val seedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x6650E4BC
                style = Paint.Style.STROKE
                strokeWidth = (minOf(width, height) * 0.004f).coerceAtLeast(1.5f)
                strokeCap = Paint.Cap.ROUND
            }
            val sproutH = height * 0.09f
            canvas.drawLine(cx, groundY, cx, groundY - sproutH, seedPaint)
            val leafPath = Path().apply {
                moveTo(cx, groundY - sproutH * 0.65f)
                quadTo(cx + sproutH * 0.42f, groundY - sproutH * 0.95f, cx + sproutH * 0.55f, groundY - sproutH * 0.55f)
                quadTo(cx + sproutH * 0.25f, groundY - sproutH * 0.45f, cx, groundY - sproutH * 0.65f)
            }
            canvas.drawPath(leafPath, seedPaint)
        }

        // 14. Subtle Day Axis Ticks (interactive canvas)
        if (showDayAxisMarkers) {
            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x5598A8A2
                textSize = (minOf(width, height) * 0.026f).coerceIn(18f, 30f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.MONOSPACE
            }
            val daysInMonth = scene.yearMonth.lengthOfMonth()
            for (d in listOf(1, 10, 20, daysInMonth)) {
                val tx = (0.08f + ((d - 1).toFloat() / (daysInMonth - 1).coerceAtLeast(1)) * 0.84f) * width
                canvas.drawText(d.toString(), tx, groundY + tickPaint.textSize * 1.45f, tickPaint)
            }
        }

        // 15. Optional Minimal Herbarium Footer (for exported PNG posters)
        if (footerTitle != null) {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFEFF5F2.toInt()
                textSize = width * 0.036f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF96A6A0.toInt()
                textSize = width * 0.022f
                typeface = Typeface.MONOSPACE
            }
            val baseX = inset * 1.8f
            val baseY = height * 0.905f
            canvas.drawText(footerTitle, baseX, baseY, titlePaint)
            if (!footerMeta.isNullOrBlank()) {
                canvas.drawText(footerMeta, baseX, baseY + width * 0.035f, metaPaint)
            }
            val sealX = width - inset * 2.4f
            val sealY = height * 0.91f
            val sealR = width * 0.022f
            val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xAA50E4BC.toInt()
                style = Paint.Style.STROKE
                strokeWidth = (width * 0.003f).coerceAtLeast(1.5f)
            }
            canvas.drawCircle(sealX, sealY, sealR, sealPaint)
            canvas.drawCircle(sealX, sealY, sealR * 0.35f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF50E4BC.toInt() })
        }
    }

    private fun drawCelestialBody(
        canvas: Canvas,
        width: Float,
        height: Float,
        scene: MonthGardenScene,
        pal: AtmosphereColors,
        isWallpaperLayout: Boolean,
    ) {
        val topOffset = if (isWallpaperLayout) 0.25f else 0.16f
        val r = minOf(width, height) * 0.032f
        when (scene.atmosphere) {
            LightAtmosphere.NIGHT_INDIGO -> {
                val moonX = width * 0.82f
                val moonY = height * topOffset
                val moonAlpha = if (scene.totalSleepCount > 0) {
                    (scene.nightVeilIntensity * 210).toInt().coerceIn(80, 215)
                } else {
                    135
                }
                val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(moonAlpha, 245, 240, 214)
                }
                canvas.drawCircle(moonX, moonY, r, moonPaint)
                val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.skyTop }
                canvas.drawCircle(moonX + r * 0.36f, moonY - r * 0.14f, r * 0.84f, cutPaint)
            }

            LightAtmosphere.DAWN_MIST -> {
                val sunX = width * 0.22f
                val sunY = height * (topOffset + 0.08f)
                val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x33FFD180
                }
                canvas.drawCircle(sunX, sunY, r * 2.1f, halo)
                val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xAAFFE4B5.toInt()
                }
                canvas.drawCircle(sunX, sunY, r * 0.72f, disc)
            }

            LightAtmosphere.DAY_CANOPY -> {
                val sunX = width * 0.50f
                val sunY = height * topOffset
                val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        sunX, sunY, r * 4.2f,
                        intArrayOf(0x389CF5D5, Color.TRANSPARENT),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawCircle(sunX, sunY, r * 4.2f, rayPaint)
            }

            LightAtmosphere.DUSK_AMBER -> {
                val sunX = width * 0.78f
                val sunY = height * (topOffset + 0.09f)
                val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x36FF9B5E }
                canvas.drawCircle(sunX, sunY, r * 2.4f, halo)
                val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xBBFFC088.toInt() }
                canvas.drawCircle(sunX, sunY, r * 0.85f, disc)
            }
        }
    }

    private fun drawTerrainHills(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        scene: MonthGardenScene,
        pal: AtmosphereColors,
    ) {
        val amp = groundY * scene.terrain.amplitudeFraction
        val farPath = Path().apply {
            moveTo(0f, groundY)
            lineTo(0f, groundY - amp * 0.65f)
            quadTo(
                width * scene.terrain.crestOffsetX,
                groundY - amp * 2.2f,
                width,
                groundY - amp * 0.55f,
            )
            lineTo(width, groundY)
            close()
        }
        canvas.drawPath(farPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.hillFar })

        val nearCrestX = (1f - scene.terrain.crestOffsetX + scene.terrain.terraceShift).coerceIn(0.18f, 0.82f)
        val nearPath = Path().apply {
            moveTo(0f, groundY)
            lineTo(0f, groundY - amp * 0.35f)
            quadTo(
                width * nearCrestX,
                groundY - amp * 1.35f,
                width,
                groundY - amp * 0.30f,
            )
            lineTo(width, groundY)
            close()
        }
        canvas.drawPath(nearPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.hillNear })
    }

    private fun drawForestCanopy(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        trees: List<ForestCanopyTree>,
        tier: ForestTier,
        pal: AtmosphereColors,
        sway: Float,
    ) {
        // Subtle volumetric canopy light shafts for Woodland & Ancient Forest
        if (tier == ForestTier.WOODLAND || tier == ForestTier.ANCIENT_FOREST) {
            val rayCount = if (tier == ForestTier.ANCIENT_FOREST) 3 else 2
            val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0 until rayCount) {
                val startX = width * (0.20f + i * 0.28f)
                val rayW = width * 0.10f
                val path = Path().apply {
                    moveTo(startX, 0f)
                    lineTo(startX + rayW, 0f)
                    lineTo(startX + rayW * 2.0f, groundY)
                    lineTo(startX + rayW * 0.4f, groundY)
                    close()
                }
                rayPaint.shader = LinearGradient(
                    startX, 0f, startX + rayW, groundY,
                    intArrayOf(0x1650E4BC, Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawPath(path, rayPaint)
            }
        }

        val treePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (tree in trees.sortedBy { it.depthLayer }) {
            val bx = tree.xFraction * width
            val h = tree.heightFraction * groundY
            val w = tree.widthFraction * width
            val topX = bx + sway * w * (if (tree.depthLayer == 0) 0.08f else 0.15f)
            val topY = groundY - h
            treePaint.color = applyAlpha(pal.forestSilhouette, tree.alpha)

            val silhouette = Path().apply {
                moveTo(topX, topY)
                // Layered evergreen conifer silhouette
                lineTo(bx + w * 0.42f, topY + h * 0.34f)
                lineTo(bx + w * 0.22f, topY + h * 0.32f)
                lineTo(bx + w * 0.65f, topY + h * 0.66f)
                lineTo(bx + w * 0.34f, topY + h * 0.64f)
                lineTo(bx + w * 0.82f, groundY)
                lineTo(bx - w * 0.82f, groundY)
                lineTo(bx - w * 0.34f, topY + h * 0.64f)
                lineTo(bx - w * 0.65f, topY + h * 0.66f)
                lineTo(bx - w * 0.22f, topY + h * 0.32f)
                lineTo(bx - w * 0.42f, topY + h * 0.34f)
                close()
            }
            canvas.drawPath(silhouette, treePaint)
        }
    }

    private fun drawSpeciesPlant(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        stem: GardenStem,
        pal: AtmosphereColors,
        alphaScale: Float,
        sway: Float,
    ) {
        when (stem.species) {
            PlantSpecies.CEDAR_PINE -> drawCedarPine(canvas, width, groundY, stem, pal, alphaScale, sway)
            PlantSpecies.BAMBOO_CULM -> drawBambooCulm(canvas, width, groundY, stem, pal, alphaScale, sway)
            PlantSpecies.GINKGO_FERN -> drawGinkgoFern(canvas, width, groundY, stem, pal, alphaScale, sway)
            PlantSpecies.LOTUS_ORCHID -> drawLotusOrchid(canvas, width, groundY, stem, pal, alphaScale, sway)
            PlantSpecies.EVERGREEN_STEM -> drawEvergreenStem(canvas, width, groundY, stem, pal, alphaScale, sway)
        }
    }

    private fun drawEvergreenStem(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        stem: GardenStem,
        pal: AtmosphereColors,
        alphaScale: Float,
        sway: Float,
    ) {
        val baseX = stem.xFraction * width
        val stemH = stem.heightFraction * groundY
        val leanPx = stem.leanFraction * width + sway * width * 0.006f
        val tipX = baseX + leanPx
        val tipY = (groundY - stemH).coerceAtLeast(groundY * 0.14f)
        val ctrlX = baseX + leanPx * 0.45f
        val ctrlY = groundY - stemH * 0.55f

        val strokeW = (width * 0.0045f * stem.thicknessFactor).coerceIn(1.5f, 7f)
        val stemColor = if (stem.isDeepFocus) pal.stemPrimary else pal.stemDeep
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(stemColor, alphaScale * 0.92f)
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(Path().apply { moveTo(baseX, groundY); quadTo(ctrlX, ctrlY, tipX, tipY) }, stemPaint)

        val leafFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(pal.leafTint, alphaScale * 0.72f)
            style = Paint.Style.FILL
        }
        val leafStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(pal.stemPrimary, alphaScale * 0.85f)
            style = Paint.Style.STROKE
            strokeWidth = (strokeW * 0.45f).coerceAtLeast(1f)
        }
        for (leaf in stem.leaves) {
            val t = leaf.progress
            val inv = 1f - t
            val px = inv * inv * baseX + 2f * inv * t * ctrlX + t * t * tipX
            val py = inv * inv * groundY + 2f * inv * t * ctrlY + t * t * tipY
            val leafLen = leaf.lengthFraction * minOf(width, groundY)
            val rad = (leaf.angleDeg * leaf.side - 90f) * (PI / 180.0)
            val lx = px + cos(rad).toFloat() * leafLen
            val ly = py + sin(rad).toFloat() * leafLen
            val perpRad = rad + PI / 2.0
            val swell = leafLen * 0.34f
            val midX = (px + lx) * 0.5f
            val midY = (py + ly) * 0.5f
            val lp = Path().apply {
                moveTo(px, py)
                quadTo(midX + cos(perpRad).toFloat() * swell, midY + sin(perpRad).toFloat() * swell, lx, ly)
                quadTo(midX - cos(perpRad).toFloat() * swell, midY - sin(perpRad).toFloat() * swell, px, py)
                close()
            }
            canvas.drawPath(lp, leafFill)
            canvas.drawPath(lp, leafStroke)
        }
    }

    private fun drawCedarPine(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        stem: GardenStem,
        pal: AtmosphereColors,
        alphaScale: Float,
        sway: Float,
    ) {
        val baseX = stem.xFraction * width
        val stemH = stem.heightFraction * groundY * 1.06f
        val tipX = baseX + stem.leanFraction * width * 0.5f + sway * width * 0.004f
        val tipY = (groundY - stemH).coerceAtLeast(groundY * 0.12f)
        val strokeW = (width * 0.0052f * stem.thicknessFactor).coerceIn(1.8f, 8f)

        val trunkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(pal.stemDeep, alphaScale * 0.94f)
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(baseX, groundY, tipX, tipY, trunkPaint)

        val boughFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(pal.stemPrimary, alphaScale * 0.56f)
            style = Paint.Style.FILL
        }
        val boughEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(pal.leafTint, alphaScale * 0.85f)
            style = Paint.Style.STROKE
            strokeWidth = (strokeW * 0.38f).coerceAtLeast(1f)
        }
        val tiers = (stem.leaves.size.coerceIn(3, 6))
        for (i in 0 until tiers) {
            val frac = 0.18f + (i.toFloat() / tiers) * 0.72f
            val y = tipY + stemH * frac
            val cx = tipX + (baseX - tipX) * frac
            val spread = minOf(width, groundY) * (0.024f + frac * 0.055f)
            val tierH = stemH * (0.17f / (1f + i * 0.1f))
            val p = Path().apply {
                moveTo(cx, y - tierH)
                lineTo(cx + spread, y + tierH * 0.35f)
                quadTo(cx, y + tierH * 0.10f, cx - spread, y + tierH * 0.35f)
                close()
            }
            canvas.drawPath(p, boughFill)
            canvas.drawPath(p, boughEdge)
        }
    }

    private fun drawBambooCulm(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        stem: GardenStem,
        pal: AtmosphereColors,
        alphaScale: Float,
        sway: Float,
    ) {
        val baseX = stem.xFraction * width
        val stemH = stem.heightFraction * groundY * 1.04f
        val leanPx = stem.leanFraction * width * 0.65f + sway * width * 0.006f
        val tipX = baseX + leanPx
        val tipY = (groundY - stemH).coerceAtLeast(groundY * 0.12f)
        val strokeW = (width * 0.0050f * stem.thicknessFactor).coerceIn(1.8f, 7.5f)
        val culmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFF68E8B8.toInt(), alphaScale * 0.90f)
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }
        val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFFD6FFF0.toInt(), alphaScale * 0.85f)
            strokeWidth = (strokeW * 0.6f).coerceAtLeast(1.2f)
        }
        val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(pal.leafTint, alphaScale * 0.80f)
            style = Paint.Style.FILL
        }

        val segments = 5
        var prevX = baseX
        var prevY = groundY
        for (i in 1..segments) {
            val t = i.toFloat() / segments
            val nx = baseX + leanPx * (t * t)
            val ny = groundY - stemH * t
            canvas.drawLine(prevX, prevY, nx, ny, culmPaint)
            if (i < segments) {
                canvas.drawLine(nx - strokeW * 0.9f, ny, nx + strokeW * 0.9f, ny, nodePaint)
                val side = if (i % 2 == 0) 1f else -1f
                val len = minOf(width, groundY) * 0.048f
                val blade = Path().apply {
                    moveTo(nx, ny)
                    quadTo(nx + side * len * 0.55f, ny - len * 0.35f, nx + side * len, ny - len * 0.12f)
                    quadTo(nx + side * len * 0.45f, ny + len * 0.08f, nx, ny)
                    close()
                }
                canvas.drawPath(blade, leafPaint)
            }
            prevX = nx
            prevY = ny
        }
    }

    private fun drawGinkgoFern(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        stem: GardenStem,
        pal: AtmosphereColors,
        alphaScale: Float,
        sway: Float,
    ) {
        val baseX = stem.xFraction * width
        val stemH = stem.heightFraction * groundY
        val leanPx = stem.leanFraction * width * 1.1f + sway * width * 0.007f
        val tipX = baseX + leanPx
        val tipY = (groundY - stemH).coerceAtLeast(groundY * 0.15f)
        val ctrlX = baseX + leanPx * 0.35f
        val ctrlY = groundY - stemH * 0.60f
        val strokeW = (width * 0.0040f * stem.thicknessFactor).coerceIn(1.4f, 6f)

        val stalkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(pal.accentGold, alphaScale * 0.85f)
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(Path().apply { moveTo(baseX, groundY); quadTo(ctrlX, ctrlY, tipX, tipY) }, stalkPaint)

        val fanFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(pal.accentGold, alphaScale * 0.62f)
            style = Paint.Style.FILL
        }
        val fanStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFFFFF3D1.toInt(), alphaScale * 0.78f)
            style = Paint.Style.STROKE
            strokeWidth = (strokeW * 0.4f).coerceAtLeast(0.9f)
        }
        for (leaf in stem.leaves.take(5)) {
            val t = leaf.progress
            val inv = 1f - t
            val px = inv * inv * baseX + 2f * inv * t * ctrlX + t * t * tipX
            val py = inv * inv * groundY + 2f * inv * t * ctrlY + t * t * tipY
            val r = leaf.lengthFraction * minOf(width, groundY) * 0.95f
            val baseAngle = (leaf.angleDeg * leaf.side - 90f) * (PI / 180.0)
            val leftAng = baseAngle - 0.52
            val rightAng = baseAngle + 0.52
            val fan = Path().apply {
                moveTo(px, py)
                lineTo(px + cos(leftAng).toFloat() * r, py + sin(leftAng).toFloat() * r)
                quadTo(
                    px + cos(baseAngle).toFloat() * r * 1.18f,
                    py + sin(baseAngle).toFloat() * r * 1.18f,
                    px + cos(rightAng).toFloat() * r,
                    py + sin(rightAng).toFloat() * r,
                )
                close()
            }
            canvas.drawPath(fan, fanFill)
            canvas.drawPath(fan, fanStroke)
        }
    }

    private fun drawLotusOrchid(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        stem: GardenStem,
        pal: AtmosphereColors,
        alphaScale: Float,
        sway: Float,
    ) {
        val baseX = stem.xFraction * width
        val stemH = stem.heightFraction * groundY * 0.92f
        val leanPx = stem.leanFraction * width * 1.2f + sway * width * 0.008f
        val tipX = baseX + leanPx
        val tipY = (groundY - stemH).coerceAtLeast(groundY * 0.18f)
        val ctrlX = baseX + leanPx * 0.25f
        val ctrlY = groundY - stemH * 0.58f
        val strokeW = (width * 0.0038f * stem.thicknessFactor).coerceIn(1.3f, 5.5f)

        val reedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFF9F8CFF.toInt(), alphaScale * 0.82f)
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(Path().apply { moveTo(baseX, groundY); quadTo(ctrlX, ctrlY, tipX, tipY) }, reedPaint)

        // Luminous lotus/orchid crown bud
        val budR = (minOf(width, groundY) * 0.024f * stem.thicknessFactor).coerceIn(5f, 22f)
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFFB8A4FF.toInt(), alphaScale * 0.26f)
        }
        canvas.drawCircle(tipX, tipY, budR * 1.6f, haloPaint)

        val budFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFFCBB8FF.toInt(), alphaScale * 0.85f)
            style = Paint.Style.FILL
        }
        val budPath = Path().apply {
            moveTo(tipX, tipY - budR * 1.25f)
            quadTo(tipX + budR * 0.95f, tipY - budR * 0.25f, tipX, tipY + budR * 0.45f)
            quadTo(tipX - budR * 0.95f, tipY - budR * 0.25f, tipX, tipY - budR * 1.25f)
            close()
        }
        canvas.drawPath(budPath, budFill)
        canvas.drawCircle(tipX, tipY - budR * 0.25f, budR * 0.24f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFFF4EEFF.toInt(), alphaScale * 0.96f)
        })
    }

    private fun drawBloom(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        bloom: GardenBloom,
        alphaScale: Float,
        sway: Float,
    ) {
        val cx = bloom.xFraction * width + sway * width * 0.004f
        val cy = bloom.yFraction * groundY
        val r = (bloom.radiusFraction * minOf(width, groundY)).coerceAtLeast(5f)
        val (outerColor, coreColor) = bloomColor(bloom.hue)

        val stalkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFF42A88B.toInt(), alphaScale * 0.45f)
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.12f).coerceAtLeast(1f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy + r * 0.4f, bloom.xFraction * width, groundY, stalkPaint)

        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(outerColor, alphaScale * 0.20f)
        }
        canvas.drawCircle(cx, cy, r * 1.65f, haloPaint)

        val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(outerColor, alphaScale * 0.80f)
            style = Paint.Style.FILL
        }
        val petalStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(coreColor, alphaScale * 0.70f)
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.08f).coerceAtLeast(0.8f)
        }
        for (i in 0 until bloom.petalCount) {
            val angle = (bloom.rotationDeg + i * (360f / bloom.petalCount)) * (PI / 180.0)
            val tipX = cx + cos(angle).toFloat() * r
            val tipY = cy + sin(angle).toFloat() * r
            val perp = angle + PI / 2.0
            val w = r * 0.38f
            val midX = cx + cos(angle).toFloat() * (r * 0.55f)
            val midY = cy + sin(angle).toFloat() * (r * 0.55f)
            val petal = Path().apply {
                moveTo(cx, cy)
                quadTo(midX + cos(perp).toFloat() * w, midY + sin(perp).toFloat() * w, tipX, tipY)
                quadTo(midX - cos(perp).toFloat() * w, midY - sin(perp).toFloat() * w, cx, cy)
                close()
            }
            canvas.drawPath(petal, petalPaint)
            canvas.drawPath(petal, petalStroke)
        }

        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(coreColor, alphaScale * 0.96f)
        }
        canvas.drawCircle(cx, cy, r * 0.24f, corePaint)
    }

    private fun drawSeasonalParticles(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        particles: List<SeasonalParticle>,
        pal: AtmosphereColors,
        phaseFraction: Float,
    ) {
        if (particles.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        particles.forEachIndexed { idx, p ->
            val driftX = sin((phaseFraction * 2.0 * PI) + idx * 0.9).toFloat() * width * 0.016f
            val driftY = ((p.yFraction + phaseFraction * 0.15f) % 0.88f) * groundY
            val px = (p.xFraction * width + driftX).coerceIn(4f, width - 4f)
            val py = driftY.coerceIn(6f, groundY - 8f)
            val size = (p.sizeFraction * minOf(width, groundY)).coerceAtLeast(2.2f)
            when (p.kind) {
                SeasonalParticleKind.SPRING_PETAL -> {
                    paint.color = applyAlpha(0xFFFFC1D8.toInt(), p.alpha)
                    canvas.save()
                    canvas.translate(px, py)
                    canvas.rotate(p.rotationDeg + phaseFraction * 60f)
                    canvas.drawOval(RectF(-size, -size * 0.55f, size, size * 0.55f), paint)
                    canvas.restore()
                }

                SeasonalParticleKind.SUMMER_FIREFLY -> {
                    val pulse = 0.65f + 0.35f * sin((phaseFraction * 4.0 * PI) + idx).toFloat()
                    paint.color = applyAlpha(0xFF9BFCE0.toInt(), p.alpha * 0.35f * pulse)
                    canvas.drawCircle(px, py, size * 2.2f, paint)
                    paint.color = applyAlpha(0xFFE6FFF5.toInt(), p.alpha * pulse)
                    canvas.drawCircle(px, py, size * 0.7f, paint)
                }

                SeasonalParticleKind.AUTUMN_LEAF -> {
                    paint.color = applyAlpha(pal.accentGold, p.alpha)
                    canvas.save()
                    canvas.translate(px, py)
                    canvas.rotate(p.rotationDeg + phaseFraction * 90f)
                    val leaf = Path().apply {
                        moveTo(-size, 0f)
                        quadTo(0f, -size * 0.75f, size, 0f)
                        quadTo(0f, size * 0.75f, -size, 0f)
                        close()
                    }
                    canvas.drawPath(leaf, paint)
                    canvas.restore()
                }

                SeasonalParticleKind.WINTER_SNOW -> {
                    paint.color = applyAlpha(0xFFE3F5FF.toInt(), p.alpha)
                    canvas.drawCircle(px, py, size * 0.72f, paint)
                }
            }
        }
    }

    private fun drawFourPointStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - radius)
            quadTo(cx, cy, cx + radius, cy)
            quadTo(cx, cy, cx, cy + radius)
            quadTo(cx, cy, cx - radius, cy)
            quadTo(cx, cy, cx, cy - radius)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun applyAlpha(color: Int, factor: Float): Int {
        val baseAlpha = Color.alpha(color)
        val outAlpha = (baseAlpha * factor).toInt().coerceIn(0, 255)
        return Color.argb(outAlpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun renderMonthBitmap(
        scene: MonthGardenScene,
        widthPx: Int = 1080,
        heightPx: Int = 1440,
        footerTitle: String? = null,
        footerMeta: String? = null,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawMonthScene(
            canvas = canvas,
            width = widthPx.toFloat(),
            height = heightPx.toFloat(),
            scene = scene,
            selectedDay = null,
            showDayAxisMarkers = false,
            footerTitle = footerTitle,
            footerMeta = footerMeta,
        )
        return bitmap
    }

    /** Renders a crisp borderless 9:20 HD phone wallpaper (1440×3200) with clean clock headroom. */
    fun renderHdWallpaperBitmap(
        scene: MonthGardenScene,
        widthPx: Int = 1440,
        heightPx: Int = 3200,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawMonthScene(
            canvas = canvas,
            width = widthPx.toFloat(),
            height = heightPx.toFloat(),
            scene = scene,
            selectedDay = null,
            showDayAxisMarkers = false,
            footerTitle = null,
            footerMeta = null,
            phaseFraction = 0f,
            isWallpaperLayout = true,
        )
        return bitmap
    }

    fun renderAnnualScrollBitmap(
        scroll: AnnualGardenScroll,
        headerTitle: String,
        headerMeta: String,
        monthLabelProvider: (Int) -> String,
        widthPx: Int = 1080,
        panelHeightPx: Int = 280,
    ): Bitmap {
        val headerH = 220
        val footerH = 120
        val totalH = headerH + panelHeightPx * 12 + footerH
        val bitmap = Bitmap.createBitmap(widthPx, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF090A0C.toInt())

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF2F7F5.toInt()
            textSize = 46f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A6A0.toInt()
            textSize = 24f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(headerTitle, 56f, 102f, titlePaint)
        canvas.drawText(headerMeta, 56f, 154f, metaPaint)

        val monthLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCF2F7F5.toInt()
            textSize = 24f
            typeface = Typeface.MONOSPACE
        }

        scroll.months.forEachIndexed { idx, monthScene ->
            val top = (headerH + idx * panelHeightPx).toFloat()
            canvas.save()
            canvas.translate(0f, top)
            canvas.clipRect(0f, 0f, widthPx.toFloat(), panelHeightPx.toFloat())
            drawMonthScene(
                canvas = canvas,
                width = widthPx.toFloat(),
                height = panelHeightPx.toFloat(),
                scene = monthScene,
                selectedDay = null,
                showDayAxisMarkers = false,
            )
            canvas.drawText(monthLabelProvider(monthScene.yearMonth.monthValue), 48f, 52f, monthLabelPaint)
            canvas.restore()
        }

        val colophonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7D8F89.toInt()
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("SwipeGap · ${scroll.year}", widthPx / 2f, totalH - 48f, colophonPaint)
        return bitmap
    }

    /** Renders a high-resolution local editorial poster for the 7.5 Annual Digital Life Yearbook. */
    fun renderAnnualYearbookPoster(
        report: AnnualReportPolicy.AnnualReportSnapshot,
        title: String,
        subtitle: String,
        statLines: List<Pair<String, String>>,
        includeGarden: Boolean = true,
        widthPx: Int = 1440,
        heightPx: Int = if (includeGarden) 2560 else 1120,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, heightPx.toFloat(),
                intArrayOf(0xFF090D16.toInt(), 0xFF0E1B24.toInt(), 0xFF080A0D.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), bg)

        val margin = 84f
        val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF50E4BC.toInt()
            textSize = 30f
            typeface = Typeface.MONOSPACE
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF4F8F6.toInt()
            textSize = 68f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA2B3AD.toInt()
            textSize = 30f
        }
        canvas.drawText("SWIPEGAP · ${report.year} YEARBOOK", margin, 130f, kickerPaint)
        canvas.drawText(title, margin, 224f, titlePaint)
        canvas.drawText(subtitle, margin, 278f, subtitlePaint)

        // Stat cards grid (2 columns)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1AFFFFFF }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3050E4BC
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF9CB0A9.toInt()
            textSize = 26f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF4F8F6.toInt()
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val colGap = 32f
        val colW = (widthPx - margin * 2f - colGap) / 2f
        val cardH = 168f
        var y = 340f
        statLines.take(6).forEachIndexed { idx, (label, value) ->
            val col = idx % 2
            val row = idx / 2
            val left = margin + col * (colW + colGap)
            val top = y + row * (cardH + 26f)
            val rect = RectF(left, top, left + colW, top + cardH)
            canvas.drawRoundRect(rect, 28f, 28f, cardPaint)
            canvas.drawRoundRect(rect, 28f, 28f, cardBorder)
            canvas.drawText(label, left + 34f, top + 64f, labelPaint)
            canvas.drawText(value, left + 34f, top + 126f, valuePaint)
        }

        // Embedded 12-month Digital Garden tapestry strip (4x3 grid)
        if (includeGarden) {
            val gardenTop = 980f
            val gardenSectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF50E4BC.toInt()
                textSize = 32f
                typeface = Typeface.MONOSPACE
            }
            canvas.drawText("DIGITAL GARDEN · 12 MONTHS", margin, gardenTop, gardenSectionPaint)

            val tileGap = 18f
            val cols = 3
            val tileW = (widthPx - margin * 2f - tileGap * (cols - 1)) / cols
            val tileH = 310f
            val monthTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xDDF4F8F6.toInt()
                textSize = 24f
                typeface = Typeface.MONOSPACE
            }
            report.annualGarden.months.forEachIndexed { idx, scene ->
                val r = idx / cols
                val c = idx % cols
                val left = margin + c * (tileW + tileGap)
                val top = gardenTop + 36f + r * (tileH + tileGap)
                canvas.save()
                val clipPath = Path().apply {
                    addRoundRect(RectF(left, top, left + tileW, top + tileH), 22f, 22f, Path.Direction.CW)
                }
                canvas.clipPath(clipPath)
                canvas.translate(left, top)
                drawMonthScene(
                    canvas = canvas,
                    width = tileW,
                    height = tileH,
                    scene = scene,
                    selectedDay = null,
                    showDayAxisMarkers = false,
                )
                canvas.drawText("%02d".format(scene.yearMonth.monthValue), 22f, 40f, monthTagPaint)
                canvas.restore()
            }
        }

        // Footer colophon
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF839690.toInt()
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(
            "Generated 100% locally on device · SwipeGap ${report.year}",
            widthPx / 2f,
            heightPx - 64f,
            footerPaint,
        )
        return bitmap
    }

    fun exportBitmapToCachePng(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
    ): File {
        val dir = File(context.cacheDir, "digital_garden_exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG export failed" }
        }
        return file
    }
}
