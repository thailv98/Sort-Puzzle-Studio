package com.sortpuzzle.studio.game.fruity

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.cos
import kotlin.math.sin

// Every fruit is painted on a 100 x 100 canvas and scaled to the requested size.

private val Leaf = Color(0xFF58B63C)
private val LeafDark = Color(0xFF2F7D2B)
private val Stem = Color(0xFF7A4A25)
private val Ink = Color(0xFF3B2430)

internal fun DrawScope.onCanvas(paint: DrawScope.() -> Unit) =
    scale(size.width / 100f, size.height / 100f, pivot = Offset.Zero, block = paint)

private fun blob(build: Path.() -> Unit) = Path().apply { build(); close() }
private fun circle(x: Float, y: Float, r: Float) = Path().apply { addOval(Rect(Offset(x, y), r)) }

/** Fills [path] with a soft top-left light, then adds the shared darker outline. */
private fun DrawScope.body(path: Path, light: Color, mid: Color, dark: Color, outline: Color = dark) {
    val b = path.getBounds()
    val centre = Offset(b.left + b.width * .38f, b.top + b.height * .32f)
    drawPath(path, Brush.radialGradient(0f to light, .45f to mid, 1f to dark, center = centre, radius = maxOf(b.width, b.height) * .78f))
    drawPath(path, outline.darker(), style = Stroke(3.2f, join = StrokeJoin.Round))
}

private fun Color.darker(f: Float = .72f) = Color(red * f, green * f, blue * f, alpha)

private fun DrawScope.shine(x: Float, y: Float, w: Float = 16f, h: Float = 9f, angle: Float = -35f) = rotate(angle, Offset(x, y)) {
    drawOval(Color.White.copy(alpha = .62f), Offset(x - w / 2, y - h / 2), Size(w, h))
}

/** Two eyes, a smile and rosy cheeks: the family trait of all fruits. */
private fun DrawScope.face(x: Float, y: Float, s: Float = 1f, ink: Color = Ink) {
    for (side in listOf(-1, 1)) {
        val ex = x + side * 11f * s
        drawOval(ink, Offset(ex - 3.6f * s, y - 5f * s), Size(7.2f * s, 9.4f * s))
        drawCircle(Color.White, 1.7f * s, Offset(ex + 1.1f * s, y - 2.4f * s))
        drawOval(Color(0xFFFF6B81).copy(alpha = .5f), Offset(x + side * 19f * s - 4.4f * s, y + 3.5f * s), Size(8.8f * s, 5.4f * s))
    }
    val smile = Path().apply { moveTo(x - 5.4f * s, y + 4.6f * s); quadraticTo(x, y + 11.5f * s, x + 5.4f * s, y + 4.6f * s) }
    drawPath(smile, ink, style = Stroke(2.6f * s, cap = StrokeCap.Round))
}

private fun DrawScope.leaf(x: Float, y: Float, length: Float, angle: Float) = rotate(angle, Offset(x, y)) {
    val p = blob {
        moveTo(x, y); quadraticTo(x + length * .45f, y - length * .5f, x + length, y)
        quadraticTo(x + length * .45f, y + length * .38f, x, y)
    }
    drawPath(p, Brush.verticalGradient(listOf(Color(0xFF8ED957), Leaf), y - length * .4f, y + length * .3f))
    drawPath(p, LeafDark, style = Stroke(2.4f, join = StrokeJoin.Round))
    drawLine(LeafDark.copy(alpha = .6f), Offset(x + 2, y), Offset(x + length * .75f, y - 1), 1.6f, StrokeCap.Round)
}

private fun DrawScope.stem(x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float, width: Float = 5f) =
    drawPath(Path().apply { moveTo(x0, y0); quadraticTo(cx, cy, x1, y1) }, Stem, style = Stroke(width, cap = StrokeCap.Round))

