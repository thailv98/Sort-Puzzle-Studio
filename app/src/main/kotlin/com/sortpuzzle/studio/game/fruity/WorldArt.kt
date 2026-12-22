package com.sortpuzzle.studio.game.fruity

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.random.Random

// Backdrops are painted in fractions of the canvas, with [u] as a size that suits any aspect ratio.

private val DrawScope.u get() = minOf(size.width, size.height * .6f)

private fun DrawScope.sky(vararg stops: Pair<Float, Color>) = drawRect(Brush.verticalGradient(*stops))

private fun DrawScope.hill(top: Float, crest: Float, light: Color, dark: Color, shift: Float) {
    val (w, h) = size
    val p = Path().apply {
        moveTo(0f, h * (top + crest * shift))
        cubicTo(w * .25f, h * (top - crest), w * (.45f + shift * .1f), h * (top - crest * .4f), w * .62f, h * top)
        cubicTo(w * .78f, h * (top + crest * .5f), w * .9f, h * (top - crest * .6f), w, h * (top - crest * .3f))
        lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(p, Brush.verticalGradient(listOf(light, dark), h * (top - crest), h * (top + .3f)))
}

private fun DrawScope.cloud(x: Float, y: Float, s: Float, alpha: Float = .9f) {
    val c = Color.White.copy(alpha = alpha)
    val o = Offset(size.width * x, size.height * y)
    val r = u * s
    drawCircle(c, r, o); drawCircle(c, r * .75f, o + Offset(-r * 1.1f, r * .25f)); drawCircle(c, r * .8f, o + Offset(r * 1.1f, r * .2f))
    drawRoundRect(c, o + Offset(-r * 1.85f, r * .2f), Size(r * 3.75f, r * .8f), CornerRadius(r * .4f))
}

private fun DrawScope.tree(x: Float, y: Float, s: Float, leaves: Color, fruit: Color) {
    val o = Offset(size.width * x, size.height * y)
    val r = u * s
    drawRoundRect(Color(0xFF8A5A33), o + Offset(-r * .14f, 0f), Size(r * .28f, r * 1.3f), CornerRadius(r * .1f))
    val dark = Color(leaves.red * .8f, leaves.green * .82f, leaves.blue * .8f)
    for ((dx, dy, k) in listOf(Triple(-.55f, .1f, .62f), Triple(.55f, .1f, .62f), Triple(0f, -.4f, .8f))) {
        drawCircle(dark, r * k, o + Offset(dx * r, dy * r + r * .08f))
        drawCircle(leaves, r * k * .94f, o + Offset(dx * r - r * .04f, dy * r))
    }
    for ((dx, dy) in listOf(-.6f to .1f, -.15f to -.55f, .3f to -.1f, .7f to .25f, -.1f to .15f, .35f to -.7f)) {
        drawCircle(fruit, r * .12f, o + Offset(dx * r, dy * r))
    }
}

internal fun DrawScope.orchard() {
    val (w, h) = size
    sky(0f to Color(0xFF7FD3F7), .45f to Color(0xFFD5F3FB), .7f to Color(0xFFFFF6D6))
    drawCircle(Brush.radialGradient(listOf(Color(0xCCFFF3B0), Color(0x00FFF3B0)), Offset(w * .82f, h * .1f), u * .45f), u * .45f, Offset(w * .82f, h * .1f))
    drawCircle(Color(0xFFFFE066), u * .12f, Offset(w * .82f, h * .1f))
    cloud(.2f, .12f, .06f); cloud(.62f, .23f, .045f, .75f); cloud(.08f, .3f, .035f, .7f)
    hill(.55f, .06f, Color(0xFFBCE58A), Color(0xFF8CCB5E), .4f)
    tree(.13f, .5f, .11f, Color(0xFF7CC64E), Color(0xFFFF6B5E)); tree(.88f, .49f, .1f, Color(0xFF7CC64E), Color(0xFFFFA63D))
    hill(.66f, .05f, Color(0xFF9BD860), Color(0xFF5DB043), -.3f)
    tree(.04f, .64f, .16f, Color(0xFF5DB545), Color(0xFFFF5A52)); tree(.98f, .66f, .17f, Color(0xFF5DB545), Color(0xFFFFC23D))
    hill(.84f, .035f, Color(0xFF7CC84D), Color(0xFF3F9A3B), .2f)
    val random = Random(4)
    repeat(26) {
        val o = Offset(w * random.nextFloat(), h * (.87f + .12f * random.nextFloat()))
        val petal = if (it % 2 == 0) Color.White else Color(0xFFFFC1D8)
        for (k in 0..3) drawCircle(petal, u * .008f, o + Offset(u * .009f * (if (k < 2) 1 else -1), u * .009f * (if (k % 2 == 0) 1 else -1)))
        drawCircle(Color(0xFFFFD23F), u * .006f, o)
    }
}

private fun DrawScope.palm(x: Float, y: Float, s: Float, lean: Float) {
    val base = Offset(size.width * x, size.height * y)
    val r = u * s
    val top = base + Offset(lean * r, -r * 1.7f)
    drawPath(
        Path().apply { moveTo(base.x, base.y); quadraticTo(base.x + lean * r * .1f, base.y - r, top.x, top.y) },
        Color(0xFFA87445), style = Stroke(r * .16f, cap = StrokeCap.Round),
    )
    for ((i, a) in listOf(-170f, -135f, -100f, -60f, -25f, 10f, 172f).withIndex()) rotate(a, top) {
        val leaf = Path().apply {
            moveTo(top.x, top.y); quadraticTo(top.x + r * .6f, top.y - r * .32f, top.x + r * 1.15f, top.y + r * .16f)
            quadraticTo(top.x + r * .55f, top.y + r * .04f, top.x, top.y); close()
        }
        drawPath(leaf, if (i % 2 == 0) Color(0xFF3DAA5C) else Color(0xFF2B8C4B))
    }
    for (dx in listOf(-.1f, .1f)) drawCircle(Color(0xFF7A4B2A), r * .11f, top + Offset(dx * r, r * .1f))
}

internal fun DrawScope.lagoon() {
    val (w, h) = size
    sky(0f to Color(0xFF49C5E8), .38f to Color(0xFFBDEFF2), .52f to Color(0xFFFFF0CF))
    drawCircle(Color(0x55FFFFFF), u * .19f, Offset(w * .25f, h * .13f)); drawCircle(Color(0xFFFFF2A8), u * .13f, Offset(w * .25f, h * .13f))
    cloud(.72f, .1f, .06f); cloud(.45f, .24f, .04f, .75f); cloud(.95f, .27f, .045f, .7f)
    drawOval(Color(0xFF6CC592), Offset(w * .55f, h * .44f), Size(w * .6f, h * .12f)); drawOval(Color(0xFF8AD3A6), Offset(-w * .2f, h * .46f), Size(w * .5f, h * .08f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2FC1D3), Color(0xFF149CBB), Color(0xFF7FE3DF)), h * .5f, h * .8f), Offset(0f, h * .5f), Size(w, h * .5f))
    val random = Random(9)
    repeat(22) {
        val y = h * (.52f + .22f * random.nextFloat())
        val x = w * random.nextFloat()
        drawLine(Color.White.copy(alpha = .45f), Offset(x, y), Offset(x + u * (.03f + .07f * random.nextFloat()), y), u * .008f, StrokeCap.Round)
    }
    val sand = Path().apply {
        moveTo(0f, h * .77f); cubicTo(w * .3f, h * .72f, w * .6f, h * .84f, w, h * .76f); lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(sand, Color.White.copy(alpha = .6f), style = Stroke(u * .03f))
    drawPath(sand, Brush.verticalGradient(listOf(Color(0xFFFFEBB5), Color(0xFFF1C878)), h * .74f, h))
    palm(.05f, .84f, .21f, .3f); palm(.97f, .82f, .19f, -.35f)
    repeat(16) { drawCircle(Color(0xFFE0B061), u * .006f, Offset(w * random.nextFloat(), h * (.86f + .13f * random.nextFloat()))) }
    for ((x, y, c) in listOf(Triple(.2f, .93f, Color(0xFFFF8FA3)), Triple(.8f, .95f, Color(0xFFFFFFFF)))) rotate(20f, Offset(w * x, h * y)) {
        for (k in 0 until 5) rotate(k * 72f, Offset(w * x, h * y)) {
            drawOval(c, Offset(w * x - u * .012f, h * y - u * .04f), Size(u * .024f, u * .045f))
        }
    }
}

