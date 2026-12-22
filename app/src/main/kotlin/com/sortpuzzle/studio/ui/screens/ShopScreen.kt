package com.sortpuzzle.studio.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.audio.Sfx
import com.sortpuzzle.studio.data.Booster
import com.sortpuzzle.studio.data.Economy
import com.sortpuzzle.studio.data.PlayerProgress
import com.sortpuzzle.studio.game.ContainerStyle
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.monetization.StoreConfig
import com.sortpuzzle.studio.monetization.StoreManager
import com.sortpuzzle.studio.monetization.StoreMessage
import com.sortpuzzle.studio.monetization.StoreState
import com.sortpuzzle.studio.ui.components.ChunkyButton
import com.sortpuzzle.studio.ui.components.CoinIcon
import com.sortpuzzle.studio.ui.components.ContainerImage
import com.sortpuzzle.studio.ui.components.GameDialog
import com.sortpuzzle.studio.ui.components.GameIcons
import com.sortpuzzle.studio.ui.components.LocalSfx
import com.sortpuzzle.studio.ui.components.Panel
import com.sortpuzzle.studio.ui.components.StarIcon
import com.sortpuzzle.studio.ui.components.TextButtonChunky
import com.sortpuzzle.studio.ui.theme.GameColors

@Composable
fun ShopScreen(menu: MenuViewModel, shop: StoreManager, config: StoreConfig, onBack: () -> Unit) {
    var message by remember { mutableStateOf<StoreMessage?>(null) }
    LaunchedEffect(shop) { shop.messages.collect { message = it } }

    ProgressScreen(stringResource(R.string.shop), menu, onBack) { progress ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            Section(stringResource(R.string.shop_boosters)) {
                Booster.entries.forEach { BoosterOffer(it, progress, menu) }
            }
            Section(stringResource(R.string.shop_styles)) { StylePicker(progress, menu) }
            Section(stringResource(R.string.shop_store)) { StoreOffers(progress, shop, config) }
        }
    }
    message?.let {
        GameDialog(stringResource(R.string.shop), { message = null }) {
            Text(
                stringResource(
                    when (it) {
                        StoreMessage.PURCHASED -> R.string.store_purchased
                        StoreMessage.PENDING -> R.string.store_pending
                        StoreMessage.FAILED -> R.string.store_failed
                        StoreMessage.RESTORED -> R.string.store_restored
                        StoreMessage.NOTHING_TO_RESTORE -> R.string.store_nothing
                    },
                ),
                color = GameColors.Ink, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            )
            TextButtonChunky(stringResource(R.string.got_it), { message = null })
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) = Panel(Modifier.fillMaxWidth()) {
    Text(title, Modifier.semantics { heading() }.padding(bottom = 6.dp), color = GameColors.Ink, style = MaterialTheme.typography.titleLarge)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

@Composable
private fun OfferRow(icon: ImageVector, tint: Color, title: String, text: String, action: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(38.dp), tint = tint)
        Column(Modifier.weight(1f)) {
            Text(title, color = GameColors.Ink, style = MaterialTheme.typography.titleMedium)
            Text(text, color = GameColors.InkSoft, style = MaterialTheme.typography.bodyMedium)
        }
        Box(Modifier.width(104.dp), Alignment.Center) { action() }
    }

@Composable
private fun BoosterOffer(booster: Booster, progress: PlayerProgress, menu: MenuViewModel) {
    val price = Economy.boosterPrices.getValue(booster)
    val sfx = LocalSfx.current
    OfferRow(
        booster.icon, GameColors.Orange,
        stringResource(R.string.booster_owned, stringResource(booster.label), progress.boosterCount(booster)), stringResource(booster.explanation),
    ) {
        ChunkyButton(
            { menu.buyBooster(booster); sfx(Sfx.COIN, 1f) }, Modifier.fillMaxWidth().testTag("shop_${booster.name}"),
            enabled = progress.coins >= price, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        ) {
            CoinIcon(20.dp)
            Spacer(Modifier.width(4.dp))
            Text("$price")
        }
    }
}

@Composable
private fun StylePicker(progress: PlayerProgress, menu: MenuViewModel) {
    val game = LocalGame.current
    Text(stringResource(R.string.styles_hint), color = GameColors.InkSoft, style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
        StyleTile(null, stringResource(R.string.style_auto), progress.containerStyle == null, 0) { menu.selectContainerStyle(null) }
        game.containerStyles.forEach { style ->
            val missing = if (progress.entitlements.premium) 0 else (style.starsRequired - progress.totalStars).coerceAtLeast(0)
            StyleTile(style, stringResource(style.name), progress.containerStyle == style.id, missing) { menu.selectContainerStyle(style.id) }
        }
    }
}

@Composable
private fun StyleTile(style: ContainerStyle?, name: String, selected: Boolean, missingStars: Int, onSelect: () -> Unit) {
    val sfx = LocalSfx.current
    val shape = RoundedCornerShape(18.dp)
    val locked = missingStars > 0
    val label = if (locked) stringResource(R.string.a11y_style_locked, name, missingStars) else name
    Column(
        Modifier
            .width(92.dp)
            .clip(shape)
            .background(if (selected) Color(0xFFFFE28A) else Color(0xFFFFFDF6))
            .border(if (selected) 4.dp else 2.dp, if (selected) GameColors.Orange else Color(0xFFE9CFA2), shape)
            .clickable(enabled = !locked, role = Role.RadioButton) { sfx(Sfx.TAP, 1f); onSelect() }
            .semantics { this.selected = selected; contentDescription = label }
            .testTag("style_${style?.id ?: "auto"}")
            .padding(10.dp),
        Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp, 74.dp), Alignment.Center) {
            if (style != null) ContainerImage(style, 50.dp, 68.dp) else Icon(GameIcons.Shuffle, null, Modifier.size(44.dp), tint = GameColors.Green)
        }
        if (locked) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(GameIcons.Lock, null, Modifier.size(18.dp), tint = GameColors.InkSoft)
            Text(" ${style?.starsRequired}", color = GameColors.InkSoft, style = MaterialTheme.typography.labelMedium)
            StarIcon(18.dp)
        } else Text(name, color = GameColors.Ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun StoreOffers(progress: PlayerProgress, shop: StoreManager, config: StoreConfig) {
    val state by shop.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val prices = (state as? StoreState.Ready)?.products.orEmpty().associate { it.id to it.price }

    @Composable
    fun offer(id: String, icon: ImageVector, tint: Color, title: Int, text: Int, owned: Boolean) =
        OfferRow(icon, tint, stringResource(title), stringResource(text)) {
            val price = prices[id]
            when {
                owned -> Icon(GameIcons.Check, stringResource(R.string.owned), Modifier.size(36.dp), tint = GameColors.Green)
                price != null && activity != null -> ChunkyButton(
                    { shop.buy(activity, id) }, Modifier.fillMaxWidth().testTag("buy_$id"), GameColors.Purple,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) { Text(price, maxLines = 1) }
                state is StoreState.Connecting -> CircularProgressIndicator(Modifier.size(28.dp), color = GameColors.Orange)
                else -> Text("—", color = GameColors.InkSoft)
            }
        }

    offer(config.removeAdsId, GameIcons.Video, GameColors.Red, R.string.remove_ads, R.string.remove_ads_desc, progress.entitlements.adFree)
    offer(config.premiumId, GameIcons.Trophy, GameColors.GoldDeep, R.string.premium, R.string.premium_desc, progress.entitlements.premium)
    if (state is StoreState.Unavailable) {
        Text(stringResource(R.string.store_unavailable), color = GameColors.InkSoft, style = MaterialTheme.typography.bodyMedium)
        TextButtonChunky(stringResource(R.string.retry), shop::refresh, Modifier.testTag("store_retry"), GameColors.Orange, GameIcons.Restart)
    } else {
        TextButtonChunky(stringResource(R.string.restore), shop::restore, Modifier.testTag("restore"), GameColors.Blue)
    }
}