internal fun DrawScope.apple() = onCanvas {
    val p = blob {
        moveTo(50f, 27f); cubicTo(66f, 15f, 94f, 22f, 93f, 52f)
        cubicTo(92f, 78f, 72f, 97f, 58f, 94f); quadraticTo(50f, 91f, 42f, 94f)
        cubicTo(28f, 97f, 8f, 78f, 7f, 52f); cubicTo(6f, 22f, 34f, 15f, 50f, 27f)
    }
    body(p, Color(0xFFFF7A6B), Color(0xFFEE3B36), Color(0xFFB71C2C))
    drawOval(Color(0xFF8E1420).copy(alpha = .45f), Offset(38f, 22f), Size(24f, 9f))
    stem(50f, 28f, 49f, 14f, 55f, 6f)
    leaf(54f, 18f, 27f, -18f)
    shine(26f, 40f)
    face(50f, 60f)
}

internal fun DrawScope.banana() = onCanvas {
    rotate(-8f, Offset(50f, 50f)) {
        val p = blob {
            moveTo(76f, 10f); cubicTo(84f, 6f, 88f, 10f, 86f, 18f)
            cubicTo(100f, 52f, 72f, 96f, 26f, 92f); cubicTo(12f, 91f, 6f, 82f, 14f, 75f)
            cubicTo(46f, 76f, 70f, 50f, 74f, 20f)
        }
        body(p, Color(0xFFFFF08A), Color(0xFFFFD83A), Color(0xFFF0A81C), Color(0xFFD98E14))
        val ridge = Path().apply { moveTo(80f, 22f); cubicTo(84f, 52f, 58f, 84f, 22f, 83f) }
        drawPath(ridge, Color(0xFFDE9A1A).copy(alpha = .55f), style = Stroke(2.6f, cap = StrokeCap.Round))
        drawPath(blob { moveTo(74f, 20f); lineTo(76f, 8f); cubicTo(84f, 3f, 90f, 9f, 86f, 20f) }, Color(0xFF8A6A2A))
        drawPath(blob { moveTo(15f, 74f); cubicTo(5f, 82f, 10f, 91f, 20f, 92f); quadraticTo(15f, 84f, 21f, 76f) }, Color(0xFF7A5A25))
        shine(72f, 48f, 18f, 5f, -68f)
        rotate(-28f, Offset(60f, 68f)) { face(58f, 68f, .8f) }
    }
}

internal fun DrawScope.orange() = onCanvas {
    body(circle(50f, 55f, 41f), Color(0xFFFFC266), Color(0xFFFF9A22), Color(0xFFE86A0C))
    for ((x, y) in listOf(22f to 58f, 30f to 78f, 70f to 82f, 80f to 60f, 72f to 32f, 50f to 86f, 40f to 30f)) {
        drawCircle(Color(0xFFD9600A).copy(alpha = .45f), 1.7f, Offset(x, y))
    }
    leaf(50f, 17f, 28f, -14f)
    leaf(50f, 17f, 22f, 196f)
    drawCircle(LeafDark, 4.4f, Offset(50f, 17f))
    shine(28f, 38f)
    face(50f, 57f)
}

internal fun DrawScope.grapes() = onCanvas {
    stem(50f, 24f, 50f, 12f, 57f, 6f)
    val berries = listOf(22f to 36f, 78f to 36f, 50f to 32f, 34f to 48f, 66f to 48f, 30f to 64f, 70f to 64f, 50f to 86f, 38f to 78f, 62f to 78f, 50f to 58f)
    for ((x, y) in berries) {
        val r = if (y == 58f) 21f else 14.5f
        body(circle(x, y, r), Color(0xFFCB8AF2), Color(0xFF9A4DD6), Color(0xFF6A279F))
        shine(x - r * .35f, y - r * .5f, r * .5f, r * .28f)
    }
    leaf(50f, 20f, 32f, -8f)
    leaf(50f, 20f, 28f, 188f)
    face(50f, 58f, .85f)
}

