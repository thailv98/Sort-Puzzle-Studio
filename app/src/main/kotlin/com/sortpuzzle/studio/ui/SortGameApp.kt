package com.sortpuzzle.studio.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.sortpuzzle.studio.AppContainer
import com.sortpuzzle.studio.audio.Track
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.ui.components.LocalSfx
import com.sortpuzzle.studio.ui.components.LocalSprites
import com.sortpuzzle.studio.ui.components.SpriteSheet
import com.sortpuzzle.studio.ui.screens.AboutScreen
import com.sortpuzzle.studio.ui.screens.AchievementsScreen
import com.sortpuzzle.studio.ui.screens.DailyRewardsScreen
import com.sortpuzzle.studio.ui.screens.GameScreen
import com.sortpuzzle.studio.ui.screens.GameViewModel
import com.sortpuzzle.studio.ui.screens.HomeScreen
import com.sortpuzzle.studio.ui.screens.LevelsScreen
import com.sortpuzzle.studio.ui.screens.MenuViewModel
import com.sortpuzzle.studio.ui.screens.ResultScreen
import com.sortpuzzle.studio.ui.screens.SettingsScreen
import com.sortpuzzle.studio.ui.screens.ShopScreen
import com.sortpuzzle.studio.ui.screens.SplashScreen
import com.sortpuzzle.studio.ui.screens.WorldsScreen
import com.sortpuzzle.studio.ui.theme.SortTheme
import kotlinx.serialization.Serializable

@Serializable object Splash
@Serializable object Home
@Serializable object Worlds
@Serializable data class Levels(val world: Int)
@Serializable data class Game(val level: Int)
@Serializable data class Result(
    val level: Int, val stars: Int, val points: Int, val moves: Int, val coins: Int, val isBest: Boolean,
)
@Serializable object SettingsRoute
@Serializable object AchievementsRoute
@Serializable object DailyRoute
@Serializable object ShopRoute
@Serializable object About

@Composable
fun SortGameApp(container: AppContainer) {
    val sprites = remember(container) { SpriteSheet(container.game) }
    CompositionLocalProvider(
        LocalGame provides container.game,
        LocalSprites provides sprites,
        LocalSfx provides { sfx, rate -> container.sound.play(sfx, rate) },
    ) {
        SortTheme { SortNavHost(container) }
    }
}

/** Ignores the second of two quick taps, which would otherwise open or close two screens. */
private fun NavController.whenIdle(action: NavController.() -> Unit) {
    if (currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true) action()
}

@Composable
private fun SortNavHost(container: AppContainer) {
    val nav = rememberNavController()
    val activity = LocalActivity.current
    val menu: MenuViewModel = viewModel(
        factory = remember(container) {
            viewModelFactory { initializer { MenuViewModel(container.progress, container.levels, container.scope) } }
        },
    )
    val progress by menu.progress.collectAsStateWithLifecycle()

    // Consent and ads wait until the first level is done, so nothing interrupts the first minutes.
    val adsWelcome = progress?.results?.isNotEmpty() == true
    LifecycleResumeEffect(adsWelcome) {
        if (adsWelcome && activity != null) container.ads.start(activity)
        onPauseOrDispose { }
    }
    LifecycleResumeEffect(Unit) {
        container.shop.refresh()
        onPauseOrDispose { }
    }

    val entry by nav.currentBackStackEntryAsState()
    val inGame = entry?.destination?.hasRoute<Game>() == true
    LaunchedEffect(inGame) { container.sound.setTrack(if (inGame) Track.GAME else Track.MENU) }

    val back: () -> Unit = { nav.whenIdle { popBackStack() } }
    fun open(route: Any): () -> Unit = { nav.whenIdle { navigate(route) { launchSingleTop = true } } }

    NavHost(
        nav, startDestination = Splash,
        enterTransition = { fadeIn(tween(220)) }, exitTransition = { fadeOut(tween(160)) },
    ) {
        composable<Splash> {
            SplashScreen(menu, onReady = { firstLaunch ->
                nav.navigate(Home) { popUpTo<Splash> { inclusive = true } }
                if (firstLaunch) nav.navigate(Game(1))
            })
        }
        composable<Home> {
            HomeScreen(
                menu,
                onPlay = { open(Game(it))() },
                onWorlds = open(Worlds), onDaily = open(DailyRoute), onAchievements = open(AchievementsRoute),
                onShop = open(ShopRoute), onSettings = open(SettingsRoute),
            )
        }
        composable<Worlds> { WorldsScreen(menu, onBack = back, onWorld = { open(Levels(it))() }) }
        composable<Levels> { LevelsScreen(menu, it.toRoute<Levels>().world, onBack = back, onLevel = { id -> open(Game(id))() }) }
        composable<Game> { backStack ->
            val level = backStack.toRoute<Game>().level
            val game: GameViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { GameViewModel(level, container.levels, container.progress, container.game.rule, container.scope) }
                },
            )
            GameScreen(
                game, menu, container.ads,
                onBack = back,
                onWon = { s ->
                    nav.navigate(Result(level, s.stars, s.points, s.moves, s.coins, s.isBest)) { popUpTo<Game> { inclusive = true } }
                },
            )
        }
        composable<Result> { backStack ->
            val result = backStack.toRoute<Result>()
            ResultScreen(
                result, menu, container.ads,
                onNext = { next ->
                    nav.whenIdle {
                        if (activity != null) container.interstitials.onLevelFinished(activity, result.level)
                        if (next == null) popBackStack()
                        else navigate(Game(next)) { popUpTo<Result> { inclusive = true } }
                    }
                },
                onHome = {
                    nav.whenIdle {
                        if (activity != null) container.interstitials.onLevelFinished(activity, result.level)
                        popBackStack<Home>(inclusive = false)
                    }
                },
            )
        }
        composable<SettingsRoute> { SettingsScreen(menu, container.ads, onBack = back, onAbout = open(About)) }
        composable<AchievementsRoute> { AchievementsScreen(menu, onBack = back) }
        composable<DailyRoute> { DailyRewardsScreen(menu, onBack = back) }
        composable<ShopRoute> { ShopScreen(menu, container.shop, container.storeConfig, onBack = back) }
        composable<About> { AboutScreen(menu, onBack = back) }
    }
}
