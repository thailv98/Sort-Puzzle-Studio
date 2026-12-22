package com.sortpuzzle.studio.data

import com.sortpuzzle.engine.LevelManager
import com.sortpuzzle.engine.LevelPack
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.io.IOException

sealed interface LevelsState {
    data object Loading : LevelsState
    data object Failed : LevelsState
    data class Ready(val manager: LevelManager) : LevelsState
}

/** Reads the level pack once and shares it. [readPack] returns the JSON text. */
class LevelRepository(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val readPack: () -> String,
) {
    private val _state = MutableStateFlow<LevelsState>(LevelsState.Loading)
    val state: StateFlow<LevelsState> = _state

    init {
        load()
    }

    fun load() {
        _state.value = LevelsState.Loading
        scope.launch(dispatcher) {
            _state.value = try {
                LevelsState.Ready(LevelManager(LevelPack.parse(readPack())))
            } catch (e: IOException) {
                LevelsState.Failed
            } catch (e: SerializationException) {
                LevelsState.Failed
            }
        }
    }

    /** Waits for loading to end; null when it failed. */
    suspend fun manager(): LevelManager? =
        (state.filterNot { it is LevelsState.Loading }.first() as? LevelsState.Ready)?.manager
}
