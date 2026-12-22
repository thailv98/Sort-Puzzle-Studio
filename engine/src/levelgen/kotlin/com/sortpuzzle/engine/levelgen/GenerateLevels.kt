package com.sortpuzzle.engine.levelgen

import com.sortpuzzle.engine.ContainerConfig
import com.sortpuzzle.engine.LevelConfig
import com.sortpuzzle.engine.LevelPack
import com.sortpuzzle.engine.LevelReport
import com.sortpuzzle.engine.LevelValidator
import com.sortpuzzle.engine.MatchingTopRule
import com.sortpuzzle.engine.MoveValidator
import com.sortpuzzle.engine.SolveResult
import com.sortpuzzle.engine.Solver
import kotlinx.serialization.json.Json
import java.io.File
import java.util.stream.IntStream
import kotlin.random.Random

private const val CANDIDATES = 10
private const val MAX_ATTEMPTS = 3_000

private val validator = MoveValidator(MatchingTopRule())
private val levelValidator = LevelValidator(validator)

fun main(args: Array<String>) {
    val output = File(args.single())
    val levels = arrayOfNulls<LevelConfig>(LEVEL_COUNT)
    IntStream.rangeClosed(1, LEVEL_COUNT).parallel().forEach { id ->
        levels[id - 1] = generate(planFor(id))
        println("level $id: par ${levels[id - 1]!!.par}")
    }
    val json = Json { encodeDefaults = false }
    // One level per line keeps diffs reviewable.
    val lines = levels.map { json.encodeToString(LevelConfig.serializer(), it!!) }
    output.parentFile.mkdirs()
    output.writeText(lines.joinToString(",\n", prefix = "{\"levels\":[\n", postfix = "\n]}\n"))
    LevelPack.parse(output.readText()).levels.forEach {
        check(levelValidator.validate(it) is LevelReport.Valid) { "Level ${it.id} failed validation" }
    }
    println("Wrote ${levels.size} validated levels to $output")
}

/** Deals boards from a seed derived from the level id until enough solvable ones are found. */
private fun generate(plan: LevelPlan): LevelConfig {
    val candidates = mutableListOf<LevelConfig>()
    var attempt = 0
    while (candidates.size < CANDIDATES && attempt < MAX_ATTEMPTS) {
        val dealt = deal(plan, Random(plan.id * 100_003L + attempt++))
        if (levelValidator.structuralProblems(dealt).isNotEmpty()) continue
        val par = bestKnownMoves(dealt) ?: continue
        candidates += dealt.copy(par = par)
    }
    check(candidates.isNotEmpty()) { "No solvable deal for level ${plan.id}" }
    candidates.sortBy { it.par }
    return candidates[((candidates.size - 1) * plan.challenge).toInt()]
}

/** Optimal move count when the search finishes in budget, otherwise the best of greedier searches. */
private fun bestKnownMoves(level: LevelConfig): Int? {
    for ((weight, budget) in listOf(1 to 20_000, 2 to 20_000, 4 to 20_000)) {
        when (val result = Solver(validator, budget, weight).solve(level.initialState())) {
            is SolveResult.Solved -> return result.moves.size
            SolveResult.Unsolvable -> return null
            SolveResult.Unknown -> Unit
        }
    }
    return null
}

private fun deal(plan: LevelPlan, random: Random): LevelConfig {
    val types = (0 until plan.typePool).shuffled(random).take(plan.sets)
    val items = types.flatMap { type -> List(plan.setSize) { type } }.shuffled(random)
    val filled = items.chunked(plan.setSize).mapIndexed { index, content ->
        ContainerConfig(
            capacity = plan.setSize,
            items = content,
            hidden = if (index < plan.hiddenContainers) plan.setSize - 1 else 0,
            outputOnly = index >= plan.sets - plan.outputOnlyContainers,
        )
    }
    val empty = List(plan.emptyContainers) { ContainerConfig(plan.setSize) }
    val labelled = types.shuffled(random).take(plan.labelledContainers).map { ContainerConfig(plan.setSize, accepts = it) }
    val locked = plan.lockedContainers.map { ContainerConfig(plan.setSize, unlockAfter = it) }
    val small = plan.smallContainers.map { ContainerConfig(it) }
    return LevelConfig(
        id = plan.id,
        world = plan.world,
        setSize = plan.setSize,
        par = 1,
        containers = filled.shuffled(random) + empty + labelled + locked + small,
    )
}
