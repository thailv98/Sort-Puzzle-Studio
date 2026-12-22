package com.sortpuzzle.studio.ui.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sortpuzzle.engine.GameState
import com.sortpuzzle.engine.LevelConfig
import com.sortpuzzle.engine.Mechanic
import com.sortpuzzle.engine.ScoreCalculator
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.data.Booster
import com.sortpuzzle.studio.data.Economy
import com.sortpuzzle.studio.data.WinSummary
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.monetization.AdsManager
import com.sortpuzzle.studio.ui.board.BoardEffect
import com.sortpuzzle.studio.ui.board.GameBoard
import com.sortpuzzle.studio.ui.components.ChunkyButton
import com.sortpuzzle.studio.ui.components.CoinIcon
import com.sortpuzzle.studio.ui.components.ErrorState
import com.sortpuzzle.studio.ui.components.GameDialog
import com.sortpuzzle.studio.ui.components.GameIcons
import com.sortpuzzle.studio.ui.components.HiddenItemImage
import com.sortpuzzle.studio.ui.components.IconChunky
import com.sortpuzzle.studio.ui.components.ItemImage
import com.sortpuzzle.studio.ui.components.LoadingState
import com.sortpuzzle.studio.ui.components.LocalSfx
import com.sortpuzzle.studio.ui.components.OutlinedTitle
import com.sortpuzzle.studio.ui.components.Panel
import com.sortpuzzle.studio.ui.components.StarRow
import com.sortpuzzle.studio.ui.components.TextButtonChunky
import com.sortpuzzle.studio.ui.components.WorldBackground
import com.sortpuzzle.studio.ui.theme.GameColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow

val Booster.icon: ImageVector
    get() = when (this) {
        Booster.HINT -> GameIcons.Hint
        Booster.SHUFFLE -> GameIcons.Shuffle
        Booster.EXTRA_CONTAINER -> GameIcons.Basket
    }

val Booster.label: Int
    get() = when (this) {
        Booster.HINT -> R.string.booster_hint
        Booster.SHUFFLE -> R.string.booster_shuffle
        Booster.EXTRA_CONTAINER -> R.string.booster_extra
    }

val Booster.explanation: Int
    get() = when (this) {
        Booster.HINT -> R.string.booster_hint_desc
        Booster.SHUFFLE -> R.string.booster_shuffle_desc
        Booster.EXTRA_CONTAINER -> R.string.booster_extra_desc
    }

private fun View.perform(haptic: Haptic) {
    val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    performHapticFeedback(
        when (haptic) {
            Haptic.LIGHT -> HapticFeedbackConstants.VIRTUAL_KEY
            Haptic.REJECT -> if (modern) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
            Haptic.SUCCESS -> if (modern) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
        },
    )
}

@Composable
fun GameScreen(
    game: GameViewModel,
    menu: MenuViewModel,
    ads: AdsManager,
    onBack: () -> Unit,
    onWon: (WinSummary) -> Unit,
) {
    val ui by game.state.collectAsStateWithLifecycle()
    val progress by menu.progress.collectAsStateWithLifecycle()
    val definition = LocalGame.current
    val world = definition.world(ui.level?.world ?: definition.worlds.first().id)
    val styleId = progress?.containerStyle ?: world.containerStyle
    val style = definition.containerStyles.firstOrNull { it.id == styleId } ?: definition.containerStyles.first()

    val view = LocalView.current
    val sfx = LocalSfx.current
    val won by rememberUpdatedState(onWon)
    val vibrate by rememberUpdatedState(progress?.settings?.vibration ?: true)
    val effects = remember { MutableSharedFlow<BoardEffect>(extraBufferCapacity = 16) }
    var message by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(game) {
        game.events.collect { event ->
            when (event) {
                is GameEvent.Sound -> sfx(event.sfx, event.rate)
                is GameEvent.Vibrate -> if (vibrate) view.perform(event.haptic)
                is GameEvent.Shake -> effects.tryEmit(BoardEffect.Shake(event.container))
                is GameEvent.Burst -> effects.tryEmit(BoardEffect.Burst(event.container, event.type))
                is GameEvent.Message -> message = event.text
                is GameEvent.Won -> won(event.summary)
            }
        }
    }
    LaunchedEffect(message) {
        if (message != null) {
            delay(2_200)
            message = null
        }
    }

    WorldBackground(world) {
        val session = ui.session
        val level = ui.level
        when {
            ui.phase == GameUiState.Phase.FAILED ->
                ErrorState(stringResource(R.string.error_level), stringResource(R.string.back), onBack)
            session == null || level == null -> LoadingState()
            else -> BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                val board: @Composable (Modifier) -> Unit = { modifier ->
                    Box(modifier) {
                        GameBoard(
                            state = session.state, selected = ui.selected, hint = ui.hint, style = style,
                            effects = effects, onTap = game::tap, onDragStart = game::beginDrag, onDrop = game::drop,
                            // The tutorial's instructions get their own strip so that they never cover a basket.
                            modifier = Modifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, bottom = if (ui.tutorial) 84.dp else 0.dp),
                        )
                        Banner(ui, message, Modifier.align(Alignment.BottomCenter).padding(12.dp))
                    }
                }
                // Landscape puts the controls beside the board, where there is room to spare.
                if (maxWidth > maxHeight * 1.15f) Row(Modifier.fillMaxSize()) {
                    board(Modifier.weight(1f).fillMaxSize())
                    Column(Modifier.width(300.dp).fillMaxHeight().padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                        Header(level, session.state, onBack, game::askRestart)
                        Controls(ui, game)
                    }
                } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Header(level, session.state, onBack, game::askRestart, Modifier.widthIn(max = 600.dp).padding(horizontal = 16.dp, vertical = 10.dp))
                    board(Modifier.weight(1f).fillMaxWidth())
                    Controls(ui, game, Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                }
            }
        }
    }
    ui.overlay?.let { Overlay(it, ui, game, ads) }
}

