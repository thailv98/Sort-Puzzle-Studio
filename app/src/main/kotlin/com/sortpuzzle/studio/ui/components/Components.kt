package com.sortpuzzle.studio.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.audio.Sfx
import com.sortpuzzle.studio.game.WorldSpec
import com.sortpuzzle.studio.ui.theme.GameColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Plays a sound effect if the player has sound switched on. */
val LocalSfx = staticCompositionLocalOf<(sfx: Sfx, rate: Float) -> Unit> { { _, _ -> } }

private fun Color.shade(amount: Float) = lerp(this, Color.Black, amount)
private fun Color.tint(amount: Float) = lerp(this, Color.White, amount)

/** The game's signature button: a glossy cap on a darker base that sinks when pressed. */
@Composable
fun ChunkyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = GameColors.Green,
    enabled: Boolean = true,
    corner: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val sfx = LocalSfx.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateDpAsState(if (pressed) 1.dp else 5.dp, label = "depth")
    val face = if (enabled) color else GameColors.Disabled
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) { sfx(Sfx.TAP, 1f); onClick() }
            .background(face.shade(.32f), shape)
            .padding(bottom = 5.dp),
        propagateMinConstraints = true,
    ) {
        Row(
            Modifier
                .offset { IntOffset(0, (5.dp - depth).roundToPx()) }
                .background(Brush.verticalGradient(listOf(face.tint(.28f), face)), shape)
                .border(2.dp, Color.White.copy(alpha = .45f), shape)
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides Color.White,
                LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(
                    shadow = Shadow(face.shade(.45f), Offset(0f, 3f), 1f), textAlign = TextAlign.Center,
                ),
            ) { content() }
        }
    }
}

@Composable
fun TextButtonChunky(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = GameColors.Green,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) = ChunkyButton(onClick, modifier.heightIn(min = 54.dp), color, enabled) {
    if (icon != null) {
        Icon(icon, null, Modifier.size(24.dp))
        Spacer(Modifier.size(8.dp))
    }
    Text(text)
}

@Composable
fun IconChunky(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = GameColors.Orange,
    enabled: Boolean = true,
    badge: Boolean = false,
) = Box(modifier) {
    ChunkyButton(
        onClick,
        Modifier.size(50.dp, 54.dp).semantics { contentDescription = label },
        color, enabled, corner = 16.dp, contentPadding = PaddingValues(0.dp),
    ) { Icon(icon, null, Modifier.size(28.dp)) }
    if (badge) {
        Box(
            Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(16.dp)
                .background(GameColors.Red, CircleShape).border(2.dp, Color.White, CircleShape),
        )
    }
}

/** Cream card with a caramel edge; the base of every list row and dialog. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .shadow(6.dp, shape)
            .background(Brush.verticalGradient(listOf(GameColors.Cream, GameColors.CreamDeep)), shape)
            .border(3.dp, GameColors.PanelEdge, shape)
            .padding(padding),
        content = content,
    )
}

/** Dark translucent capsule used for counters on top of the scenery. */
@Composable
fun Pill(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .heightIn(min = 36.dp)
            .background(Color(0xA63B2110), CircleShape)
            .border(1.5.dp, Color(0x66FFFFFF), CircleShape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides Color.White,
            LocalTextStyle provides MaterialTheme.typography.titleMedium,
        ) { content() }
    }
}

@Composable
fun CoinIcon(size: Dp, modifier: Modifier = Modifier) = Canvas(modifier.size(size)) {
    val r = this.size.minDimension / 2
    drawCircle(GameColors.GoldDeep, r)
    drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFE680), GameColors.Gold)), r * .88f)
    drawCircle(GameColors.GoldDeep, r * .64f, style = Stroke(r * .1f))
    drawPath(starPath(center, r * .44f), GameColors.GoldDeep)
}

@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.a11y_coins, coins)
    Pill(modifier.clearAndSetSemantics { contentDescription = label }) {
        CoinIcon(22.dp)
        Text(coins.toString())
    }
}

fun starPath(center: Offset, radius: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * .52f
        val a = -PI / 2 + i * PI / 5
        val x = center.x + (r * cos(a)).toFloat()
        val y = center.y + (r * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

fun DrawScope.drawStar(center: Offset, radius: Float, filled: Boolean) {
    val path = starPath(center, radius)
    val stroke = Stroke(radius * .24f, join = StrokeJoin.Round)
    if (filled) {
        drawPath(path, GameColors.GoldDeep, style = stroke)
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFFF0A0), GameColors.Gold), center.y - radius, center.y + radius))
    } else {
        drawPath(path, Color(0xFF8C6F55).copy(alpha = .55f), style = stroke)
        drawPath(path, Color(0xFFD9C3A3).copy(alpha = .85f))
    }
}

