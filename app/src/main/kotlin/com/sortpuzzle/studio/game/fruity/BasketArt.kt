package com.sortpuzzle.studio.game.fruity

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.sortpuzzle.studio.game.ContainerPainter

private val DrawScope.w get() = size.width
private val DrawScope.h get() = size.height

private fun DrawScope.fill(brush: Brush, x: Float, y: Float, width: Float, height: Float, r: Float) =
    drawRoundRect(brush, Offset(x, y), Size(width, height), CornerRadius(r))

private fun DrawScope.line(color: Color, x: Float, y: Float, width: Float, height: Float, r: Float, stroke: Float = w * .03f) =
    drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(r), Stroke(stroke))

private fun horizontal(first: Color, second: Color, third: Color = second) = Brush.horizontalGradient(listOf(first, second, third))
private fun vertical(from: Color, to: Color, top: Float, bottom: Float) = Brush.verticalGradient(listOf(from, to), top, bottom)

/** Woven willow with a rolled rim. */
internal object WickerBasket : ContainerPainter {
    private val dark = Color(0xFF8A5423)

    private fun DrawScope.weave(top: Float, bottom: Float, light: Color, shade: Color) {
        val cell = w / 6f
        var row = 0
        var y = top
        while (y < bottom) {
            for (col in -1..6) {
                val x = col * cell + if (row % 2 == 0) 0f else cell / 2
                drawRoundRect(vertical(light, shade, y, y + cell * .62f), Offset(x + 1, y), Size(cell - 2, cell * .56f), CornerRadius(cell * .28f))
            }
            y += cell * .62f
            row++
        }
    }

    override fun DrawScope.back() {
        val r = w * .2f
        val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r))) }
        drawPath(shape, Color(0xFFA9743A))
        clipPath(shape) { weave(0f, h, Color(0xFFD9A765), Color(0xFFB98443)) }
        drawPath(shape, horizontal(Color(0x66512B0B), Color(0x22512B0B), Color(0x66512B0B)))
        line(dark, 0f, 0f, w, h, r)
    }

    override fun DrawScope.front(base: Float) {
        val r = w * .2f
        val band = Path().apply { addRoundRect(RoundRect(0f, h - base, w, h, CornerRadius(r * .8f))) }
        drawPath(band, Color(0xFFC98F4C))
        clipPath(band) { weave(h - base, h, Color(0xFFF7D392), Color(0xFFDDA558)) }
        drawPath(band, dark, style = Stroke(w * .035f))
        fill(vertical(Color(0xFFFFE0A6), Color(0xFFD59A4E), -w * .06f, w * .1f), -w * .05f, -w * .06f, w * 1.1f, w * .15f, w * .08f)
        line(dark, -w * .05f, -w * .06f, w * 1.1f, w * .15f, w * .08f)
    }
}

/** Market crate with slats and nails. */
internal object WoodenCrate : ContainerPainter {
    private val dark = Color(0xFF6B3F1D)

    private fun DrawScope.nail(x: Float, y: Float) = drawCircle(Color(0xFF5A4636), w * .028f, Offset(x, y))

    override fun DrawScope.back() {
        fill(vertical(Color(0xFF9A6536), Color(0xFF7B4B24), 0f, h), 0f, 0f, w, h, w * .08f)
        val slat = w * .4f
        var y = w * .04f
        while (y < h - slat * .4f) {
            fill(vertical(Color(0xFFC08A52), Color(0xFFA8713C), y, y + slat), w * .06f, y, w * .88f, minOf(slat * .86f, h - y), w * .05f)
            drawLine(Color(0x33502A0C), Offset(w * .15f, y + slat * .35f), Offset(w * .7f, y + slat * .33f), w * .015f)
            if (y + slat < h) drawLine(Color(0x33502A0C), Offset(w * .4f, y + slat * .6f), Offset(w * .86f, y + slat * .62f), w * .015f)
            y += slat
        }
        line(dark, 0f, 0f, w, h, w * .08f)
    }

    override fun DrawScope.front(base: Float) {
        val post = w * .13f
        for (x in listOf(-w * .03f, w - post + w * .03f)) {
            fill(horizontal(Color(0xFFE9B878), Color(0xFFC98C4C)), x, -w * .04f, post, h + w * .04f, w * .04f)
            line(dark, x, -w * .04f, post, h + w * .04f, w * .04f, w * .025f)
        }
        fill(vertical(Color(0xFFF2C68A), Color(0xFFD0934F), h - base, h), -w * .05f, h - base, w * 1.1f, base, w * .06f)
        line(dark, -w * .05f, h - base, w * 1.1f, base, w * .06f)
        nail(w * .04f, h - base / 2); nail(w * .96f, h - base / 2)
    }
}

