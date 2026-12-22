package com.sortpuzzle.engine

val validator = MoveValidator(MatchingTopRule())
val controller = MoveController(validator)

/** "aab" = bottom to top. Upper case letters are hidden items. */
fun box(items: String = "", cap: Int = 4, lock: Int = 0, only: Char? = null, out: Boolean = false) =
    Container(
        id = 0, capacity = cap,
        items = items.map { SortItem(0, it.lowercaseChar() - 'a', it.isUpperCase()) },
        unlockAfter = lock, accepts = only?.minus('a'), outputOnly = out,
    )

fun board(vararg boxes: Container, setSize: Int = 4): GameState {
    var next = 0
    return GameState(setSize, boxes.mapIndexed { i, c -> c.copy(id = i, items = c.items.map { it.copy(id = next++) }) })
}

fun GameState.session() = GameSession(levelId = 1, state = this)

fun GameState.text() = containers.map { c ->
    c.items.joinToString("") { val ch = 'a' + it.type; (if (it.hidden) ch.uppercaseChar() else ch).toString() }
}

fun GameSession.play(from: Int, to: Int): GameSession =
    (controller.move(this, from, to) as MoveResult.Moved).session
