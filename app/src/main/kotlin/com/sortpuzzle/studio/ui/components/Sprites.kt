package com.sortpuzzle.studio.ui.components

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.sortpuzzle.studio.game.ContainerStyle
import com.sortpuzzle.studio.game.GameDefinition
import com.sortpuzzle.studio.game.LocalGame
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Rasterises the vector art once per size. A board redraws every animated frame, and blitting
 * bitmaps is far cheaper than replaying dozens of gradient paths per item.
 */
class SpriteSheet(private val game: GameDefinition) {
    private data class Key(val kind: Any, val width: Int, val height: Int)

    private val cache = object : LruCache<Key, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: Key, value: ImageBitmap) = value.width * value.height * 4
    }

    fun item(type: Int, px: Int): ImageBitmap = render(type, px, px, game.items[type].paint)

    fun hiddenItem(px: Int): ImageBitmap = render("hidden", px, px, game.paintHiddenItem)

    /** Container art overflows its body a little, so each sprite carries a transparent margin. */
    fun container(style: ContainerStyle, body: IntSize, base: Float, front: Boolean): ImageBitmap {
        val margin = containerMargin(body.width)
        return render(style.id to front, body.width + margin * 2, body.height + margin * 2) {
            translate(margin.toFloat(), margin.toFloat()) {
                val inner = Size(body.width.toFloat(), body.height.toFloat())
                val scope = this
                CanvasDrawScope().draw(scope, scope.layoutDirection, scope.drawContext.canvas, inner) {
                    with(style.painter) { if (front) front(base) else back() }
                }
            }
        }
    }

    fun containerMargin(bodyWidth: Int): Int = ceil(bodyWidth * .12f).toInt()

    private fun render(kind: Any, width: Int, height: Int, paint: DrawScope.() -> Unit): ImageBitmap {
        val key = Key(kind, width.coerceAtLeast(1), height.coerceAtLeast(1))
        cache.get(key)?.let { return it }
        val bitmap = ImageBitmap(key.width, key.height)
        CanvasDrawScope().draw(
            Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(key.width.toFloat(), key.height.toFloat()), paint,
        )
        cache.put(key, bitmap)
        return bitmap
    }

    private companion object {
        const val CACHE_BYTES = 24 * 1024 * 1024
    }
}

val LocalSprites = staticCompositionLocalOf<SpriteSheet> { error("SpriteSheet not provided") }

/** A catalogue item with its name as the accessibility label, or decorative when [described] is false. */
@Composable
fun ItemImage(type: Int, size: Dp, modifier: Modifier = Modifier, described: Boolean = false) {
    val px = with(LocalDensity.current) { size.toPx().roundToInt() }
    val sprites = LocalSprites.current
    Image(
        bitmap = remember(sprites, type, px) { sprites.item(type, px) },
        contentDescription = if (described) stringResource(LocalGame.current.items[type].name) else null,
        modifier = modifier.size(size),
    )
}

@Composable
fun HiddenItemImage(size: Dp, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { size.toPx().roundToInt() }
    val sprites = LocalSprites.current
    Image(remember(sprites, px) { sprites.hiddenItem(px) }, null, modifier.size(size))
}

/** An empty container in the given style; [content] is laid over it. */
@Composable
fun ContainerImage(
    style: ContainerStyle,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val sprites = LocalSprites.current
    fun layer(front: Boolean) = Modifier.drawWithCache {
        val body = IntSize(size.width.roundToInt(), size.height.roundToInt())
        val image = sprites.container(style, body, size.width * .24f, front)
        val margin = sprites.containerMargin(body.width).toFloat()
        onDrawBehind { drawImage(image, topLeft = Offset(-margin, -margin)) }
    }
    Box(modifier.size(width, height)) {
        Box(Modifier.size(width, height).then(layer(front = false)))
        content()
        Box(Modifier.size(width, height).then(layer(front = true)))
    }
}

