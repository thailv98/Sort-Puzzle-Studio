package com.sortpuzzle.studio.game.fruity

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.sortpuzzle.engine.MatchingTopRule
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.game.ContainerStyle
import com.sortpuzzle.studio.game.GameDefinition
import com.sortpuzzle.studio.game.ItemSpec
import com.sortpuzzle.studio.game.WorldSpec

object FruityGame : GameDefinition {
    override val rule = MatchingTopRule(moveGroups = true)
    override val levelsAsset = "levels/levels.json"

    // The order is part of the level format: never reorder, only append.
    override val items = listOf(
        ItemSpec(R.string.item_apple, Color(0xFFE53935)) { apple() },
        ItemSpec(R.string.item_banana, Color(0xFFFFD93B)) { banana() },
        ItemSpec(R.string.item_orange, Color(0xFFFF9320)) { orange() },
        ItemSpec(R.string.item_grapes, Color(0xFF8E44C9)) { grapes() },
        ItemSpec(R.string.item_pear, Color(0xFFB7D93A)) { pear() },
        ItemSpec(R.string.item_blueberry, Color(0xFF4468D8)) { blueberry() },
        ItemSpec(R.string.item_strawberry, Color(0xFFFF4F6D)) { strawberry() },
        ItemSpec(R.string.item_watermelon, Color(0xFF2FA84F)) { watermelon() },
        ItemSpec(R.string.item_pineapple, Color(0xFFF2B01E)) { pineapple() },
        ItemSpec(R.string.item_kiwi, Color(0xFF7CB82F)) { kiwi() },
        ItemSpec(R.string.item_coconut, Color(0xFF8A5A3B)) { coconut() },
        ItemSpec(R.string.item_peach, Color(0xFFFFA98A)) { peach() },
        ItemSpec(R.string.item_dragonfruit, Color(0xFFEC3FA0)) { dragonfruit() },
        ItemSpec(R.string.item_avocado, Color(0xFF3F7D3A)) { avocado() },
        ItemSpec(R.string.item_cherries, Color(0xFFC2183C)) { cherries() },
    )

    override val paintHiddenItem: DrawScope.() -> Unit = { mysteryItem() }

    override val containerStyles = listOf(
        ContainerStyle("wicker", R.string.style_wicker, 0, WickerBasket),
        ContainerStyle("crate", R.string.style_crate, 20, WoodenCrate),
        ContainerStyle("glass", R.string.style_glass, 60, GlassJar),
        ContainerStyle("pail", R.string.style_pail, 120, EnamelPail),
        ContainerStyle("bamboo", R.string.style_bamboo, 200, BambooBasket),
    )

    override val worlds = listOf(
        WorldSpec(1, R.string.world_orchard, R.string.world_orchard_tagline, "wicker", Color(0xFF58B947)) { orchard() },
        WorldSpec(2, R.string.world_lagoon, R.string.world_lagoon_tagline, "bamboo", Color(0xFF14A7C4)) { lagoon() },
        WorldSpec(3, R.string.world_market, R.string.world_market_tagline, "crate", Color(0xFF7A55D6)) { nightMarket() },
    )
}