@Composable
private fun Header(level: LevelConfig, state: GameState, onBack: () -> Unit, onRestart: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconChunky(GameIcons.Back, stringResource(R.string.back), onBack)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            OutlinedTitle(stringResource(R.string.level_n, level.id), style = MaterialTheme.typography.headlineSmall)
            val stars = ScoreCalculator.stars(state.moves, level.par)
            Row(
                Modifier.background(Color(0xA63B2110), CircleShape).padding(horizontal = 12.dp, vertical = 3.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.moves_n, state.moves), Modifier.testTag("moves"),
                    color = Color.White, style = MaterialTheme.typography.titleMedium,
                )
                StarRow(stars, 20.dp)
            }
        }
        IconChunky(GameIcons.Restart, stringResource(R.string.restart), onRestart, Modifier.testTag("restart"), enabled = state.moves > 0)
    }
}

@Composable
private fun Controls(ui: GameUiState, game: GameViewModel, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        BoosterButton(GameIcons.Undo, stringResource(R.string.undo), null, GameColors.Blue, ui.session?.canUndo == true && !ui.busy, "undo", game::undo)
        val colors = mapOf(Booster.HINT to GameColors.Orange, Booster.SHUFFLE to GameColors.Purple, Booster.EXTRA_CONTAINER to GameColors.Green)
        Booster.entries.forEach { booster ->
            BoosterButton(
                booster.icon, stringResource(booster.label), ui.boosters[booster] ?: 0, colors.getValue(booster),
                enabled = !ui.busy && (booster != Booster.EXTRA_CONTAINER || ui.canAddContainer),
                tag = "booster_${booster.name}", onClick = { game.useBooster(booster) },
            )
        }
    }
}

@Composable
private fun BoosterButton(icon: ImageVector, label: String, count: Int?, color: Color, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val description = if (count == null) label else stringResource(R.string.a11y_booster, label, count)
    Box {
        ChunkyButton(
            onClick, Modifier.size(58.dp, 62.dp).testTag(tag).semantics { contentDescription = description }, color, enabled,
            corner = 20.dp, contentPadding = PaddingValues(0.dp),
        ) { Icon(icon, null, Modifier.size(32.dp)) }
        if (count != null) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).size(26.dp)
                    .background(if (count > 0) GameColors.Red else GameColors.InkSoft, CircleShape)
                    .border(2.dp, Color.White, CircleShape).clearAndSetSemantics { },
                Alignment.Center,
            ) {
                if (count > 0) Text(if (count > 99) "99" else "$count", color = Color.White, style = MaterialTheme.typography.labelMedium)
                else Icon(GameIcons.Plus, null, Modifier.size(16.dp), tint = Color.White)
            }
        }
    }
}