private fun DrawScope.stall(x: Float, y: Float, s: Float, stripe: Color) {
    val o = Offset(size.width * x, size.height * y)
    val r = u * s
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFFD98A), Color(0xFF9A5B4A)), o.y, o.y + r * 1.3f), o + Offset(-r * .85f, 0f), Size(r * 1.7f, r * 1.4f))
    drawRect(Color(0xFF6B3F3A), o + Offset(-r, r * .8f), Size(r * 2f, r * .75f))
    val n = 6
    for (i in 0 until n) {
        val c = if (i % 2 == 0) stripe else Color(0xFFFFF4E0)
        val x0 = o.x - r * 1.1f + i * r * 2.2f / n
        drawRect(c, Offset(x0, o.y - r * .35f), Size(r * 2.2f / n + 1f, r * .5f))
        drawCircle(c, r * 1.1f / n, Offset(x0 + r * 1.1f / n, o.y + r * .15f))
    }
}

internal fun DrawScope.nightMarket() {
    val (w, h) = size
    sky(0f to Color(0xFF1E1B4F), .4f to Color(0xFF4B3591), .68f to Color(0xFFB4598F), .85f to Color(0xFFF2916F))
    val random = Random(21)
    repeat(70) { drawCircle(Color.White.copy(alpha = .3f + .6f * random.nextFloat()), u * (.002f + .004f * random.nextFloat()), Offset(w * random.nextFloat(), h * .5f * random.nextFloat())) }
    val moon = Offset(w * .8f, h * .12f)
    drawCircle(Brush.radialGradient(listOf(Color(0x88FFF4C8), Color(0x00FFF4C8)), moon, u * .3f), u * .3f, moon)
    drawCircle(Color(0xFFFFF1C4), u * .1f, moon); drawCircle(Color(0x33D9B26A), u * .02f, moon + Offset(-u * .03f, u * .02f)); drawCircle(Color(0x33D9B26A), u * .014f, moon + Offset(u * .03f, -u * .03f))
    hill(.62f, .04f, Color(0xFF6C4597), Color(0xFF452C74), .4f)
    for ((i, x) in listOf(.02f, .16f, .36f, .6f, .8f, .93f).withIndex()) {
        val hh = h * (.1f + .035f * ((i * 7) % 3))
        drawRect(Color(0xFF3B2565), Offset(w * x - u * .07f, h * .66f - hh), Size(u * .17f, hh + h * .1f))
        for (r in 0..3) for (c in 0..1) if ((r + c + i) % 3 != 0) drawRect(Color(0xFFFFD477), Offset(w * x - u * .045f + c * u * .07f, h * .66f - hh + u * (.03f + r * .055f)), Size(u * .025f, u * .03f))
    }
    stall(.13f, .7f, .17f, Color(0xFFE8505B)); stall(.87f, .7f, .17f, Color(0xFF2FA8A0))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF5A3A78), Color(0xFF33204F)), h * .82f, h), Offset(0f, h * .82f), Size(w, h * .18f))
    repeat(24) { drawOval(Color(0x22FFFFFF), Offset(w * random.nextFloat() - u * .04f, h * (.84f + .14f * random.nextFloat())), Size(u * .09f, u * .02f)) }
    for ((row, y) in listOf(.05f, .24f).withIndex()) {
        val sag = h * .06f
        drawPath(Path().apply { moveTo(0f, h * y); quadraticTo(w / 2, h * y + sag * 2, w, h * y) }, Color(0xFF2A1A45), style = Stroke(u * .006f))
        for (i in 1..6) {
            val f = i / 7f
            val o = Offset(w * f, h * y + sag * 4 * f * (1 - f))
            val c = listOf(Color(0xFFFF6B6B), Color(0xFFFFC04D), Color(0xFF63D6C4))[(i + row) % 3]
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = .5f), Color.Transparent), o + Offset(0f, u * .035f), u * .09f), u * .09f, o + Offset(0f, u * .035f))
            drawOval(c, o + Offset(-u * .025f, u * .006f), Size(u * .05f, u * .058f))
            drawOval(Color.White.copy(alpha = .45f), o + Offset(-u * .012f, u * .014f), Size(u * .012f, u * .03f))
        }
    }
}
