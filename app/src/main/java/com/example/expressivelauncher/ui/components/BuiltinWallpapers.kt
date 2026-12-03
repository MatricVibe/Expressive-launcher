package com.example.expressivelauncher.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.StringRes
import com.example.expressivelauncher.R
import kotlin.math.roundToInt

/**
 * Встроенные обои лаунчера: мягкие студийные световые поля с многопроходным оптическим размытием
 * и тонким плёночным зерном (без грубых векторных фигур, белых обводок и бандинга).
 * Рендерятся в полноценный Bitmap — работают на рабочем столе, экране блокировки и в Liquid Glass.
 */
enum class BuiltinWallpaper(@param:StringRes val titleRes: Int) {
    LIQUID_AZURE(R.string.wallpaper_preset_azure),
    LIQUID_DUSK(R.string.wallpaper_preset_dusk),
    TITANIUM_SILK(R.string.wallpaper_preset_liquid_lock),
    LIQUID_SUNSET(R.string.wallpaper_preset_liquid_home),
    EXPRESSIVE_BLOOM(R.string.wallpaper_preset_expressive),
    OBSIDIAN_GLASS(R.string.wallpaper_preset_obsidian),
    ;

    fun render(width: Int = 1080, height: Int = 2400): Bitmap {
        val w = width.coerceAtLeast(120)
        val h = height.coerceAtLeast(180)
        // Рисуем мягкое оптическое поле в рабочем разрешении, размываем для бесшовных световых переходов,
        // затем масштабируем с линейной интерполяцией и добавляем деликатное плёночное зерно (убирает бандинг).
        val workW = minOf(w, 260)
        val workH = ((workW.toFloat() * h) / w).roundToInt().coerceIn(120, 560)
        val work = Bitmap.createBitmap(workW, workH, Bitmap.Config.ARGB_8888)
        val c = Canvas(work)
        val wf = workW.toFloat()
        val hf = workH.toFloat()
        when (this) {
            LIQUID_AZURE -> drawGlacialAzure(c, wf, hf)
            LIQUID_DUSK -> drawTwilightDusk(c, wf, hf)
            TITANIUM_SILK -> drawTitaniumStudio(c, wf, hf)
            LIQUID_SUNSET -> drawGoldenHorizon(c, wf, hf)
            EXPRESSIVE_BLOOM -> drawBotanicalClay(c, wf, hf)
            OBSIDIAN_GLASS -> drawObsidianSlate(c, wf, hf)
        }
        val blurR = (workW * 0.055f).roundToInt().coerceIn(5, 18)
        softBoxBlur(work, blurR)

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)
        val upPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        outCanvas.drawBitmap(work, null, android.graphics.Rect(0, 0, w, h), upPaint)
        work.recycle()
        applyMicroGrain(out, seed = ordinal * 7919 + 1337, amplitude = 4)
        return out
    }
}

private fun Canvas.drawSoftGlow(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    angleDeg: Float,
    centerColor: Int,
    midColor: Int,
    midStop: Float = 0.45f,
) {
    val shader = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(centerColor, midColor, Color.argb(0, Color.red(midColor), Color.green(midColor), Color.blue(midColor))),
        floatArrayOf(0f, midStop, 1f),
        Shader.TileMode.CLAMP,
    )
    val m = Matrix().apply {
        setScale(rx.coerceAtLeast(1f), ry.coerceAtLeast(1f))
        postRotate(angleDeg)
        postTranslate(cx, cy)
    }
    shader.setLocalMatrix(m)
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply { this.shader = shader }
    drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
}

