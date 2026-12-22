package com.sortpuzzle.studio.game

import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.sortpuzzle.engine.SortingRule

/**
 * Everything that makes one sort game different from another. The engine, screens, saves and
 * monetization only talk to this interface, so a new game is a new implementation plus a level pack.
 * See CLONING_GUIDE.md.
 */
interface GameDefinition {
    val rule: SortingRule
    val levelsAsset: String
    /** Indexed by the item type used in the level pack. */
    val items: List<ItemSpec>
    /** Stands in for an item whose kind is still secret. Same contract as [ItemSpec.paint]. */
    val paintHiddenItem: DrawScope.() -> Unit
    val containerStyles: List<ContainerStyle>
    val worlds: List<WorldSpec>

    fun world(id: Int): WorldSpec = worlds.first { it.id == id }
}

class ItemSpec(
    @param:StringRes val name: Int,
    /** Colour of the particles thrown when a set is finished. */
    val accent: Color,
    /** Paints the item into the scope's full size (always square). */
    val paint: DrawScope.() -> Unit,
)

interface ContainerPainter {
    /** Painted below the items. The scope covers the container's body. */
    fun DrawScope.back()
    /** Painted above the items: rim, base and whatever holds them in. [base] is the base's height. */
    fun DrawScope.front(base: Float)
}

class ContainerStyle(
    val id: String,
    @param:StringRes val name: Int,
    /** Total stars needed to select this style manually. */
    val starsRequired: Int,
    val painter: ContainerPainter,
)

class WorldSpec(
    val id: Int,
    @param:StringRes val name: Int,
    @param:StringRes val tagline: Int,
    /** Style used while the player has not picked one. */
    val containerStyle: String,
    val accent: Color,
    val paintBackground: DrawScope.() -> Unit,
)

val LocalGame = staticCompositionLocalOf<GameDefinition> { error("GameDefinition not provided") }
