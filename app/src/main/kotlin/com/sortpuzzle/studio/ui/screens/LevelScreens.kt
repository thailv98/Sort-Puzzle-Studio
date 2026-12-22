package com.sortpuzzle.studio.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sortpuzzle.engine.LevelManager
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.audio.Sfx
import com.sortpuzzle.studio.data.LevelsState
import com.sortpuzzle.studio.data.PlayerProgress
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.game.WorldSpec
import com.sortpuzzle.studio.ui.components.ErrorState
import com.sortpuzzle.studio.ui.components.GameIcons
import com.sortpuzzle.studio.ui.components.GameProgressBar
import com.sortpuzzle.studio.ui.components.LoadingState
import com.sortpuzzle.studio.ui.components.LocalSfx
import com.sortpuzzle.studio.ui.components.MenuScreen
import com.sortpuzzle.studio.ui.components.OutlinedTitle
import com.sortpuzzle.studio.ui.components.StarIcon
import com.sortpuzzle.studio.ui.components.StarRow
import com.sortpuzzle.studio.ui.theme.GameColors

/** Shows [content] once both the level pack and the save are available. */
@Composable
private fun WithLevels(menu: MenuViewModel, content: @Composable (LevelManager, PlayerProgress) -> Unit) {
    val levels = menu.levels.collectAsStateWithLifecycle().value
    val progress = menu.progress.collectAsStateWithLifecycle().value
    when {
        levels is LevelsState.Failed -> ErrorState(stringResource(R.string.error_levels), stringResource(R.string.retry), menu::retryLevels)
        levels is LevelsState.Ready && progress != null -> content(levels.manager, progress)
        else -> LoadingState()
    }
}

@Composable
fun WorldsScreen(menu: MenuViewModel, onBack: () -> Unit, onWorld: (Int) -> Unit) {
    val game = LocalGame.current
    MenuScreen(stringResource(R.string.worlds), game.worlds.first(), onBack) {
        WithLevels(menu) { manager, progress ->
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(game.worlds, key = { it.id }) { world ->
                    val ids = manager.levelsIn(world.id).map { it.id }
                    WorldCard(
                        world = world,
                        range = ids.first()..ids.last(),
                        done = ids.count { it in progress.completedLevels },
                        stars = ids.sumOf { progress.results[it]?.stars ?: 0 },
                        unlocked = manager.isWorldUnlocked(world.id, progress.completedLevels),
                        onClick = { onWorld(world.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WorldCard(world: WorldSpec, range: IntRange, done: Int, stars: Int, unlocked: Boolean, onClick: () -> Unit) {
    val sfx = LocalSfx.current
    val shape = RoundedCornerShape(28.dp)
    val total = range.count()
    Box(
        Modifier
            .fillMaxWidth()
            .shadow(8.dp, shape)
            .clip(shape)
            .border(4.dp, Color.White, shape)
            .clickable(enabled = unlocked, role = Role.Button) { sfx(Sfx.TAP, 1f); onClick() }
            .testTag("world_${world.id}"),
    ) {
        Canvas(Modifier.matchParentSize(), world.paintBackground)
        if (!unlocked) {
            Box(Modifier.matchParentSize().background(Color(0x992B1A10)))
            Icon(GameIcons.Lock, null, Modifier.align(Alignment.TopEnd).padding(16.dp).size(44.dp), tint = GameColors.Gold)
        }
        Column(Modifier.padding(18.dp), Arrangement.spacedBy(8.dp)) {
            OutlinedTitle(stringResource(world.name), style = MaterialTheme.typography.headlineSmall)
            OutlinedTitle(if (unlocked) stringResource(world.tagline) else stringResource(R.string.world_locked, range.first - 1), style = MaterialTheme.typography.bodyLarge, strokeWidth = 4.dp)
            Spacer(Modifier.height(26.dp))
            Row(
                Modifier.fillMaxWidth().background(Color(0xE6FFF8E7), RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.levels_range, range.first, range.last), color = GameColors.Ink, style = MaterialTheme.typography.titleMedium)
                GameProgressBar(done / total.toFloat(), Modifier.weight(1f), world.accent)
                StarIcon(22.dp)
                Text("$stars/${total * 3}", color = GameColors.Ink, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
fun LevelsScreen(menu: MenuViewModel, worldId: Int, onBack: () -> Unit, onLevel: (Int) -> Unit) {
    val world = LocalGame.current.world(worldId)
    MenuScreen(stringResource(world.name), world, onBack) {
        WithLevels(menu) { manager, progress ->
            val levels = manager.levelsIn(worldId)
            val current = manager.nextToPlay(progress.completedLevels).id
            val grid = rememberLazyGridState(initialFirstVisibleItemIndex = (levels.indexOfFirst { it.id == current } - 8).coerceAtLeast(0))
            LazyVerticalGrid(
                GridCells.Adaptive(74.dp), Modifier.fillMaxSize().testTag("level_grid"), grid,
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(levels, key = { it.id }) { level ->
                    LevelTile(
                        id = level.id,
                        stars = progress.results[level.id]?.stars,
                        unlocked = manager.isUnlocked(level.id, progress.completedLevels),
                        current = level.id == current,
                        accent = world.accent,
                        onClick = { onLevel(level.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LevelTile(id: Int, stars: Int?, unlocked: Boolean, current: Boolean, accent: Color, onClick: () -> Unit) {
    val sfx = LocalSfx.current
    val shape = RoundedCornerShape(20.dp)
    val color = when {
        !unlocked -> Color(0xFF9A8B7A)
        current -> GameColors.Orange
        else -> accent
    }
    val label = stringResource(if (unlocked) R.string.level_n else R.string.a11y_level_locked, id)
    Column(
        Modifier
            .aspectRatio(.92f)
            .shadow(5.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(color, Color.White, .35f), color, lerp(color, Color.Black, .15f))))
            .border(if (current) 4.dp else 2.dp, if (current) Color.White else Color(0x80FFFFFF), shape)
            .clickable(enabled = unlocked, role = Role.Button) { sfx(Sfx.TAP, 1f); onClick() }
            .semantics { contentDescription = label }
            .testTag("level_$id"),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        if (unlocked) {
            OutlinedTitle("$id", style = MaterialTheme.typography.headlineSmall, outline = lerp(color, Color.Black, .55f), strokeWidth = 5.dp)
            StarRow(stars ?: 0, 20.dp)
        } else {
            Icon(GameIcons.Lock, null, Modifier.size(28.dp), tint = Color(0xCCFFFFFF))
            Text("$id", color = Color(0xCCFFFFFF), style = MaterialTheme.typography.titleMedium)
        }
    }
}
