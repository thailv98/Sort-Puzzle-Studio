package com.sortpuzzle.studio.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.sortpuzzle.engine.GameState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Position of one item, travelling from [from] to [to] as [progress] runs from 0 to 1. */
@Stable
class ItemMotion(start: Offset) {
    private var from by mutableStateOf(start)
    private var to by mutableStateOf(start)
    private var peak by mutableStateOf<Float?>(null)
    val progress = Animatable(1f)

    val target: Offset get() = to
    val moving: Boolean get() = progress.value < 1f

    fun position(): Offset {
        val t = progress.value
        val top = peak ?: return from + (to - from) * t
        // Quadratic curve whose control point lies above both baskets.
        val control = Offset((from.x + to.x) / 2, top)
        val u = 1 - t
        return Offset(
            u * u * from.x + 2 * u * t * control.x + t * t * to.x,
            u * u * from.y + 2 * u * t * control.y + t * t * to.y,
        )
    }

    /** A brief squash as the item lands. */
    fun squash(): Float {
        val t = progress.value
        return if (t in .8f..<1f) 1f - .14f * sin((t - .8f) / .2f * PI.toFloat()) else 1f
    }

    suspend fun place(position: Offset) {
        from = position; to = position; peak = null
        progress.snapTo(1f)
    }

    suspend fun travel(target: Offset, arcTop: Float?, delayMillis: Int) {
        from = position(); to = target; peak = arcTop
        progress.snapTo(0f)
        if (arcTop != null) progress.animateTo(1f, tween(300, delayMillis, FastOutSlowInEasing))
        else progress.animateTo(1f, spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow))
        progress.snapTo(1f)
    }
}

private class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, val radius: Float, val color: Color, var life: Float)

/** Everything on the board that moves. Read only while drawing, so animation never recomposes. */
@Stable
class BoardAnimator(private val scope: CoroutineScope) {
    private val motions = HashMap<Int, ItemMotion>()
    private val jobs = HashMap<Int, Job>()
    private val shakes = HashMap<Int, Animatable<Float, *>>()
    private val particles = ArrayList<Particle>()
    private var particleJob: Job? = null
    private var frame by mutableIntStateOf(0)
    private var layout: BoardLayout? = null

    fun motion(itemId: Int): ItemMotion? = motions[itemId]

    /** Sends every item to its slot. New boards and layout changes jump; moves are animated. */
    fun sync(layout: BoardLayout, state: GameState) {
        val animate = this.layout === layout
        this.layout = layout
        val present = HashSet<Int>()
        state.containers.forEachIndexed { index, container ->
            var order = 0
            container.items.forEachIndexed { slot, item ->
                present += item.id
                val target = layout.slot(index, slot)
                val motion = motions[item.id]
                when {
                    motion == null -> motions[item.id] = ItemMotion(target)
                    motion.target == target -> Unit
                    !animate -> start(item.id) { motion.place(target) }
                    else -> {
                        val delay = order++ * 45
                        val arc = minOf(motion.position().y, target.y, layout.bodies[index].top) - layout.itemSize * 1.3f
                        val dropped = dragReleased.contains(item.id)
                        start(item.id) { motion.travel(target, if (dropped) null else arc, if (dropped) 0 else delay) }
                    }
                }
            }
        }
        dragReleased.clear()
        motions.keys.retainAll(present)
    }

    private val dragReleased = HashSet<Int>()

    /** Freezes dragged items under the finger so that the next movement starts there. */
    fun release(itemPositions: Map<Int, Offset>) {
        itemPositions.forEach { (id, position) ->
            val motion = motions[id] ?: return@forEach
            dragReleased += id
            start(id) { motion.place(position) }
        }
    }

    fun returnHome(layout: BoardLayout, state: GameState, container: Int) {
        state.containers[container].items.forEachIndexed { slot, item ->
            if (item.id in dragReleased) {
                val motion = motions.getValue(item.id)
                start(item.id) { motion.travel(layout.slot(container, slot), null, 0) }
            }
        }
        dragReleased.clear()
    }

    private fun start(id: Int, block: suspend () -> Unit) {
        jobs[id]?.cancel()
        // Undispatched: the first frame already draws the item at its new starting point.
        jobs[id] = scope.launch(start = CoroutineStart.UNDISPATCHED) { block() }
    }

    fun shakeOffset(container: Int): Float = shakes[container]?.value ?: 0f

    fun shake(container: Int) {
        val shake = Animatable(0f)
        shakes[container] = shake
        frame++
        scope.launch {
            for (x in floatArrayOf(-.12f, .11f, -.08f, .06f, 0f)) shake.animateTo(x, tween(48))
        }
    }

    fun burst(center: Offset, color: Color, itemSize: Float, count: Int = 34) {
        repeat(count) {
            val angle = Random.nextFloat() * 2 * PI.toFloat()
            val speed = itemSize * (2f + Random.nextFloat() * 5f)
            particles += Particle(
                center.x, center.y, cos(angle) * speed, sin(angle) * speed - itemSize * 3f,
                itemSize * (.05f + Random.nextFloat() * .08f),
                if (it % 4 == 0) Color.White else if (it % 4 == 1) Color(0xFFFFD84A) else color,
                1f,
            )
        }
        if (particleJob?.isActive == true) return
        particleJob = scope.launch {
            var last = withFrameNanos { it }
            while (particles.isNotEmpty()) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1e9f).coerceAtMost(.05f)
                last = now
                particles.forEach {
                    it.x += it.vx * dt; it.y += it.vy * dt; it.vy += itemSize * 16f * dt; it.life -= dt * 1.25f
                }
                particles.removeAll { it.life <= 0f }
                frame++
            }
        }
    }

    fun forEachParticle(draw: (x: Float, y: Float, radius: Float, color: Color) -> Unit) {
        frame // Subscribes the draw pass to particle updates.
        particles.forEach { draw(it.x, it.y, it.radius, it.color.copy(alpha = it.life.coerceIn(0f, 1f))) }
    }
}
