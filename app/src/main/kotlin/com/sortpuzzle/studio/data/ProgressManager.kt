package com.sortpuzzle.studio.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.sortpuzzle.engine.GameSession
import com.sortpuzzle.engine.Mechanic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Owns the save file. Every change goes through [update], an atomic read-modify-write, so
 * concurrent callers can never lose each other's edits.
 */
class ProgressManager(private val store: DataStore<PlayerProgress>, scope: CoroutineScope) {

    /** Null until the save file has been read. */
    val progress: StateFlow<PlayerProgress?> = store.data
        .catch { if (it is IOException) emit(PlayerProgress()) else throw it }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Applies [change]; returning null means "not allowed" and leaves the save untouched. */
    private suspend fun update(change: (PlayerProgress) -> PlayerProgress?): Boolean {
        var applied = false
        store.updateData { current ->
            val next = change(current)
            applied = next != null
            next ?: current
        }
        return applied
    }

    suspend fun saveSession(session: GameSession?, moves: Int = 0, containersCompleted: Int = 0) = update {
        it.copy(
            session = session,
            stats = it.stats.copy(
                moves = it.stats.moves + moves,
                containersCompleted = it.stats.containersCompleted + containersCompleted,
            ),
        )
    }

    suspend fun recordWin(levelId: Int, moves: Int, par: Int): WinSummary {
        lateinit var summary: WinSummary
        update { current -> Economy.recordWin(current, levelId, moves, par).also { summary = it.second }.first }
        return summary
    }

    /** Takes one booster and stores the board it produced in the same write. */
    suspend fun consumeBooster(booster: Booster, session: GameSession?): Boolean =
        update { current -> Economy.consume(current, booster)?.let { if (session != null) it.copy(session = session) else it } }

    suspend fun buyBooster(booster: Booster): Boolean = update { Economy.buy(it, booster) }
    suspend fun grant(reward: Reward) = update { Economy.grant(it, reward) }
    suspend fun claimDaily(today: Long): Boolean = update { DailyRewards.claim(it, today) }
    suspend fun claimAchievement(id: String): Boolean = update { Achievements.claim(it, id) }
    suspend fun updateSettings(change: (Settings) -> Settings) = update { it.copy(settings = change(it.settings)) }
    suspend fun markMechanicSeen(mechanic: Mechanic) = update { it.copy(seenMechanics = it.seenMechanics + mechanic) }
    suspend fun setContainerStyle(id: String?) = update { it.copy(containerStyle = id) }
    suspend fun setEntitlements(entitlements: Entitlements) = update { it.copy(entitlements = entitlements) }
    suspend fun resetInterstitialCounter() = update { it.copy(winsSinceInterstitial = 0) }

    /** Erases the campaign but keeps purchases and settings. */
    suspend fun resetProgress() = update {
        PlayerProgress(settings = it.settings, entitlements = it.entitlements, daily = it.daily)
    }

    companion object {
        fun createStore(context: Context, scope: CoroutineScope): DataStore<PlayerProgress> =
            createStore(scope) { context.dataStoreFile("progress.json") }

        fun createStore(scope: CoroutineScope, file: () -> File): DataStore<PlayerProgress> = DataStoreFactory.create(
            serializer = PlayerProgressSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { PlayerProgress() },
            scope = scope,
            produceFile = file,
        )
    }
}

internal object PlayerProgressSerializer : Serializer<PlayerProgress> {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    override val defaultValue = PlayerProgress()

    override suspend fun readFrom(input: InputStream): PlayerProgress = try {
        json.decodeFromString(PlayerProgress.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Save file is not readable", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("Save file holds invalid values", e)
    }

    override suspend fun writeTo(t: PlayerProgress, output: OutputStream) {
        output.write(json.encodeToString(PlayerProgress.serializer(), t).encodeToByteArray())
    }
}
