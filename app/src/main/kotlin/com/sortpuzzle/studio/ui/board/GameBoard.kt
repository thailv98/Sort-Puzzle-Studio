package com.sortpuzzle.studio.ui.board

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sortpuzzle.engine.Container
import com.sortpuzzle.engine.GameState
import com.sortpuzzle.engine.Move
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.game.ContainerStyle
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.ui.components.GameIcons
import com.sortpuzzle.studio.ui.components.LocalSprites
import com.sortpuzzle.studio.ui.components.SpriteSheet
import com.sortpuzzle.studio.ui.components.drawStar
import com.sortpuzzle.studio.ui.theme.GameColors
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

sealed interface BoardEffect {
    data class Shake(val container: Int) : BoardEffect
    data class Burst(val container: Int, val type: Int) : BoardEffect
}

private class Drag(val container: Int, val itemIds: List<Int>, start: Offset) {
    var pointer by mutableStateOf(start)

    /** Held above the finger so that it stays visible. */
    fun position(order: Int, itemSize: Float) =
        Offset(pointer.x - itemSize / 2, pointer.y - itemSize * 1.15f + (itemIds.size - 1 - order) * itemSize * BoardLayout.STEP)
}

/**
 * The playing field. Draws the whole board on one canvas from cached sprites; state comes in, and
 * taps and drags go out. Knows nothing about rules.
 *
 * @param onDragStart returns how many items may be lifted (0 refuses the drag).
 * @param onDrop returns whether the drop was accepted.
 */
@Composable
fun GameBoard(
    state: GameState,
    selected: Int?,
    hint: Move?,
    style: ContainerStyle,
    effects: Flow<BoardEffect>,
    onTap: (Int) -> Unit,
    onDragStart: (Int) -> Int,
    onDrop: (from: Int, to: Int?) -> Boolean,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val capacities = state.containers.map { it.capacity }
        val maxItem = with(LocalDensity.current) { 84.dp.toPx() }
        val layout = remember(width, height, capacities) { BoardLayout.compute(width, height, capacities, maxItem) }

        val scope = rememberCoroutineScope()
        val animator = remember { BoardAnimator(scope) }
        // Applied before this frame is drawn, so items never flash at their destination.
        DisposableEffect(layout, state) {
            animator.sync(layout, state)
            onDispose { }
        }

        val game = LocalGame.current
        val currentState by rememberUpdatedState(state)
        val currentLayout by rememberUpdatedState(layout)
        LaunchedEffect(effects) {
            effects.collect { effect ->
                when (effect) {
                    is BoardEffect.Shake -> animator.shake(effect.container)
                    is BoardEffect.Burst -> currentLayout.bodies.getOrNull(effect.container)?.let {
                        animator.burst(Offset(it.center.x, it.top + it.height * .35f), game.items[effect.type].accent, currentLayout.itemSize)
                    }
                }
            }
        }

        var drag by remember { mutableStateOf<Drag?>(null) }
        val tap by rememberUpdatedState(onTap)
        val dragStart by rememberUpdatedState(onDragStart)
        val drop by rememberUpdatedState(onDrop)
        val lift = animateFloatAsState(if (selected != null) 1f else 0f, tween(140), label = "lift")
        // Keeps the last selection while it sinks back into the basket.
        val lifted = remember { mutableStateOf<Int?>(null) }
        if (selected != null) lifted.value = selected
        val pulse = if (hint != null) pulse() else null

        val sprites = LocalSprites.current
        val art = BoardArt(
            sprites = sprites,
            style = style,
            lock = rememberVectorPainter(GameIcons.Lock),
            hand = rememberVectorPainter(GameIcons.Hand),
            text = rememberTextMeasurer(),
            textStyle = MaterialTheme.typography.titleLarge,
        )

        Canvas(
            Modifier.fillMaxSize().testTag("board").pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val origin = currentLayout.containerAt(down.position)
                    val beyondSlop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    if (beyondSlop == null) {
                        val released = currentEvent.changes.none { it.pressed }
                        if (released && origin != null) tap(origin)
                        return@awaitEachGesture
                    }
                    val count = origin?.let(dragStart) ?: 0
                    if (origin == null || count == 0) return@awaitEachGesture
                    val held = Drag(origin, currentState.containers[origin].items.takeLast(count).map { it.id }, beyondSlop.position)
                    drag = held
                    val completed = try {
                        drag(beyondSlop.id) { change ->
                            held.pointer = change.position
                            change.consume()
                        }
                    } finally {
                        val size = currentLayout.itemSize
                        animator.release(held.itemIds.mapIndexed { i, id -> id to held.position(i, size) }.toMap())
                        drag = null
                    }
                    val target = if (completed) {
                        currentLayout.containerAt(held.pointer) ?: currentLayout.containerAt(held.pointer - Offset(0f, currentLayout.itemSize))
                    } else null
                    if (!drop(origin, target)) animator.returnHome(currentLayout, currentState, origin)
                }
            },
        ) {
            val active = drag
            hint?.let { move ->
                val glow = pulse?.value ?: 0f
                drawGlow(layout.bodies[move.from], layout.itemSize, Color(0xFFFFE066), glow)
                drawGlow(layout.bodies[move.to], layout.itemSize, Color(0xFF8CF27A), glow)
            }
            state.containers.forEachIndexed { index, container ->
                translate(left = animator.shakeOffset(index) * layout.itemSize) {
                    drawContainer(art, layout, state, index, container, back = true)
                    container.items.forEachIndexed { slot, item ->
                        val motion = animator.motion(item.id)
                        val isDragged = active != null && item.id in active.itemIds
                        if (motion != null && !motion.moving && !isDragged) {
                            val raised = lifted.value == index && slot >= container.items.size - liftedCount(container)
                            val dy = if (raised) lift.value * layout.itemSize * .42f else 0f
                            drawItem(art, item.type, item.hidden, motion.position() - Offset(0f, dy), layout.itemSize, 1f)
                        }
                    }
                    drawContainer(art, layout, state, index, container, back = false)
                }
            }
            // Travelling items pass in front of every basket.
            state.containers.forEach { container ->
                container.items.forEach { item ->
                    val motion = animator.motion(item.id)
                    if (motion != null && motion.moving && active?.itemIds?.contains(item.id) != true) {
                        drawItem(art, item.type, item.hidden, motion.position(), layout.itemSize, motion.squash())
                    }
                }
            }
            if (active != null) {
                val byId = state.containers.getOrNull(active.container)?.items.orEmpty().associateBy { it.id }
                active.itemIds.forEachIndexed { order, id ->
                    byId[id]?.let { drawItem(art, it.type, it.hidden, active.position(order, layout.itemSize), layout.itemSize * 1.08f, 1f) }
                }
            }
            animator.forEachParticle { x, y, r, color -> drawCircle(color, r, Offset(x, y)) }
            if (hint != null && active == null) {
                val target = layout.bodies[if (selected == hint.from) hint.to else hint.from]
                drawHand(art.hand, target, layout.itemSize, pulse?.value ?: 0f)
            }
        }

        // Invisible nodes that give TalkBack and UI tests one element per basket.
        state.containers.forEachIndexed { index, container ->
            val cell = layout.cells[index]
            val label = describe(state, index, container)
            with(LocalDensity.current) {
                Box(
                    Modifier
                        .offset { IntOffset(cell.left.roundToInt(), cell.top.roundToInt()) }
                        .size(cell.width.toDp(), cell.height.toDp())
                        .testTag("container_$index")
                        .semantics {
                            contentDescription = label
                            role = Role.Button
                            this.selected = selected == index
                            onClick { tap(index); true }
                        },
                )
            }
        }
    }
}