@Composable
fun StarIcon(size: Dp, modifier: Modifier = Modifier, filled: Boolean = true) =
    Canvas(modifier.size(size)) { drawStar(center.copy(y = center.y + this.size.height * .03f), this.size.minDimension * .42f, filled) }

@Composable
fun StarRow(stars: Int, size: Dp, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.a11y_stars, stars)
    Row(modifier.clearAndSetSemantics { contentDescription = label }) { repeat(3) { StarIcon(size, filled = it < stars) } }
}

/** Headline with a solid outline, readable on any scenery. */
@Composable
fun OutlinedTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineLarge,
    fill: Color = Color.White,
    outline: Color = GameColors.Ink,
    strokeWidth: Dp = 7.dp,
) {
    val strokePx = with(LocalDensity.current) { strokeWidth.toPx() }
    val centered = style.copy(textAlign = TextAlign.Center)
    Box(modifier.semantics(mergeDescendants = true) { heading() }) {
        Text(
            text, Modifier.clearAndSetSemantics { },
            style = centered.copy(color = outline, drawStyle = Stroke(strokePx, join = StrokeJoin.Round)),
        )
        Text(text, style = centered.copy(color = fill))
    }
}

/** Full-screen scenery of a world. Rendered once at reduced size: it is soft-edged art anyway. */
@Composable
fun WorldBackground(world: WorldSpec, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.fillMaxSize().drawWithCache {
            val scale = .6f
            val w = (size.width * scale).roundToInt().coerceAtLeast(1)
            val h = (size.height * scale).roundToInt().coerceAtLeast(1)
            val image = ImageBitmap(w, h)
            CanvasDrawScope().draw(this, LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat()), world.paintBackground)
            val target = IntSize(size.width.roundToInt(), size.height.roundToInt())
            onDrawBehind { drawImage(image, dstSize = target, filterQuality = FilterQuality.Medium) }
        },
        content = content,
    )
}

/** Common frame of all menu screens: scenery, back button, title, coins and centred content. */
@Composable
fun MenuScreen(
    title: String,
    world: WorldSpec,
    onBack: () -> Unit,
    coins: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    WorldBackground(world) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(vertical = 10.dp)) {
                IconChunky(GameIcons.Back, stringResource(R.string.back), onBack)
                OutlinedTitle(title, Modifier.align(Alignment.Center).padding(horizontal = 58.dp), MaterialTheme.typography.headlineSmall)
                if (coins != null) CoinPill(coins, Modifier.align(Alignment.CenterEnd))
            }
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, content = content)
        }
    }
}

/** Modal card. Back and taps outside call [onDismiss]; pass null for dialogs that need an answer. */
@Composable
fun GameDialog(
    title: String,
    onDismiss: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) = Dialog(
    onDismissRequest = { onDismiss?.invoke() },
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(GameColors.Scrim)
            .pointerInput(onDismiss) { detectTapGestures { onDismiss?.invoke() } }
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        // The panel swallows taps so that touching it does not close the dialog.
        Panel(Modifier.widthIn(max = 380.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }, padding = 0.dp) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    title, Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall, color = GameColors.Ink, textAlign = TextAlign.Center,
                )
                content()
            }
        }
    }
}

@Composable
fun GameProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = GameColors.Green) {
    Box(
        modifier.height(14.dp).background(Color(0x33885522), CircleShape).drawWithCache {
            val width = size.width * fraction.coerceIn(0f, 1f)
            onDrawBehind {
                if (width > 0f) {
                    drawRoundRect(
                        Brush.verticalGradient(listOf(color.tint(.4f), color)),
                        size = Size(width.coerceAtLeast(size.height), size.height),
                        cornerRadius = CornerRadius(size.height / 2),
                    )
                }
            }
        },
    )
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) = Box(modifier.fillMaxSize(), Alignment.Center) {
    val label = stringResource(R.string.loading)
    CircularProgressIndicator(Modifier.semantics { contentDescription = label }, color = GameColors.Orange, strokeWidth = 6.dp)
}

@Composable
fun ErrorState(message: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier) =
    Box(modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
        Panel(Modifier.widthIn(max = 380.dp)) {
            Text(message, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = GameColors.Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            TextButtonChunky(actionLabel, onAction, Modifier.align(Alignment.CenterHorizontally))
        }
    }