/** Tutorial lines, refusals and the "you are stuck" advice share one spot below the board. */
@Composable
private fun Banner(ui: GameUiState, message: Int?, modifier: Modifier = Modifier) {
    val hint = ui.hint
    val text = when {
        message != null -> message
        ui.stuck -> R.string.stuck
        !ui.tutorial || hint == null || ui.phase != GameUiState.Phase.PLAYING -> null
        ui.level?.id == 2 -> R.string.tutorial_drag
        ui.selected == hint.from -> R.string.tutorial_drop
        else -> R.string.tutorial_pick
    }
    var last by remember { mutableIntStateOf(R.string.tutorial_pick) }
    if (text != null) last = text
    AnimatedVisibility(text != null, modifier, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
        Panel(Modifier.widthIn(max = 420.dp).semantics { liveRegion = LiveRegionMode.Polite }, padding = 12.dp) {
            Text(stringResource(last), Modifier.align(Alignment.CenterHorizontally), color = GameColors.Ink, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Overlay(overlay: GameOverlay, ui: GameUiState, game: GameViewModel, ads: AdsManager) = when (overlay) {
    is GameOverlay.Introduce -> GameDialog(stringResource(overlay.mechanic.title), game::dismissOverlay) {
        MechanicArt(overlay.mechanic)
        Text(stringResource(overlay.mechanic.explanation), style = MaterialTheme.typography.bodyLarge, color = GameColors.Ink, textAlign = TextAlign.Center)
        TextButtonChunky(stringResource(R.string.got_it), game::dismissOverlay, Modifier.testTag("got_it"))
    }

    GameOverlay.ConfirmRestart -> GameDialog(stringResource(R.string.restart_title), game::dismissOverlay) {
        Text(stringResource(R.string.restart_text), style = MaterialTheme.typography.bodyLarge, color = GameColors.Ink, textAlign = TextAlign.Center)
        TextButtonChunky(stringResource(R.string.restart), game::restart, Modifier.fillMaxWidth().testTag("confirm_restart"), GameColors.Orange, GameIcons.Restart)
        TextButtonChunky(stringResource(R.string.keep_playing), game::dismissOverlay, Modifier.fillMaxWidth())
    }

    GameOverlay.DeadEnd -> GameDialog(stringResource(R.string.dead_end_title), game::dismissOverlay) {
        Text(stringResource(R.string.dead_end_text), style = MaterialTheme.typography.bodyLarge, color = GameColors.Ink, textAlign = TextAlign.Center)
        TextButtonChunky(stringResource(R.string.got_it), game::dismissOverlay)
    }

    is GameOverlay.GetBooster -> {
        val booster = overlay.booster
        val price = Economy.boosterPrices.getValue(booster)
        val activity = LocalActivity.current
        val adReady by ads.rewardedReady.collectAsStateWithLifecycle()
        GameDialog(stringResource(booster.label), game::dismissOverlay) {
            Icon(booster.icon, null, Modifier.size(56.dp), tint = GameColors.Orange)
            Text(stringResource(booster.explanation), style = MaterialTheme.typography.bodyLarge, color = GameColors.Ink, textAlign = TextAlign.Center)
            ChunkyButton({ game.buyBooster(booster) }, Modifier.fillMaxWidth().testTag("buy_booster"), GameColors.Green, enabled = ui.coins >= price) {
                CoinIcon(24.dp)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.buy_for, price))
            }
            if (ui.coins < price) Text(stringResource(R.string.not_enough_coins, ui.coins), style = MaterialTheme.typography.bodyMedium, color = GameColors.InkSoft)
            if (adReady && activity != null) TextButtonChunky(
                stringResource(R.string.watch_ad),
                { ads.showRewarded(activity) { earned -> if (earned) game.onBoosterEarned(booster) } },
                Modifier.fillMaxWidth().testTag("watch_ad"), GameColors.Purple, GameIcons.Video,
            )
            TextButtonChunky(stringResource(R.string.not_now), game::dismissOverlay, Modifier.fillMaxWidth(), GameColors.Blue)
        }
    }
}

private val Mechanic.title: Int
    get() = when (this) {
        Mechanic.HIDDEN_ITEMS -> R.string.mechanic_hidden
        Mechanic.SMALL_CONTAINER -> R.string.mechanic_small
        Mechanic.LOCKED_CONTAINER -> R.string.mechanic_locked
        Mechanic.LABELLED_CONTAINER -> R.string.mechanic_label
        Mechanic.OUTPUT_ONLY_CONTAINER -> R.string.mechanic_output
    }

private val Mechanic.explanation: Int
    get() = when (this) {
        Mechanic.HIDDEN_ITEMS -> R.string.mechanic_hidden_desc
        Mechanic.SMALL_CONTAINER -> R.string.mechanic_small_desc
        Mechanic.LOCKED_CONTAINER -> R.string.mechanic_locked_desc
        Mechanic.LABELLED_CONTAINER -> R.string.mechanic_label_desc
        Mechanic.OUTPUT_ONLY_CONTAINER -> R.string.mechanic_output_desc
    }

@Composable
private fun MechanicArt(mechanic: Mechanic) = when (mechanic) {
    Mechanic.HIDDEN_ITEMS -> HiddenItemImage(84.dp)
    Mechanic.SMALL_CONTAINER -> Icon(GameIcons.Basket, null, Modifier.size(72.dp), tint = GameColors.Green)
    Mechanic.LOCKED_CONTAINER -> Icon(GameIcons.Lock, null, Modifier.size(72.dp), tint = GameColors.GoldDeep)
    Mechanic.LABELLED_CONTAINER -> ItemImage(0, 84.dp)
    Mechanic.OUTPUT_ONLY_CONTAINER -> Icon(GameIcons.TakeOut, null, Modifier.size(72.dp), tint = GameColors.Red)
}