/** Preserving jar; the glass stays see-through. */
internal object GlassJar : ContainerPainter {
    private val edge = Color(0xFF6FB4CE)

    override fun DrawScope.back() {
        fill(horizontal(Color(0xCCB9E6F3), Color(0x99EAFBFF), Color(0xCCA8DCEE)), 0f, 0f, w, h, w * .26f)
    }

    override fun DrawScope.front(base: Float) {
        line(edge, 0f, 0f, w, h, w * .26f, w * .045f)
        fill(vertical(Color(0x66FFFFFF), Color(0xCC8FD0E6), h - base, h), w * .02f, h - base, w * .96f, base, w * .2f)
        fill(vertical(Color(0xB3FFFFFF), Color(0x1AFFFFFF), 0f, h * .8f), w * .08f, w * .2f, w * .09f, h * .62f, w * .05f)
        fill(vertical(Color(0xFFFFFFFF), Color(0xFFA5D8EA), -w * .06f, w * .08f), -w * .03f, -w * .06f, w * 1.06f, w * .14f, w * .07f)
        line(edge, -w * .03f, -w * .06f, w * 1.06f, w * .14f, w * .07f, w * .03f)
    }
}

/** Blue enamel milk pail with polka dots. */
internal object EnamelPail : ContainerPainter {
    private val dark = Color(0xFF1F5C8C)

    override fun DrawScope.back() {
        fill(horizontal(Color(0xFF2C77AE), Color(0xFF5FA9DA), Color(0xFF2C77AE)), 0f, 0f, w, h, w * .14f)
        var row = 0
        var y = w * .2f
        while (y < h - w * .1f) {
            for (col in 0..3) drawCircle(Color.White.copy(alpha = .3f), w * .045f, Offset(w * (.14f + col * .28f - if (row % 2 == 0) 0f else .14f), y))
            y += w * .22f
            row++
        }
        line(dark, 0f, 0f, w, h, w * .14f)
    }

    override fun DrawScope.front(base: Float) {
        fill(horizontal(Color(0xFF3B8CC6), Color(0xFF9ED6F7), Color(0xFF3B8CC6)), 0f, h - base, w, base, w * .14f)
        for (i in 0..4) drawCircle(Color.White, w * .045f, Offset(w * (.12f + i * .19f), h - base / 2))
        line(dark, 0f, h - base, w, base, w * .14f)
        fill(vertical(Color.White, Color(0xFFC9DCE8), -w * .05f, w * .08f), -w * .05f, -w * .05f, w * 1.1f, w * .13f, w * .065f)
        line(dark, -w * .05f, -w * .05f, w * 1.1f, w * .13f, w * .065f)
    }
}

/** Bamboo canes bound with a red festival ribbon. */
internal object BambooBasket : ContainerPainter {
    private val dark = Color(0xFF4E7A22)

    private fun DrawScope.canes(top: Float, bottom: Float, light: Color, shade: Color) {
        val cane = w / 5f
        for (i in 0 until 5) {
            fill(horizontal1(i * cane, cane, light, shade), i * cane, top, cane, bottom - top, cane * .3f)
            var y = top + cane * (1f + (i % 2) * .9f)
            while (y < bottom - cane * .3f) {
                drawLine(dark.copy(alpha = .5f), Offset(i * cane + 2, y), Offset((i + 1) * cane - 2, y), w * .022f)
                y += cane * 2.2f
            }
        }
    }

    private fun horizontal1(x: Float, width: Float, light: Color, shade: Color) =
        Brush.horizontalGradient(listOf(shade, light, shade), x, x + width)

    override fun DrawScope.back() {
        canes(0f, h, Color(0xFFB5CC6A), Color(0xFF8AA945))
        fill(vertical(Color(0x33213A08), Color(0x33213A08), 0f, h), 0f, 0f, w, h, w * .06f)
        line(dark, 0f, 0f, w, h, w * .06f)
    }

    override fun DrawScope.front(base: Float) {
        canes(h - base, h, Color(0xFFE6F29B), Color(0xFFB2CF58))
        line(dark, 0f, h - base, w, base, w * .06f)
        for (y in listOf(-w * .04f, h - base * .72f)) {
            fill(vertical(Color(0xFFFF7A66), Color(0xFFD63A3A), y, y + w * .13f), -w * .05f, y, w * 1.1f, w * .13f, w * .05f)
            line(Color(0xFF8E1F27), -w * .05f, y, w * 1.1f, w * .13f, w * .05f, w * .025f)
        }
    }
}
