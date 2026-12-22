package com.sortpuzzle.studio.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.data.Achievements
import com.sortpuzzle.studio.data.DailyRewards
import com.sortpuzzle.studio.data.LevelsState
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.ui.components.ChunkyButton
import com.sortpuzzle.studio.ui.components.CoinPill
import com.sortpuzzle.studio.ui.components.ContainerImage
import com.sortpuzzle.studio.ui.components.ErrorState
import com.sortpuzzle.studio.ui.components.GameIcons
import com.sortpuzzle.studio.ui.components.IconChunky
import com.sortpuzzle.studio.ui.components.ItemImage
import com.sortpuzzle.studio.ui.components.LoadingState
import com.sortpuzzle.studio.ui.components.OutlinedTitle
import com.sortpuzzle.studio.ui.components.Pill
import com.sortpuzzle.studio.ui.components.StarIcon
import com.sortpuzzle.studio.ui.components.WorldBackground
import com.sortpuzzle.studio.ui.theme.GameColors
import kotlinx.coroutines.delay

private const val SPLASH_MS = 1_100L

@Composable
fun SplashScreen(menu: MenuViewModel, onReady: (firstLaunch: Boolean) -> Unit) {
    val levels by menu.levels.collectAsStateWithLifecycle()
    val progress by menu.progress.collectAsStateWithLifecycle()
    val ready by rememberUpdatedState(onReady)
    val loaded = levels is LevelsState.Ready && progress != null
    if (loaded) LaunchedEffect(Unit) {
        delay(SPLASH_MS)
        ready(progress?.results.isNullOrEmpty() && progress?.session == null)
    }
    WorldBackground(LocalGame.current.worlds.first()) {
        if (levels is LevelsState.Failed) {
            ErrorState(stringResource(R.string.error_levels), stringResource(R.string.retry), menu::retryLevels)
            return@WorldBackground
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        ) {
            GameLogo(Modifier.testTag("splash"))
            FruitBowl(56.dp)
            CircularProgressIndicator(Modifier.size(36.dp), color = GameColors.Orange, strokeWidth = 5.dp)
        }
    }
}

@Composable
private fun GameLogo(modifier: Modifier = Modifier) {
    OutlinedTitle(
        stringResource(R.string.app_name), modifier.padding(horizontal = 16.dp),
        style = MaterialTheme.typography.displayMedium, outline = GameColors.Ink, fill = GameColors.Gold, strokeWidth = 11.dp,
    )
}

/** A brimming container with a few gently bobbing items: the game's emblem. */
@Composable
private fun FruitBowl(item: Dp, modifier: Modifier = Modifier) {
    val game = LocalGame.current
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob",
    )
    val placement = listOf(
        Triple(-1.15f, -.62f, 3), Triple(1.15f, -.62f, 7), Triple(0f, -1.12f, 0),
        Triple(-.62f, -.3f, 6), Triple(.62f, -.3f, 2), Triple(-1.32f, .1f, 1), Triple(1.32f, .1f, 9),
    )
    Box(modifier.size(item * 4.4f, item * 3.2f), Alignment.BottomCenter) {
        ContainerImage(game.containerStyles.first(), item * 3.9f, item * 1.7f) {
            placement.forEachIndexed { i, (x, y, type) ->
                ItemImage(
                    type, item * 1.25f,
                    Modifier.align(Alignment.Center).graphicsLayer {
                        val phase = if (i % 2 == 0) bob else 1f - bob
                        translationX = x * item.toPx()
                        translationY = (y - .62f + phase * .07f) * item.toPx()
                        rotationZ = (phase - .5f) * 8f
                    },
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    menu: MenuViewModel,
    onPlay: (level: Int) -> Unit,
    onWorlds: () -> Unit,
    onDaily: () -> Unit,
    onAchievements: () -> Unit,
    onShop: () -> Unit,
    onSettings: () -> Unit,
) {
    val progress = menu.progress.collectAsStateWithLifecycle().value
    val levels = menu.levels.collectAsStateWithLifecycle().value
    val game = LocalGame.current
    val next = (levels as? LevelsState.Ready)?.manager?.let { manager ->
        progress?.session?.levelId?.let(manager::level) ?: progress?.let { manager.nextToPlay(it.completedLevels) }
    }
    WorldBackground(game.world(next?.world ?: game.worlds.first().id)) {
        when {
            levels is LevelsState.Failed -> ErrorState(stringResource(R.string.error_levels), stringResource(R.string.retry), menu::retryLevels)
            progress == null || next == null -> LoadingState()
            else -> Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    CoinPill(progress.coins)
                    Pill { StarIcon(24.dp); Text("${progress.totalStars}") }
                    Spacer(Modifier.weight(1f))
                    IconChunky(GameIcons.Settings, stringResource(R.string.settings), onSettings, color = GameColors.Blue)
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                    val wide = maxWidth > maxHeight * 1.4f
                    // Whatever height the logo and buttons leave over goes to the emblem.
                    val taken = if (wide) 80.dp else 264.dp
                    val item = minOf(maxWidth / (if (wide) 10f else 5f), (maxHeight - taken) / 3.2f).coerceIn(24.dp, 88.dp)
                    val spacing = Arrangement.spacedBy(if (item < 50.dp) 10.dp else 20.dp)
                    if (wide) Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                        Column(verticalArrangement = spacing, horizontalAlignment = Alignment.CenterHorizontally) { GameLogo(); FruitBowl(item) }
                        Column(Modifier.widthIn(max = 300.dp), spacing, Alignment.CenterHorizontally) { MainButtons(next.id, onPlay, onWorlds) }
                    } else Column(
                        Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = spacing, horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        GameLogo()
                        FruitBowl(item)
                        MainButtons(next.id, onPlay, onWorlds)
                    }
                }
                val dailyReady = DailyRewards.status(progress.daily, menu.currentDay()).canClaim
                Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(20.dp)) {
                    MenuShortcut(GameIcons.Gift, stringResource(R.string.daily_short), onDaily, GameColors.Red, dailyReady, "daily")
                    MenuShortcut(GameIcons.Trophy, stringResource(R.string.achievements_short), onAchievements, GameColors.Purple, Achievements.claimableCount(progress) > 0, "achievements")
                    MenuShortcut(GameIcons.Shop, stringResource(R.string.shop), onShop, GameColors.Green, false, "shop")
                }
            }
        }
    }
}

@Composable
private fun MainButtons(level: Int, onPlay: (Int) -> Unit, onWorlds: () -> Unit) {
    ChunkyButton({ onPlay(level) }, Modifier.fillMaxWidth(.82f).heightIn(min = 76.dp).testTag("play"), corner = 28.dp) {
        Icon(GameIcons.Play, null, Modifier.size(40.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.play), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.level_n, level), style = MaterialTheme.typography.titleMedium)
        }
    }
    ChunkyButton(onWorlds, Modifier.fillMaxWidth(.82f).heightIn(min = 56.dp).testTag("worlds"), GameColors.Orange) {
        Text(stringResource(R.string.worlds))
    }
}

@Composable
private fun MenuShortcut(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    color: Color,
    badge: Boolean,
    tag: String,
) = Column(Modifier.widthIn(min = 72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    IconChunky(icon, label, onClick, Modifier.testTag(tag), color, badge = badge)
    Spacer(Modifier.height(2.dp))
    OutlinedTitle(label, style = MaterialTheme.typography.titleMedium, strokeWidth = 4.5f.dp)
}
