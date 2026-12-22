package com.sortpuzzle.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Initial content of one container. Field names are short because 100 levels ship as JSON. */
@Serializable
data class ContainerConfig(
    @SerialName("cap") val capacity: Int,
    /** Item types from bottom to top. */
    val items: List<Int> = emptyList(),
    /** How many items, counted from the bottom, start hidden. */
    val hidden: Int = 0,
    @SerialName("lock") val unlockAfter: Int = 0,
    @SerialName("only") val accepts: Int? = null,
    @SerialName("out") val outputOnly: Boolean = false,
)

enum class Mechanic { HIDDEN_ITEMS, SMALL_CONTAINER, LOCKED_CONTAINER, LABELLED_CONTAINER, OUTPUT_ONLY_CONTAINER }

@Serializable
data class LevelConfig(
    val id: Int,
    val world: Int,
    val setSize: Int,
    /** Move count of a strong solution; star thresholds derive from it. */
    val par: Int,
    val containers: List<ContainerConfig>,
) {
    val mechanics: Set<Mechanic>
        get() = buildSet {
            containers.forEach {
                if (it.hidden > 0) add(Mechanic.HIDDEN_ITEMS)
                if (it.capacity < setSize) add(Mechanic.SMALL_CONTAINER)
                if (it.unlockAfter > 0) add(Mechanic.LOCKED_CONTAINER)
                if (it.accepts != null) add(Mechanic.LABELLED_CONTAINER)
                if (it.outputOnly) add(Mechanic.OUTPUT_ONLY_CONTAINER)
            }
        }

    val itemTypes: Set<Int> get() = containers.flatMapTo(sortedSetOf()) { it.items }

    fun initialState(): GameState {
        var nextItemId = 0
        return GameState(
            setSize = setSize,
            containers = containers.mapIndexed { index, c ->
                Container(
                    id = index,
                    capacity = c.capacity,
                    items = c.items.mapIndexed { slot, type -> SortItem(nextItemId++, type, slot < c.hidden) },
                    unlockAfter = c.unlockAfter,
                    accepts = c.accepts,
                    outputOnly = c.outputOnly,
                )
            },
        )
    }

    fun newSession(): GameSession = GameSession(levelId = id, state = initialState())
}

@Serializable
data class LevelPack(val levels: List<LevelConfig>) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun parse(text: String): LevelPack = json.decodeFromString(serializer(), text)
    }
}

/** Read access to a level pack plus the unlock order. */
class LevelManager(pack: LevelPack) {
    val levels: List<LevelConfig> = pack.levels.sortedBy { it.id }
    private val byId = levels.associateBy { it.id }

    fun level(id: Int): LevelConfig? = byId[id]
    fun levelsIn(world: Int): List<LevelConfig> = levels.filter { it.world == world }
    fun next(id: Int): LevelConfig? = byId[id + 1]

    /** Levels open one after another; the first is always open. */
    fun isUnlocked(id: Int, completed: Set<Int>): Boolean =
        id in byId && (id == levels.first().id || id in completed || (id - 1) in completed)

    fun isWorldUnlocked(world: Int, completed: Set<Int>): Boolean =
        levelsIn(world).firstOrNull()?.let { isUnlocked(it.id, completed) } ?: false

    /** First level not finished yet, or the last one when everything is done. */
    fun nextToPlay(completed: Set<Int>): LevelConfig =
        levels.firstOrNull { it.id !in completed } ?: levels.last()

    /** First level containing each mechanic, used to time the explanations. */
    val mechanicIntroductions: Map<Mechanic, Int> =
        Mechanic.entries.mapNotNull { m -> levels.firstOrNull { m in it.mechanics }?.let { m to it.id } }.toMap()
}
