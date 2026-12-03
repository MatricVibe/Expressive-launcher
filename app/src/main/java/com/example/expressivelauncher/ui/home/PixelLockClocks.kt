package com.example.expressivelauncher.ui.home

import android.content.Context
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.expressivelauncher.R
import kotlin.math.roundToInt

/**
 * Три фирменных стиля часов экрана блокировки Google Pixel (Android 15/16 M3 Expressive):
 * 1. [pixelCleanClockPaths] — чистые округлые 2-строчные цифры на настоящем вариативном шрифте Nunito (20 / 28).
 * 2. [pixelBlockClockPaths] — массивные скульптурные геометрические цифры в шахматном двухцветии (15 / 43).
 * 3. [pixelSerifClockPaths] — высокие узкие журнальные цифры на настоящем вариативном шрифте Fraunces Soft/Wonk (19 / 36).
 */

internal data class PixelClockPaths(
    val primary: Path,
    val secondary: Path? = null,
)

private object PixelClockFonts {
    @Volatile
    private var rounded: Typeface? = null

    @Volatile
    private var serif: Typeface? = null

    fun rounded(context: Context): Typeface = rounded ?: synchronized(this) {
        rounded ?: runCatching { ResourcesCompat.getFont(context, R.font.clock_pixel_rounded) }.getOrNull()
            ?.also { rounded = it } ?: Typeface.SANS_SERIF
    }

    fun serif(context: Context): Typeface = serif ?: synchronized(this) {
        serif ?: runCatching { ResourcesCompat.getFont(context, R.font.clock_pixel_serif) }.getOrNull()
            ?.also { serif = it } ?: Typeface.SERIF
    }
}

private fun buildFontStackedPaths(
    time: String,
    baseTypeface: Typeface,
    variationSettings: String?,
    textScaleX: Float,
    letterSpacingEm: Float,
    lineGapRatio: Float,
    widthFill: Float,
    canvasW: Float,
    canvasH: Float,
    widthSetting: Float,
    twoLine: Boolean,
): PixelClockPaths {
    val parts = time.split(':')
    val stacked = twoLine && parts.size == 2
    val lines = if (stacked) parts else listOf(time)

    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = 200f
        typeface = baseTypeface
        this.textScaleX = textScaleX
        letterSpacing = letterSpacingEm
        fontFeatureSettings = "'tnum'"
        if (Build.VERSION.SDK_INT >= 26 && variationSettings != null) {
            fontVariationSettings = variationSettings
        }
    }

    // Измеряем реальные чернильные границы каждой строки, чтобы выравнивать по центру до субпикселя
    val rawPaths = lines.map { line ->
        val p = Path()
        paint.getTextPath(line, 0, line.length, 0f, 0f, p)
        val b = RectF()
        p.computeBounds(b, true)
        p to b
    }
    val refBounds = Rect()
    paint.getTextBounds("0248", 0, 4, refBounds)
    val unitLineH = refBounds.height().toFloat().coerceAtLeast(1f)
    val maxLineW = rawPaths.maxOf { it.second.width() }.coerceAtLeast(1f)
    val unitGap = if (stacked) unitLineH * lineGapRatio else 0f
    val totalUnitH = unitLineH * lines.size + unitGap * (lines.size - 1)

    val availW = canvasW * (widthFill * widthSetting).coerceIn(0.46f, 0.94f)
    val availH = canvasH * 0.94f
    val scale = minOf(availW / maxLineW, availH / totalUnitH)

    val out = Path().apply { fillType = Path.FillType.WINDING }
    val totalPxH = totalUnitH * scale
    var curY = (canvasH - totalPxH) * 0.5f

    rawPaths.forEach { (glyph, b) ->
        if (!b.isEmpty) {
            val scaledW = b.width() * scale
            val dx = (canvasW - scaledW) * 0.5f - b.left * scale
            val dy = curY - refBounds.top * scale
            glyph.transform(Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            })
            out.addPath(glyph)
        }
        curY += (unitLineH + unitGap) * scale
    }
    return PixelClockPaths(out)
}

