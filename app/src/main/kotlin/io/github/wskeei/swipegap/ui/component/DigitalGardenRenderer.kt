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
import io.github.wskeei.swipegap.util.DigitalGardenEngine.AnnualGardenScroll
import io.github.wskeei.swipegap.util.DigitalGardenEngine.BloomHue
import io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenBloom
import io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenStem
import io.github.wskeei.swipegap.util.DigitalGardenEngine.LightAtmosphere
import io.github.wskeei.swipegap.util.DigitalGardenEngine.MonthGardenScene
import io.github.wskeei.swipegap.util.DigitalGardenEngine.SeasonTone
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Unified Obsidian Botanical Herbarium renderer.
 * Draws identically onto live Jetpack Compose canvases (via nativeCanvas),
 * offscreen high-res PNG posters (monthly & annual scroll), and the home screen widget bitmap.
 */
object DigitalGardenRenderer {

    private data class AtmosphereColors(
        val skyTop: Int,
        val skyMid: Int,
        val ground: Int,
        val glow: Int,
        val stemPrimary: Int,
        val stemDeep: Int,
        val leafTint: Int,
    )

    private fun paletteFor(
        atmosphere: LightAtmosphere,
        season: SeasonTone,
    ): AtmosphereColors {
        val base = when (atmosphere) {
            LightAtmosphere.DAWN_MIST -> AtmosphereColors(
                skyTop = 0xFF0A1416.toInt(),
                skyMid = 0xFF102424.toInt(),
                ground = 0xFF090E0F.toInt(),
                glow = 0x4450E4BC,
                stemPrimary = 0xFF69E7C4.toInt(),
                stemDeep = 0xFF288B72.toInt(),
                leafTint = 0xAA7FF0CF.toInt(),
            )

            LightAtmosphere.DAY_CANOPY -> AtmosphereColors(
                skyTop = 0xFF0A1311.toInt(),
                skyMid = 0xFF12261F.toInt(),
                ground = 0xFF090D0B.toInt(),
                glow = 0x4468F0C4,
                stemPrimary = 0xFF56E2B6.toInt(),
                stemDeep = 0xFF237D5E.toInt(),
                leafTint = 0xAA86F5D3.toInt(),
            )

            LightAtmosphere.DUSK_AMBER -> AtmosphereColors(
                skyTop = 0xFF140F12.toInt(),
                skyMid = 0xFF231915.toInt(),
                ground = 0xFF0B0A0C.toInt(),
                glow = 0x44FF9B5E,
                stemPrimary = 0xFF5AD9B3.toInt(),
                stemDeep = 0xFF297861.toInt(),
                leafTint = 0xAA8BE4C7.toInt(),
            )

            LightAtmosphere.NIGHT_INDIGO -> AtmosphereColors(
                skyTop = 0xFF090B14.toInt(),
                skyMid = 0xFF111829.toInt(),
                ground = 0xFF080A0F.toInt(),
                glow = 0x40818CF8,
                stemPrimary = 0xFF50E4BC.toInt(),
                stemDeep = 0xFF216E5D.toInt(),
                leafTint = 0x997CEBD0.toInt(),
            )
        }
        return when (season) {
            SeasonTone.AUTUMN -> base.copy(leafTint = 0xAAE8B87D.toInt())
            SeasonTone.WINTER -> base.copy(leafTint = 0x99A5D8DD.toInt())
            else -> base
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
    ) {
        if (width <= 1f || height <= 1f) return
        val pal = paletteFor(scene.atmosphere, scene.season)
        val groundY = height * (if (footerTitle != null) 0.84f else 0.90f)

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

        // 2. Soft Ambient Celestial Glow
        val glowCenterX = when (scene.atmosphere) {
            LightAtmosphere.DAWN_MIST -> width * 0.24f
            LightAtmosphere.DAY_CANOPY -> width * 0.50f
            LightAtmosphere.DUSK_AMBER -> width * 0.78f
            LightAtmosphere.NIGHT_INDIGO -> width * 0.72f
        }
        val glowCenterY = height * 0.24f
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

        // 3. Subtle Botanical Herbarium Grid Framing
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1AFFFFFF
            style = Paint.Style.STROKE
            strokeWidth = (minOf(width, height) * 0.0025f).coerceAtLeast(1f)
        }
        val inset = minOf(width, height) * 0.035f
        canvas.drawRoundRect(
            RectF(inset, inset, width - inset, height - inset),
            inset * 0.6f,
            inset * 0.6f,
            framePaint,
        )

        // 4. Night Veil Crescent & Starlight (from sleep mode events)
        if (scene.nightStars.isNotEmpty() || scene.atmosphere == LightAtmosphere.NIGHT_INDIGO) {
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (star in scene.nightStars) {
                val sx = star.xFraction * width
                val sy = star.yFraction * groundY
                val sr = (star.radiusFraction * minOf(width, height)).coerceAtLeast(1.4f)
                starPaint.color = Color.argb((star.alpha * 255).toInt().coerceIn(40, 230), 232, 238, 255)
                drawFourPointStar(canvas, sx, sy, sr * 1.9f, starPaint)
            }
            if (scene.totalSleepCount > 0) {
                val moonX = width * 0.82f
                val moonY = height * 0.16f
                val moonR = minOf(width, height) * 0.032f
                val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((scene.nightVeilIntensity * 190).toInt().coerceIn(60, 200), 245, 240, 214)
                }
                canvas.drawCircle(moonX, moonY, moonR, moonPaint)
                val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.skyTop }
                canvas.drawCircle(moonX + moonR * 0.36f, moonY - moonR * 0.14f, moonR * 0.84f, cutPaint)
            }
        }

        // 5. Horizon / Soil Line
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

        // 6. Selected Day Highlight Band (interactive inspection)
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

        // 7. Ground Moss & Firefly Dew Motes (from resisted requests)
        val dewPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (mote in scene.dewMotes) {
            val mx = mote.xFraction * width
            val my = if (mote.isMossCluster) {
                groundY - (1f - mote.yFraction) * height * 0.08f
            } else {
                mote.yFraction * groundY
            }
            val mr = (mote.radiusFraction * minOf(width, height)).coerceAtLeast(2f)
            val isHighlighted = selectedDay == null || selectedDay == mote.dayOfMonth
            val alphaScale = if (isHighlighted) 1f else 0.32f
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

        // 8. Focus Stems & Leaves (from completed/started focus sessions)
        for (stem in scene.stems) {
            val isHighlighted = selectedDay == null || selectedDay == stem.dayOfMonth
            drawStem(canvas, width, groundY, stem, pal, alphaScale = if (isHighlighted) 1f else 0.30f)
        }

        // 9. Early-Exit Blooms (from saved time / early exits)
        for (bloom in scene.blooms) {
            val isHighlighted = selectedDay == null || selectedDay == bloom.dayOfMonth
            drawBloom(canvas, width, groundY, bloom, alphaScale = if (isHighlighted) 1f else 0.30f)
        }

        // 10. Subtle Calm Seed Marker when Empty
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

        // 11. Subtle Day Axis Ticks (interactive canvas)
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

        // 12. Optional Minimal Herbarium Footer (for exported PNG posters)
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
            // Minimal geometric botanical seal on bottom right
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

    private fun drawStem(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        stem: GardenStem,
        pal: AtmosphereColors,
        alphaScale: Float,
    ) {
        val baseX = stem.xFraction * width
        val stemH = stem.heightFraction * groundY
        val tipX = baseX + stem.leanFraction * width
        val tipY = (groundY - stemH).coerceAtLeast(groundY * 0.14f)
        val ctrlX = baseX + stem.leanFraction * width * 0.45f
        val ctrlY = groundY - stemH * 0.55f

        val strokeW = (width * 0.0045f * stem.thicknessFactor).coerceIn(1.5f, 7f)
        val stemColor = if (stem.isDeepFocus) pal.stemPrimary else pal.stemDeep
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(stemColor, alphaScale * 0.92f)
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
        }

        val path = Path().apply {
            moveTo(baseX, groundY)
            quadTo(ctrlX, ctrlY, tipX, tipY)
        }
        canvas.drawPath(path, stemPaint)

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
                quadTo(
                    midX + cos(perpRad).toFloat() * swell,
                    midY + sin(perpRad).toFloat() * swell,
                    lx,
                    ly,
                )
                quadTo(
                    midX - cos(perpRad).toFloat() * swell,
                    midY - sin(perpRad).toFloat() * swell,
                    px,
                    py,
                )
                close()
            }
            canvas.drawPath(lp, leafFill)
            canvas.drawPath(lp, leafStroke)
        }
    }

    private fun drawBloom(
        canvas: Canvas,
        width: Float,
        groundY: Float,
        bloom: GardenBloom,
        alphaScale: Float,
    ) {
        val cx = bloom.xFraction * width
        val cy = bloom.yFraction * groundY
        val r = (bloom.radiusFraction * minOf(width, groundY)).coerceAtLeast(5f)
        val (outerColor, coreColor) = bloomColor(bloom.hue)

        // Thin stalk connecting bloom gracefully down toward the foliage zone
        val stalkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(0xFF42A88B.toInt(), alphaScale * 0.45f)
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.12f).coerceAtLeast(1f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cy + r * 0.4f, cx, groundY, stalkPaint)

        // Soft halo behind bloom
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(outerColor, alphaScale * 0.20f)
        }
        canvas.drawCircle(cx, cy, r * 1.65f, haloPaint)

        // Layered botanical petals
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

        // Luminous pollen center
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(coreColor, alphaScale * 0.96f)
        }
        canvas.drawCircle(cx, cy, r * 0.24f, corePaint)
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

        // Top scroll header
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

        // Subtle footer colophon
        val colophonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7D8F89.toInt()
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("SwipeGap · ${scroll.year}", widthPx / 2f, totalH - 48f, colophonPaint)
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
