package com.sortpuzzle.studio.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.audio.Sfx
import com.sortpuzzle.studio.data.LevelsState
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.monetization.AdsManager
import com.sortpuzzle.studio.ui.Result
import com.sortpuzzle.studio.ui.components.CoinIcon
import com.sortpuzzle.studio.ui.components.GameIcons
import com.sortpuzzle.studio.ui.components.LocalSfx
import com.sortpuzzle.studio.ui.components.OutlinedTitle
import com.sortpuzzle.studio.ui.components.Panel
import com.sortpuzzle.studio.ui.components.StarIcon
import com.sortpuzzle.studio.ui.components.TextButtonChunky
import com.sortpuzzle.studio.ui.components.WorldBackground
import com.sortpuzzle.studio.ui.theme.GameColors
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

/** @param onNext receives the level to play next, or null after the very last one. */
@Composable
fun ResultScreen(
    result: Result,
    menu: MenuViewModel,
    ads: AdsManager,
    onNext: (Int?) -> Unit,
    onHome: () -> Unit,
) {
    val game = LocalGame.current
    val manager = (menu.levels.collectAsStateWithLifecycle().value as? LevelsState.Ready)?.manager
    val world = game.world(manager?.level(result.level)?.world ?: game.worlds.first().id)
    val next = manager?.next(result.level)
    val adReady by ads.rewardedReady.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val sfx = LocalSfx.current
    var doubled by rememberSaveable { mutableStateOf(false) }
    var celebrated by rememberSaveable { mutableStateOf(false) }

    val stars = remember { List(3) { Animatable(if (celebrated) 1f else 0f) } }
    LaunchedEffect(Unit) {
        if (celebrated) return@LaunchedEffect
        celebrated = true
        delay(250)
        repeat(result.stars) { i ->
            sfx(Sfx.STAR, 1f + i * .12f)
            stars[i].animateTo(1f, spring(dampingRatio = .45f, stiffness = Spring.StiffnessMedium))
        }
    }
    BackHandler(onBack = onHome)

    WorldBackground(world) {
        Confetti(game.items.map { it.accent })
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), Alignment.Center) {
            Column(
                Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTitle(
                    stringResource(when (result.stars) { 3 -> R.string.result_3; 2 -> R.string.result_2; else -> R.string.result_1 }),
                    Modifier.testTag("result"), MaterialTheme.typography.displayMedium, fill = GameColors.Gold, strokeWidth = 10.dp,
                )
                OutlinedTitle(stringResource(R.string.level_complete, result.level), style = MaterialTheme.typography.titleLarge, strokeWidth = 5.dp)
                val starLabel = stringResource(R.string.a11y_stars, result.stars)
                Row(Modifier.clearAndSetSemantics { contentDescription = starLabel }) {
                    repeat(3) { i ->
                        Box(Modifier.offset(y = if (i == 1) (-10).dp else 6.dp)) {
                            StarIcon(96.dp, filled = false)
                            StarIcon(96.dp, modifier = Modifier.graphicsLayer {
                                val s = stars[i].value
                                scaleX = s; scaleY = s; rotationZ = (1f - s) * -90f; alpha = s.coerceIn(0f, 1f)
                            })
                        }
                    }
                }
                Panel(Modifier.fillMaxWidth(), padding = 18.dp) {
                    ResultLine(stringResource(R.string.score)) {
                        Text("${result.points}", color = GameColors.Ink, style = MaterialTheme.typography.titleLarge)
                    }
                    ResultLine(stringResource(R.string.moves)) {
                        Text("${result.moves}", color = GameColors.Ink, style = MaterialTheme.typography.titleLarge)
                    }
                    ResultLine(stringResource(R.string.reward)) {
                        CoinIcon(26.dp)
                        Text("+${if (doubled) result.coins * 2 else result.coins}", color = GameColors.GoldDeep, style = MaterialTheme.typography.titleLarge)
                    }
                    if (result.isBest) Text(
                        stringResource(R.string.new_best), Modifier.align(Alignment.CenterHorizontally),
                        color = GameColors.Red, style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (adReady && !doubled && activity != null) TextButtonChunky(
                    stringResource(R.string.double_coins),
                    {
                        ads.showRewarded(activity) { earned ->
                            if (earned) {
                                doubled = true
                                menu.grantCoins(result.coins)
                                sfx(Sfx.COIN, 1f)
                            }
                        }
                    },
                    Modifier.fillMaxWidth().testTag("double"), GameColors.Purple, GameIcons.Video,
                )
                if (next != null) TextButtonChunky(stringResource(R.string.next_level), { onNext(next.id) }, Modifier.fillMaxWidth().testTag("next"), icon = GameIcons.Play)
                else if (manager != null) {
                    OutlinedTitle(stringResource(R.string.campaign_done), style = MaterialTheme.typography.titleLarge, strokeWidth = 5.dp)
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    TextButtonChunky(stringResource(R.string.replay), { onNext(result.level) }, Modifier.weight(1f).testTag("replay"), GameColors.Orange, GameIcons.Restart)
                    TextButtonChunky(stringResource(R.string.home), onHome, Modifier.weight(1f).testTag("home"), GameColors.Blue, GameIcons.Home)
                }
            }
        }
    }
}

@Composable
private fun ResultLine(label: String, value: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label, color = GameColors.InkSoft, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { value() }
    }

private class Flake(random: Random, colors: Int) {
    val x = random.nextFloat()
    val delay = random.nextFloat() * 1.2f
    val speed = .28f + random.nextFloat() * .3f
    val sway = random.nextFloat() * 6f
    val spin = 120f + random.nextFloat() * 360f
    val size = .012f + random.nextFloat() * .014f
    val color = random.nextInt(colors)
}

/** One shower of paper confetti; the frame loop ends as soon as the last flake is gone. */
@Composable
private fun Confetti(colors: List<Color>) {
    val flakes = remember { Random(7).let { random -> List(90) { Flake(random, colors.size) } } }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (time < 5.5f) time = (withFrameNanos { it } - start) / 1e9f
    }
    Canvas(Modifier.fillMaxSize()) {
        flakes.forEach { f ->
            val t = time - f.delay
            val y = t * f.speed * size.height * (1f + t * .1f) - size.height * .05f
            if (t <= 0f || y > size.height) return@forEach
            val s = f.size * size.minDimension * 1.6f
            val at = Offset(f.x * size.width + sin(t * 2f + f.sway) * s * 2f, y)
            rotate(t * f.spin, at) { drawRect(colors[f.color], at - Offset(s / 2, s / 4), Size(s, s * .55f)) }
        }
    }
}