// ============================================================================
// 1. PIXEL CLEAN ROUNDED (20 / 28 — Nunito Variable Font, Google Sans Clock feel)
// ============================================================================

internal fun pixelCleanClockPaths(
    context: Context,
    time: String,
    canvasW: Float,
    canvasH: Float,
    widthSetting: Float,
    thickness: Float,
    twoLine: Boolean,
): PixelClockPaths {
    // Оптически выверенный вес от 460 до 820 (по умолчанию ~610 — ровно как на референсе 20 / 28)
    val wght = (460f + (thickness.coerceIn(0.5f, 1.9f) - 0.5f) * 255f).roundToInt().coerceIn(440, 820)
    return buildFontStackedPaths(
        time = time,
        baseTypeface = PixelClockFonts.rounded(context),
        variationSettings = "'wght' $wght",
        textScaleX = 0.95f,
        letterSpacingEm = -0.025f,
        lineGapRatio = 0.08f,
        widthFill = 0.74f,
        canvasW = canvasW,
        canvasH = canvasH,
        widthSetting = widthSetting,
        twoLine = twoLine,
    )
}

// ============================================================================
// 2. PIXEL EXPRESSIVE BLOCK (15 / 43 — Ultra-Chunky Diagonal Two-Tone)
// ============================================================================

internal fun pixelBlockClockPaths(
    time: String,
    canvasW: Float,
    canvasH: Float,
    widthSetting: Float,
    twoLine: Boolean,
): PixelClockPaths {
    val parts = time.split(':')
    val stacked = twoLine && parts.size == 2
    val cellW = 100f
    val cellH = 108f
    val stepX = 95f
    val stepY = 113f

    if (!stacked) {
        val digits = time.filter { it.isDigit() || it == ':' }
        val totalW = digits.sumOf { (if (it == ':') 32 else 95) }.toFloat() + 6f
        val availW = canvasW * (0.86f * widthSetting).coerceIn(0.55f, 0.94f)
        val scale = minOf(availW / totalW, (canvasH * 0.92f) / cellH)
        val p1 = Path().apply { fillType = Path.FillType.EVEN_ODD }
        val p2 = Path().apply { fillType = Path.FillType.EVEN_ODD }
        var curX = (canvasW - totalW * scale) * 0.5f
        val topY = (canvasH - cellH * scale) * 0.5f
        var digitIdx = 0
        digits.forEach { ch ->
            if (ch == ':') {
                val dot = Path().apply {
                    addCircle(16f, 36f, 11f, Path.Direction.CW)
                    addCircle(16f, 74f, 11f, Path.Direction.CW)
                    transform(Matrix().apply { setScale(scale, scale); postTranslate(curX, topY) })
                }
                p1.addPath(dot)
                curX += 32f * scale
            } else {
                val d = ch.digitToIntOrNull()
                if (d != null) {
                    val g = buildPixelBlockGlyph(d).apply {
                        transform(Matrix().apply { setScale(scale, scale); postTranslate(curX, topY) })
                    }
                    if (digitIdx % 2 == 0) p1.addPath(g) else p2.addPath(g)
                    digitIdx++
                }
                curX += stepX * scale
            }
        }
        return PixelClockPaths(p1, p2)
    }

    val rows = listOf(parts[0], parts[1])
    val maxCols = rows.maxOf { it.length }.coerceAtLeast(2)
    val totalUnitsW = (maxCols - 1) * stepX + cellW
    val totalUnitsH = stepY + cellH
    val availW = canvasW * (0.80f * widthSetting).coerceIn(0.50f, 0.94f)
    val availH = canvasH * 0.94f
    val scale = minOf(availW / totalUnitsW, availH / totalUnitsH)

    // Шахматное диагональное двухцветие (как на референсе 15 / 43)
    val primary = Path().apply { fillType = Path.FillType.EVEN_ODD }
    val secondary = Path().apply { fillType = Path.FillType.EVEN_ODD }
    val startY = (canvasH - totalUnitsH * scale) * 0.5f

    rows.forEachIndexed { rowIdx, row ->
        val rowW = ((row.length - 1).coerceAtLeast(0) * stepX + cellW) * scale
        val startX = (canvasW - rowW) * 0.5f
        row.forEachIndexed { colIdx, ch ->
            val d = ch.digitToIntOrNull() ?: return@forEachIndexed
            val g = buildPixelBlockGlyph(d).apply {
                transform(Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(startX + colIdx * stepX * scale, startY + rowIdx * stepY * scale)
                })
            }
            val isPrimary = (rowIdx + colIdx) % 2 == 0
            if (isPrimary) primary.addPath(g) else secondary.addPath(g)
        }
    }
    return PixelClockPaths(primary, secondary)
}