internal fun DrawScope.pear() = onCanvas {
    val p = blob {
        moveTo(50f, 13f); cubicTo(68f, 13f, 67f, 34f, 74f, 46f)
        cubicTo(94f, 66f, 82f, 96f, 50f, 96f); cubicTo(18f, 96f, 6f, 66f, 26f, 46f)
        cubicTo(33f, 34f, 32f, 13f, 50f, 13f)
    }
    body(p, Color(0xFFEFF7A0), Color(0xFFC5DE48), Color(0xFF86AC24))
    for ((x, y) in listOf(28f to 78f, 36f to 86f, 72f to 82f, 64f to 34f, 78f to 66f)) drawCircle(Color(0xFF7C9A24).copy(alpha = .5f), 1.6f, Offset(x, y))
    stem(50f, 15f, 48f, 7f, 55f, 3f)
    leaf(53f, 11f, 24f, 8f)
    shine(38f, 34f, 14f, 7f, -65f)
    face(50f, 66f)
}

internal fun DrawScope.blueberry() = onCanvas {
    body(circle(50f, 54f, 41f), Color(0xFF9CB8FF), Color(0xFF4F74E3), Color(0xFF263C9C))
    val crown = Path().apply {
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) 19f else 9f
            val a = Math.toRadians(i * 36.0 - 90)
            val o = Offset(50f + r * cos(a).toFloat(), 22f + r * .55f * sin(a).toFloat())
            if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
        }
        close()
    }
    drawPath(crown, Color(0xFF1E2F80))
    drawPath(crown, Color(0xFF8DA6F5), style = Stroke(2.4f, join = StrokeJoin.Round))
    shine(24f, 42f)
    face(50f, 59f)
}

internal fun DrawScope.strawberry() = onCanvas {
    val p = blob {
        moveTo(50f, 22f); cubicTo(74f, 12f, 95f, 26f, 90f, 48f)
        cubicTo(86f, 72f, 62f, 96f, 50f, 96f); cubicTo(38f, 96f, 14f, 72f, 10f, 48f)
        cubicTo(5f, 26f, 26f, 12f, 50f, 22f)
    }
    body(p, Color(0xFFFF9AA8), Color(0xFFFF4C68), Color(0xFFCB1F45))
    for ((x, y) in listOf(22f to 44f, 34f to 36f, 66f to 36f, 79f to 44f, 28f to 64f, 73f to 64f, 40f to 80f, 60f to 80f, 50f to 89f)) {
        drawOval(Color(0xFFFFE08A), Offset(x - 1.6f, y - 2.6f), Size(3.2f, 5.2f))
    }
    for (a in listOf(-168f, -140f, -90f, -40f, -12f)) leaf(50f, 21f, if (a == -90f) 15f else 28f, a + if (a < -90f) -14f else 14f)
    face(50f, 56f)
}