private fun liftedCount(container: Container): Int {
    val top = container.top ?: return 0
    return container.items.asReversed().takeWhile { it.type == top.type && !it.hidden }.size
}

@Composable
private fun pulse(): State<Float> = rememberInfiniteTransition(label = "hint")
    .animateFloat(0f, 1f, infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse), label = "pulse")

@Composable
private fun describe(state: GameState, index: Int, container: Container): String {
    val game = LocalGame.current
    val hidden = stringResource(R.string.a11y_hidden_item)
    val names = game.items.map { stringResource(it.name) }
    val content = container.items.asReversed().joinToString { if (it.hidden) hidden else names[it.type] }
        .ifEmpty { stringResource(R.string.a11y_empty) }
    val traits = listOfNotNull(
        stringResource(R.string.a11y_complete).takeIf { state.isComplete(container) },
        if (state.isLocked(container)) stringResource(R.string.a11y_locked, container.unlockAfter - state.completedCount) else null,
        container.accepts?.let { stringResource(R.string.a11y_accepts, names[it]) },
        stringResource(R.string.a11y_output_only).takeIf { container.outputOnly },
    )
    return stringResource(R.string.a11y_container, index + 1, (traits + content).joinToString(". "))
}

private class BoardArt(
    val sprites: SpriteSheet,
    val style: ContainerStyle,
    val lock: VectorPainter,
    val hand: VectorPainter,
    val text: TextMeasurer,
    val textStyle: TextStyle,
)

private fun DrawScope.drawSprite(image: ImageBitmap, topLeft: Offset, width: Float, height: Float, alpha: Float = 1f) = drawImage(
    image,
    dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
    dstSize = IntSize(width.roundToInt(), height.roundToInt()),
    alpha = alpha,
    filterQuality = FilterQuality.Medium,
)

private fun DrawScope.drawItem(art: BoardArt, type: Int, hidden: Boolean, topLeft: Offset, size: Float, squash: Float) {
    val px = size.roundToInt()
    val image = if (hidden) art.sprites.hiddenItem(px) else art.sprites.item(type, px)
    val height = size * squash
    val width = size * (2f - squash)
    drawSprite(image, topLeft + Offset((size - width) / 2, size - height), width, height)
}