/** Глубокая нордическая лазурь: ледяной туман, сапфировая глубина и мягкий каустический свет. */
private fun drawGlacialAzure(c: Canvas, w: Float, h: Float) {
    val base = Paint(Paint.DITHER_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w * 0.35f, h,
            intArrayOf(
                Color.rgb(14, 24, 44),
                Color.rgb(22, 46, 82),
                Color.rgb(34, 72, 114),
                Color.rgb(16, 30, 54),
            ),
            floatArrayOf(0f, 0.36f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawRect(0f, 0f, w, h, base)
    c.drawSoftGlow(w * 0.82f, h * 0.24f, w * 0.85f, h * 0.36f, -24f, Color.argb(205, 84, 152, 224), Color.argb(95, 42, 92, 168))
    c.drawSoftGlow(w * 0.16f, h * 0.62f, w * 0.92f, h * 0.34f, 18f, Color.argb(190, 148, 212, 224), Color.argb(80, 62, 134, 178))
    c.drawSoftGlow(w * 0.68f, h * 0.86f, w * 0.78f, h * 0.28f, -12f, Color.argb(150, 32, 74, 152), Color.argb(40, 14, 28, 64))
    c.drawSoftGlow(w * 0.45f, h * 0.06f, w * 0.75f, h * 0.22f, 0f, Color.argb(115, 10, 18, 36), Color.argb(45, 14, 24, 44))
}

/** Сумерки: приглушённый индиго, дымчатый кварц и тёплое закатное свечение на горизонте. */
private fun drawTwilightDusk(c: Canvas, w: Float, h: Float) {
    val base = Paint(Paint.DITHER_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w * 0.25f, h,
            intArrayOf(
                Color.rgb(22, 18, 36),
                Color.rgb(44, 34, 68),
                Color.rgb(74, 52, 82),
                Color.rgb(26, 18, 38),
            ),
            floatArrayOf(0f, 0.34f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawRect(0f, 0f, w, h, base)
    c.drawSoftGlow(w * 0.78f, h * 0.30f, w * 0.86f, h * 0.34f, -28f, Color.argb(185, 148, 122, 192), Color.argb(75, 86, 62, 134))
    c.drawSoftGlow(w * 0.24f, h * 0.60f, w * 0.90f, h * 0.30f, 16f, Color.argb(195, 214, 164, 174), Color.argb(85, 148, 98, 124))
    c.drawSoftGlow(w * 0.62f, h * 0.88f, w * 0.85f, h * 0.30f, -10f, Color.argb(175, 38, 22, 66), Color.argb(50, 18, 12, 32))
}

/** Титан: благородный матовый графит, тёплое шампанское и студийный металлический отсвет. */
private fun drawTitaniumStudio(c: Canvas, w: Float, h: Float) {
    val base = Paint(Paint.DITHER_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.rgb(24, 22, 21),
                Color.rgb(52, 46, 42),
                Color.rgb(42, 39, 38),
                Color.rgb(18, 20, 26),
            ),
            floatArrayOf(0f, 0.35f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawRect(0f, 0f, w, h, base)
    c.drawSoftGlow(w * 0.72f, h * 0.26f, w * 0.90f, h * 0.30f, -32f, Color.argb(185, 192, 174, 154), Color.argb(75, 118, 102, 88))
    c.drawSoftGlow(w * 0.28f, h * 0.56f, w * 0.95f, h * 0.24f, 22f, Color.argb(155, 152, 138, 128), Color.argb(65, 84, 76, 72))
    c.drawSoftGlow(w * 0.76f, h * 0.82f, w * 0.82f, h * 0.28f, -18f, Color.argb(145, 96, 106, 122), Color.argb(45, 38, 44, 56))
}

/** Закат: кинематографический золотой час — глубокий сливовый верх, мягкая терракота и тёплый янтарь. */
private fun drawGoldenHorizon(c: Canvas, w: Float, h: Float) {
    val base = Paint(Paint.DITHER_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w * 0.2f, h,
            intArrayOf(
                Color.rgb(26, 16, 28),
                Color.rgb(66, 30, 46),
                Color.rgb(138, 62, 52),
                Color.rgb(34, 24, 38),
            ),
            floatArrayOf(0f, 0.32f, 0.64f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawRect(0f, 0f, w, h, base)
    c.drawSoftGlow(w * 0.62f, h * 0.44f, w * 0.96f, h * 0.28f, -14f, Color.argb(210, 226, 126, 78), Color.argb(95, 178, 76, 62))
    c.drawSoftGlow(w * 0.22f, h * 0.66f, w * 0.86f, h * 0.28f, 18f, Color.argb(180, 240, 178, 118), Color.argb(70, 164, 92, 86))
    c.drawSoftGlow(w * 0.78f, h * 0.88f, w * 0.85f, h * 0.30f, -8f, Color.argb(190, 28, 22, 42), Color.argb(60, 18, 14, 28))
}

/** Цветение (Material You): спокойные природные тона шалфея, тёплого камня и солнечной глины. */
private fun drawBotanicalClay(c: Canvas, w: Float, h: Float) {
    val base = Paint(Paint.DITHER_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w * 0.4f, h,
            intArrayOf(
                Color.rgb(30, 42, 38),
                Color.rgb(54, 72, 64),
                Color.rgb(92, 98, 86),
                Color.rgb(38, 44, 40),
            ),
            floatArrayOf(0f, 0.36f, 0.68f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawRect(0f, 0f, w, h, base)
    c.drawSoftGlow(w * 0.76f, h * 0.28f, w * 0.88f, h * 0.32f, -22f, Color.argb(185, 148, 174, 152), Color.argb(75, 86, 114, 96))
    c.drawSoftGlow(w * 0.24f, h * 0.64f, w * 0.92f, h * 0.32f, 20f, Color.argb(190, 212, 176, 148), Color.argb(80, 146, 114, 94))
    c.drawSoftGlow(w * 0.70f, h * 0.88f, w * 0.76f, h * 0.26f, -10f, Color.argb(165, 36, 48, 42), Color.argb(45, 22, 30, 28))
}

/** Обсидиан: архитектурный матовый уголь с едва уловимым холодным стальным отсветом. */
private fun drawObsidianSlate(c: Canvas, w: Float, h: Float) {
    val base = Paint(Paint.DITHER_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, w * 0.5f, h,
            intArrayOf(
                Color.rgb(10, 12, 16),
                Color.rgb(18, 22, 30),
                Color.rgb(14, 18, 26),
                Color.rgb(8, 10, 14),
            ),
            floatArrayOf(0f, 0.40f, 0.74f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawRect(0f, 0f, w, h, base)
    c.drawSoftGlow(w * 0.76f, h * 0.28f, w * 0.84f, h * 0.30f, -26f, Color.argb(140, 62, 86, 124), Color.argb(50, 32, 46, 72))
    c.drawSoftGlow(w * 0.22f, h * 0.72f, w * 0.82f, h * 0.28f, 20f, Color.argb(120, 74, 68, 102), Color.argb(40, 34, 32, 52))
}

private fun softBoxBlur(bmp: Bitmap, radius: Int) {
    val w = bmp.width
    val h = bmp.height
    if (radius < 1 || w < 4 || h < 4) return
    val px = IntArray(w * h)
    val tmp = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    val div = 2 * radius + 1
    repeat(2) {
        for (y in 0 until h) {
            val row = y * w
            var sr = 0; var sg = 0; var sb = 0
            for (i in -radius..radius) {
                val c = px[row + i.coerceIn(0, w - 1)]
                sr += (c shr 16) and 0xFF; sg += (c shr 8) and 0xFF; sb += c and 0xFF
            }
            for (x in 0 until w) {
                tmp[row + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = px[row + (x + radius + 1).coerceIn(0, w - 1)]
                val sub = px[row + (x - radius).coerceIn(0, w - 1)]
                sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
                sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
                sb += (add and 0xFF) - (sub and 0xFF)
            }
        }
        for (x in 0 until w) {
            var sr = 0; var sg = 0; var sb = 0
            for (i in -radius..radius) {
                val c = tmp[i.coerceIn(0, h - 1) * w + x]
                sr += (c shr 16) and 0xFF; sg += (c shr 8) and 0xFF; sb += c and 0xFF
            }
            for (y in 0 until h) {
                px[y * w + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = tmp[(y + radius + 1).coerceIn(0, h - 1) * w + x]
                val sub = tmp[(y - radius).coerceIn(0, h - 1) * w + x]
                sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
                sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
                sb += (add and 0xFF) - (sub and 0xFF)
            }
        }
    }
    bmp.setPixels(px, 0, w, 0, 0, w, h)
}

/** Тонкое плёночное зерно (устраняет 8-битный бандинг на плавных градиентах и даёт живую фактуру). */
private fun applyMicroGrain(bmp: Bitmap, seed: Int, amplitude: Int) {
    val w = bmp.width
    val h = bmp.height
    val row = IntArray(w)
    var s = seed
    val range = amplitude * 2 + 1
    for (y in 0 until h) {
        bmp.getPixels(row, 0, w, 0, y, w, 1)
        for (x in 0 until w) {
            s = s * 1664525 + 1013904223
            val n = ((s ushr 24) % range) - amplitude
            val c = row[x]
            val r = (((c shr 16) and 0xFF) + n).coerceIn(0, 255)
            val g = (((c shr 8) and 0xFF) + n).coerceIn(0, 255)
            val b = ((c and 0xFF) + n).coerceIn(0, 255)
            row[x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        bmp.setPixels(row, 0, w, 0, y, w, 1)
    }
}