private fun buildPixelBlockGlyph(digit: Int): Path = Path().apply {
    fillType = Path.FillType.EVEN_ODD
    when (digit) {
        0 -> {
            addRoundRect(RectF(4f, 3f, 96f, 105f), 44f, 44f, Path.Direction.CW)
            addRoundRect(RectF(37f, 34f, 63f, 74f), 13f, 13f, Path.Direction.CCW)
        }
        1 -> {
            moveTo(52f, 3f)
            lineTo(88f, 3f)
            lineTo(88f, 105f)
            lineTo(42f, 105f)
            lineTo(42f, 46f)
            lineTo(24f, 59f)
            lineTo(5f, 36f)
            close()
        }
        2 -> {
            moveTo(6f, 34f)
            cubicTo(12f, 12f, 30f, 3f, 52f, 3f)
            cubicTo(78f, 3f, 96f, 17f, 96f, 39f)
            cubicTo(96f, 55f, 86f, 66f, 62f, 76f)
            lineTo(96f, 76f)
            lineTo(96f, 105f)
            lineTo(6f, 105f)
            lineTo(6f, 80f)
            lineTo(48f, 52f)
            cubicTo(56f, 46f, 58f, 41f, 58f, 37f)
            cubicTo(58f, 31f, 54f, 28f, 47f, 28f)
            cubicTo(40f, 28f, 35f, 33f, 32f, 42f)
            close()
        }
        3 -> {
            moveTo(8f, 24f)
            cubicTo(16f, 8f, 34f, 2f, 54f, 2f)
            cubicTo(80f, 2f, 95f, 14f, 95f, 32f)
            cubicTo(95f, 43f, 88f, 51f, 76f, 54f)
            cubicTo(91f, 58f, 98f, 68f, 98f, 80f)
            cubicTo(98f, 97f, 80f, 107f, 52f, 107f)
            cubicTo(29f, 107f, 11f, 98f, 4f, 83f)
            lineTo(29f, 68f)
            cubicTo(35f, 77f, 42f, 80f, 50f, 80f)
            cubicTo(57f, 80f, 61f, 77f, 61f, 72f)
            cubicTo(61f, 66f, 55f, 63f, 43f, 63f)
            lineTo(35f, 63f)
            lineTo(35f, 44f)
            lineTo(43f, 44f)
            cubicTo(53f, 44f, 58f, 41f, 58f, 36f)
            cubicTo(58f, 31f, 54f, 28f, 48f, 28f)
            cubicTo(41f, 28f, 36f, 31f, 32f, 38f)
            close()
        }
        4 -> {
            moveTo(50f, 3f)
            lineTo(88f, 3f)
            lineTo(88f, 57f)
            lineTo(98f, 57f)
            lineTo(98f, 85f)
            lineTo(88f, 85f)
            lineTo(88f, 105f)
            lineTo(50f, 105f)
            lineTo(50f, 85f)
            lineTo(4f, 85f)
            lineTo(4f, 57f)
            close()
            moveTo(50f, 37f)
            lineTo(36f, 57f)
            lineTo(50f, 57f)
            close()
        }
        5 -> {
            moveTo(16f, 3f)
            lineTo(92f, 3f)
            lineTo(92f, 30f)
            lineTo(46f, 30f)
            lineTo(45f, 40f)
            cubicTo(50f, 38f, 55f, 37f, 61f, 37f)
            cubicTo(84f, 37f, 97f, 50f, 97f, 70f)
            cubicTo(97f, 93f, 78f, 107f, 50f, 107f)
            cubicTo(28f, 107f, 12f, 98f, 4f, 84f)
            lineTo(27f, 67f)
            cubicTo(33f, 76f, 41f, 80f, 50f, 80f)
            cubicTo(57f, 80f, 62f, 76f, 62f, 70f)
            cubicTo(62f, 64f, 57f, 60f, 49f, 60f)
            cubicTo(42f, 60f, 36f, 62f, 30f, 66f)
            lineTo(10f, 58f)
            close()
        }
        6 -> {
            moveTo(76f, 3f)
            lineTo(70f, 28f)
            cubicTo(55f, 28f, 45f, 33f, 41f, 42f)
            cubicTo(45f, 40f, 51f, 39f, 57f, 39f)
            cubicTo(81f, 39f, 96f, 53f, 96f, 73f)
            cubicTo(96f, 94f, 78f, 107f, 51f, 107f)
            cubicTo(22f, 107f, 5f, 91f, 5f, 63f)
            cubicTo(5f, 24f, 30f, 3f, 76f, 3f)
            close()
            addOval(RectF(39f, 61f, 63f, 85f), Path.Direction.CCW)
        }
        7 -> {
            moveTo(6f, 3f)
            lineTo(95f, 3f)
            lineTo(95f, 30f)
            lineTo(54f, 105f)
            lineTo(12f, 105f)
            lineTo(50f, 32f)
            lineTo(6f, 32f)
            close()
        }
        8 -> {
            val top = Path().apply { addOval(RectF(12f, 2f, 88f, 58f), Path.Direction.CW) }
            val bot = Path().apply { addOval(RectF(4f, 46f, 96f, 106f), Path.Direction.CW) }
            top.op(bot, Path.Op.UNION)
            val h1 = Path().apply { addOval(RectF(40f, 20f, 60f, 38f), Path.Direction.CW) }
            val h2 = Path().apply { addOval(RectF(38f, 65f, 62f, 87f), Path.Direction.CW) }
            top.op(h1, Path.Op.DIFFERENCE)
            top.op(h2, Path.Op.DIFFERENCE)
            addPath(top)
        }
        9 -> {
            val g6 = buildPixelBlockGlyph(6)
            g6.transform(Matrix().apply { setScale(-1f, -1f, 50f, 54f) })
            addPath(g6)
        }
    }
}

// ============================================================================
// 3. PIXEL EDITORIAL CONDENSED SERIF (19 / 36 — Fraunces Variable Font SOFT=100 WONK=1)
// ============================================================================

internal fun pixelSerifClockPaths(
    context: Context,
    time: String,
    canvasW: Float,
    canvasH: Float,
    widthSetting: Float,
    thickness: Float,
    twoLine: Boolean,
): PixelClockPaths {
    // Настоящая высокая журнальная антиква Fraunces (opsz=144, SOFT=100, WONK=1) с вытянутыми пропорциями 19 / 36
    val wght = (540f + (thickness.coerceIn(0.5f, 1.9f) - 0.5f) * 260f).roundToInt().coerceIn(480, 900)
    return buildFontStackedPaths(
        time = time,
        baseTypeface = PixelClockFonts.serif(context),
        variationSettings = "'wght' $wght, 'opsz' 144, 'SOFT' 100, 'WONK' 1",
        textScaleX = 0.66f,
        letterSpacingEm = -0.02f,
        lineGapRatio = 0.05f,
        widthFill = 0.68f,
        canvasW = canvasW,
        canvasH = canvasH,
        widthSetting = widthSetting,
        twoLine = twoLine,
    )
}