private fun DrawScope.drawContainer(
    art: BoardArt,
    layout: BoardLayout,
    state: GameState,
    index: Int,
    container: Container,
    back: Boolean,
) {
    val body = layout.bodies[index]
    val pixels = IntSize(body.width.roundToInt(), body.height.roundToInt())
    val margin = art.sprites.containerMargin(pixels.width)
    val image = art.sprites.container(art.style, pixels, layout.base, front = !back)
    if (back) {
        drawOval(Color(0x40301505), Offset(body.left - body.width * .06f, body.bottom - body.width * .1f), Size(body.width * 1.12f, body.width * .2f))
    }
    drawSprite(image, body.topLeft - Offset(margin.toFloat(), margin.toFloat()), image.width.toFloat(), image.height.toFloat())

    val label = container.accepts
    if (back) {
        // Ghosts show what a labelled basket is waiting for.
        if (label != null) for (slot in container.items.size until container.capacity) {
            drawSprite(art.sprites.item(label, layout.itemSize.roundToInt()), layout.slot(index, slot), layout.itemSize, layout.itemSize, alpha = .3f)
        }
        return
    }
    if (label != null) drawTag(body, GameColors.Cream) { centre, r ->
        drawSprite(art.sprites.item(label, (r * 1.7f).roundToInt()), centre - Offset(r * .85f, r * .85f), r * 1.7f, r * 1.7f)
    }
    if (container.outputOnly) {
        drawStripes(body)
        drawTag(body, GameColors.Orange) { centre, r ->
            for (dy in listOf(-.28f, .2f)) {
                val tip = centre + Offset(0f, dy * r - r * .12f)
                val stroke = r * .26f
                drawLine(Color.White, tip, tip + Offset(-r * .42f, r * .38f), stroke, StrokeCap.Round)
                drawLine(Color.White, tip, tip + Offset(r * .42f, r * .38f), stroke, StrokeCap.Round)
            }
        }
    }
    if (state.isLocked(container)) drawLock(art, body, container.unlockAfter - state.completedCount)
    if (state.isComplete(container)) {
        drawRoundRect(
            Color(0xFFFFD84A), body.topLeft - Offset(2f, 2f), Size(body.width + 4f, body.height + 4f),
            CornerRadius(body.width * .16f), Stroke(body.width * .06f), alpha = .9f,
        )
        drawStar(Offset(body.center.x, body.bottom - layout.base * .4f), body.width * .24f, filled = true)
    }
}

/** Round badge on the base of a container. */
private inline fun DrawScope.drawTag(body: Rect, color: Color, content: DrawScope.(centre: Offset, radius: Float) -> Unit) {
    val r = body.width * .23f
    val centre = Offset(body.center.x, body.bottom - r * .35f)
    drawCircle(GameColors.Ink, r * 1.12f, centre)
    drawCircle(color, r, centre)
    content(centre, r)
}

/** Red and white awning that marks "nothing goes in here". */
private fun DrawScope.drawStripes(body: Rect) {
    val n = 7
    val w = body.width * 1.1f / n
    val top = body.top - body.width * .1f
    val h = body.width * .17f
    for (i in 0 until n) {
        val x = body.left - body.width * .05f + i * w
        val color = if (i % 2 == 0) GameColors.Red else Color.White
        drawRect(color, Offset(x, top), Size(w + 1f, h))
        drawCircle(color, w / 2, Offset(x + w / 2, top + h))
    }
}

private fun DrawScope.drawLock(art: BoardArt, body: Rect, remaining: Int) {
    drawRoundRect(Color(0xB32B1A10), body.topLeft, body.size, CornerRadius(body.width * .16f))
    val size = minOf(body.width * .62f, body.height * .6f)
    val centre = body.center
    translate(centre.x - size / 2, centre.y - size * .75f) {
        with(art.lock) { draw(Size(size, size), colorFilter = ColorFilter.tint(GameColors.Gold)) }
    }
    val label = art.text.measure(remaining.toString(), art.textStyle.copy(color = Color.White))
    val badge = Offset(centre.x, centre.y + size * .5f)
    drawCircle(GameColors.Red, label.size.height * .52f, badge)
    drawText(label, topLeft = badge - Offset(label.size.width / 2f, label.size.height / 2f))
}

private fun DrawScope.drawGlow(body: Rect, itemSize: Float, color: Color, pulse: Float) {
    val spread = itemSize * (.1f + .07f * pulse)
    drawRoundRect(
        color, body.topLeft - Offset(spread, spread), Size(body.width + spread * 2, body.height + spread * 2),
        CornerRadius(body.width * .25f), alpha = .75f + .25f * pulse,
    )
    drawRoundRect(
        Color.White, body.topLeft - Offset(spread, spread), Size(body.width + spread * 2, body.height + spread * 2),
        CornerRadius(body.width * .25f), Stroke(itemSize * .05f),
    )
}

private fun DrawScope.drawHand(hand: VectorPainter, body: Rect, itemSize: Float, pulse: Float) {
    val size = itemSize * 1.05f
    translate(body.center.x - size * .3f, body.center.y - size * .1f + pulse * itemSize * .22f) {
        translate(itemSize * .04f, itemSize * .05f) {
            with(hand) { draw(Size(size, size), alpha = .45f, colorFilter = ColorFilter.tint(Color.Black)) }
        }
        with(hand) { draw(Size(size, size), colorFilter = ColorFilter.tint(Color.White)) }
    }
}