internal fun DrawScope.watermelon() = onCanvas {
    val outer = circle(50f, 53f, 43f)
    body(outer, Color(0xFF7ED36B), Color(0xFF3FAE4C), Color(0xFF1D7A38))
    clipPath(outer) {
        for (x in listOf(8f, 30f, 70f, 92f)) {
            val bend = (x - 50f) * .55f
            val stripe = Path().apply {
                moveTo(50f + bend * .3f, 8f)
                for (i in 0..4) quadraticTo(x + (if (i % 2 == 0) 5f else -5f), 18f + i * 17f, 50f + (x - 50f) * (if (i < 4) .95f else .3f), 27f + i * 17f)
            }
            drawPath(stripe, Color(0xFF14602C), style = Stroke(6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    drawPath(outer, Color(0xFF14572A), style = Stroke(3.2f))
    stem(50f, 12f, 50f, 5f, 58f, 5f, 4.4f)
    shine(26f, 34f)
    drawOval(Color(0xFFA4E88C).copy(alpha = .85f), Offset(29f, 42f), Size(42f, 34f))
    face(50f, 57f)
}

internal fun DrawScope.pineapple() = onCanvas {
    for ((a, l) in listOf(-150f to 26f, -30f to 26f, -122f to 30f, -58f to 30f, -90f to 33f)) leaf(50f, 36f, l, a)
    val p = Path().apply { addOval(Rect(17f, 29f, 83f, 97f)) }
    body(p, Color(0xFFFFE680), Color(0xFFF9C130), Color(0xFFD98411))
    clipPath(p) {
        for (i in -4..8) {
            val x = i * 15f
            drawLine(Color(0xFFC97B12).copy(alpha = .55f), Offset(x, 26f), Offset(x + 72f, 98f), 2.2f)
            drawLine(Color(0xFFC97B12).copy(alpha = .55f), Offset(x + 60f, 26f), Offset(x - 12f, 98f), 2.2f)
        }
    }
    drawPath(p, Color(0xFFA9620C), style = Stroke(3.2f))
    drawOval(Color(0xFFFFE27A).copy(alpha = .92f), Offset(29f, 49f), Size(42f, 32f))
    shine(32f, 43f, 13f, 7f)
    face(50f, 63f)
}

internal fun DrawScope.kiwi() = onCanvas {
    body(circle(50f, 52f, 43f), Color(0xFFB98A54), Color(0xFF93683A), Color(0xFF6B4524))
    drawCircle(Brush.radialGradient(0f to Color(0xFFF7F8CF), .3f to Color(0xFFC9E668), .62f to Color(0xFF8CC63A), 1f to Color(0xFF6BAA26), center = Offset(50f, 52f), radius = 36f), 36f, Offset(50f, 52f))
    for (i in 0 until 16) rotate(i * 22.5f, Offset(50f, 52f)) {
        drawLine(Color(0xFFE6F3A2).copy(alpha = .6f), Offset(50f, 36f), Offset(50f, 20f), 1.6f)
        drawOval(Color(0xFF2B2A1C), Offset(48.2f, 25f), Size(3.6f, 6.4f))
    }
    drawOval(Color(0xFFF3F6C2), Offset(30f, 38f), Size(40f, 30f))
    face(50f, 52f, .92f)
}

internal fun DrawScope.coconut() = onCanvas {
    body(circle(50f, 53f, 43f), Color(0xFFB98058), Color(0xFF8B5A38), Color(0xFF573420))
    for ((x, y) in listOf(16f to 40f, 24f to 72f, 84f to 58f, 76f to 78f, 62f to 90f, 36f to 88f, 14f to 56f)) {
        drawLine(Color(0xFFD3A279).copy(alpha = .7f), Offset(x, y), Offset(x + 5, y + 6), 2f, StrokeCap.Round)
    }
    // Cracked shell cap showing the white flesh.
    val flesh = blob {
        moveTo(18f, 30f); lineTo(28f, 37f); lineTo(36f, 29f); lineTo(47f, 38f); lineTo(57f, 29f); lineTo(68f, 37f); lineTo(82f, 29f)
        cubicTo(70f, 2f, 30f, 2f, 18f, 30f)
    }
    drawPath(flesh, Brush.verticalGradient(listOf(Color.White, Color(0xFFE6EEF2)), 8f, 38f))
    drawPath(flesh, Color(0xFF4A2B19), style = Stroke(3f, join = StrokeJoin.Round))
    drawCircle(Color(0xFFFFE3C4).copy(alpha = .35f), 23f, Offset(50f, 63f))
    face(50f, 62f, ink = Color(0xFF2A150C))
}

internal fun DrawScope.peach() = onCanvas {
    val p = blob {
        moveTo(50f, 20f); cubicTo(72f, 8f, 95f, 26f, 93f, 54f)
        cubicTo(91f, 80f, 68f, 95f, 50f, 95f); cubicTo(32f, 95f, 9f, 80f, 7f, 54f)
        cubicTo(5f, 26f, 28f, 8f, 50f, 20f)
    }
    body(p, Color(0xFFFFE0B8), Color(0xFFFFB48E), Color(0xFFF2756B), Color(0xFFDD6A5F))
    drawPath(p, Brush.radialGradient(listOf(Color(0xFFFF5E6E).copy(alpha = .55f), Color.Transparent), Offset(84f, 66f), 44f))
    drawPath(Path().apply { moveTo(50f, 20f); cubicTo(40f, 28f, 38f, 36f, 40f, 44f) }, Color(0xFFD9645C), style = Stroke(3f, cap = StrokeCap.Round))
    stem(50f, 21f, 49f, 13f, 53f, 8f)
    leaf(52f, 16f, 30f, -10f)
    leaf(50f, 17f, 24f, 200f)
    shine(24f, 42f)
    face(50f, 63f)
}

internal fun DrawScope.dragonfruit() = onCanvas {
    // Scales first, so that the body covers their roots.
    for ((x, y, a) in listOf(Triple(20f, 34f, 205f), Triple(80f, 34f, -25f), Triple(12f, 58f, 178f), Triple(88f, 58f, 2f), Triple(24f, 80f, 150f), Triple(76f, 80f, 30f))) {
        rotate(a, Offset(x, y)) {
            val s = blob { moveTo(x - 9f, y - 10f); quadraticTo(x + 8f, y - 6f, x + 15f, y); quadraticTo(x + 4f, y + 8f, x - 9f, y + 9f) }
            drawPath(s, Color(0xFF9AD850)); drawPath(s, Color(0xFF4F9430), style = Stroke(2.4f, join = StrokeJoin.Round))
        }
    }
    for (a in listOf(-125f, -55f, -90f)) leaf(50f, 22f, 19f, a)
    val p = Path().apply { addOval(Rect(14f, 15f, 86f, 96f)) }
    body(p, Color(0xFFFF9AD0), Color(0xFFF0459F), Color(0xFFB81777))
    for ((x, y) in listOf(33f to 34f, 63f to 30f, 34f to 80f, 66f to 80f)) {
        val s = blob { moveTo(x - 7f, y + 5f); quadraticTo(x - 2f, y - 7f, x + 2f, y - 9f); quadraticTo(x + 7f, y - 2f, x + 7f, y + 5f) }
        drawPath(s, Color(0xFFB6E36A)); drawPath(s, Color(0xFF9C1566), style = Stroke(1.8f, join = StrokeJoin.Round))
    }
    shine(27f, 44f, 14f, 7f, -60f)
    face(50f, 58f)
}

internal fun DrawScope.avocado() = onCanvas {
    val p = blob {
        moveTo(50f, 5f); cubicTo(70f, 5f, 72f, 28f, 80f, 44f)
        cubicTo(96f, 72f, 78f, 97f, 50f, 97f); cubicTo(22f, 97f, 4f, 72f, 20f, 44f)
        cubicTo(28f, 28f, 30f, 5f, 50f, 5f)
    }
    body(p, Color(0xFF6BA84E), Color(0xFF3F7D3A), Color(0xFF234F27))
    scale(.82f, .84f, Offset(50f, 54f)) {
        drawPath(p, Brush.verticalGradient(listOf(Color(0xFFC6DE72), Color(0xFFF3F1B4)), 5f, 70f))
    }
    face(50f, 38f, .8f)
    body(circle(50f, 71f, 16f), Color(0xFFC98A56), Color(0xFF9A5F36), Color(0xFF6D3E20))
    shine(44f, 65f, 9f, 5f)
}

internal fun DrawScope.cherries() = onCanvas {
    stem(30f, 52f, 36f, 24f, 62f, 9f, 4.4f)
    stem(71f, 56f, 72f, 28f, 62f, 9f, 4.4f)
    leaf(62f, 10f, 32f, 172f)
    body(circle(71f, 71f, 23f), Color(0xFFFF7C8E), Color(0xFFD3214A), Color(0xFF87102F))
    shine(63f, 60f, 9f, 5f)
    body(circle(31f, 66f, 27f), Color(0xFFFF7C8E), Color(0xFFD3214A), Color(0xFF87102F))
    shine(20f, 53f, 11f, 6f)
    face(31f, 68f, .78f)
    face(72f, 73f, .62f)
}

/** Hidden items look alike until they reach the top. */
internal fun DrawScope.mysteryItem() = onCanvas {
    val p = Path().apply { addOval(Rect(9f, 9f, 91f, 91f)) }
    body(p, Color(0xFFB9A6D9), Color(0xFF8772B5), Color(0xFF55437F))
    val q = Path().apply { moveTo(37f, 40f); cubicTo(37f, 22f, 64f, 22f, 64f, 39f); cubicTo(64f, 50f, 50f, 50f, 50f, 61f) }
    drawPath(q, Color.White, style = Stroke(8f, cap = StrokeCap.Round))
    drawCircle(Color.White, 4.8f, Offset(50f, 74f))
    shine(26f, 32f)
}
