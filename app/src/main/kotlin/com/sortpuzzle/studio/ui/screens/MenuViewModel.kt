package com.sortpuzzle.studio.ui.screens

import androidx.lifecycle.ViewModel
import com.sortpuzzle.studio.data.Booster
import com.sortpuzzle.studio.data.LevelRepository
import com.sortpuzzle.studio.data.LevelsState
import com.sortpuzzle.studio.data.PlayerProgress
import com.sortpuzzle.studio.data.ProgressManager
import com.sortpuzzle.studio.data.Reward
import com.sortpuzzle.studio.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Shared by all screens outside a level; they only read progress and trigger small changes to it. */
class MenuViewModel(
    private val progressManager: ProgressManager,
    private val levelRepository: LevelRepository,
    private val scope: CoroutineScope,
    private val today: () -> Long = { LocalDate.now().toEpochDay() },
) : ViewModel() {
    val progress: StateFlow<PlayerProgress?> = progressManager.progress
    val levels: StateFlow<LevelsState> = levelRepository.state

    fun currentDay(): Long = today()
    fun retryLevels() = levelRepository.load()

    fun claimDaily() = launch { progressManager.claimDaily(today()) }
    fun claimAchievement(id: String) = launch { progressManager.claimAchievement(id) }
    fun buyBooster(booster: Booster) = launch { progressManager.buyBooster(booster) }
    fun grantCoins(amount: Int) = launch { progressManager.grant(Reward(coins = amount)) }
    fun selectContainerStyle(id: String?) = launch { progressManager.setContainerStyle(id) }
    fun updateSettings(change: (Settings) -> Settings) = launch { progressManager.updateSettings(change) }
    fun resetProgress() = launch { progressManager.resetProgress() }

    private fun launch(action: suspend () -> Unit) {
        scope.launch { action() }
    }
}
