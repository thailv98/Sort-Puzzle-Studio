package com.sortpuzzle.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.audio.Sfx
import com.sortpuzzle.studio.data.Achievement
import com.sortpuzzle.studio.data.Achievements
import com.sortpuzzle.studio.data.DailyRewards
import com.sortpuzzle.studio.data.PlayerProgress
import com.sortpuzzle.studio.data.Reward
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.ui.components.ChunkyButton
import com.sortpuzzle.studio.ui.components.CoinIcon
import com.sortpuzzle.studio.ui.components.GameIcons
import com.sortpuzzle.studio.ui.components.GameProgressBar
import com.sortpuzzle.studio.ui.components.LoadingState
import com.sortpuzzle.studio.ui.components.LocalSfx
import com.sortpuzzle.studio.ui.components.MenuScreen
import com.sortpuzzle.studio.ui.components.OutlinedTitle
import com.sortpuzzle.studio.ui.components.Panel
import com.sortpuzzle.studio.ui.components.TextButtonChunky
import com.sortpuzzle.studio.ui.theme.GameColors

/** Menu frame for screens that only need the save file. */
@Composable
internal fun ProgressScreen(
    title: String,
    menu: MenuViewModel,
    onBack: () -> Unit,
    showCoins: Boolean = true,
    content: @Composable ColumnScope.(PlayerProgress) -> Unit,
) {
    val progress = menu.progress.collectAsStateWithLifecycle().value
    MenuScreen(title, LocalGame.current.worlds.first(), onBack, coins = progress?.coins.takeIf { showCoins }) {
        if (progress == null) LoadingState() else content(progress)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyRewardsScreen(menu: MenuViewModel, onBack: () -> Unit) {
    val sfx = LocalSfx.current
    ProgressScreen(stringResource(R.string.daily_short), menu, onBack) { progress ->
        val status = DailyRewards.status(progress.daily, menu.currentDay())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
        ) {
            OutlinedTitle(stringResource(R.string.daily_intro), style = MaterialTheme.typography.titleLarge, strokeWidth = 5.dp)
            Panel(Modifier.fillMaxWidth()) {
                FlowRow(
                    Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Arrangement.spacedBy(8.dp), maxItemsInEachRow = 4,
                ) {
                    DailyRewards.cycle.indices.forEach { day ->
                        DayTile(
                            day + 1, DailyRewards.rewardFor(day, progress.entitlements.premium),
                            collected = day < status.collected,
                            today = status.canClaim && day == status.dayIndex,
                            modifier = Modifier.weight(if (day == DailyRewards.cycle.lastIndex) 2f else 1f),
                        )
                    }
                }
            }
            TextButtonChunky(
                stringResource(if (status.canClaim) R.string.claim else R.string.come_back_tomorrow),
                { menu.claimDaily(); sfx(Sfx.COIN, 1f) },
                Modifier.fillMaxWidth(.8f).testTag("claim_daily"), icon = GameIcons.Gift, enabled = status.canClaim,
            )
            if (progress.entitlements.premium) OutlinedTitle(stringResource(R.string.premium_doubles), style = MaterialTheme.typography.titleMedium, strokeWidth = 4.5f.dp)
        }
    }
}

@Composable
private fun DayTile(day: Int, reward: Reward, collected: Boolean, today: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .heightIn(min = 104.dp)
            .background(if (today) Color(0xFFFFE28A) else if (collected) Color(0xFFD6EDC4) else Color(0xFFFFFDF6), shape)
            .border(if (today) 4.dp else 2.dp, if (today) GameColors.Orange else Color(0xFFE9CFA2), shape)
            .semantics(mergeDescendants = true) { }
            .padding(6.dp),
        Arrangement.SpaceBetween, Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.day_n, day), color = GameColors.InkSoft, style = MaterialTheme.typography.labelMedium)
        if (collected) Icon(GameIcons.Check, stringResource(R.string.collected), Modifier.size(36.dp), tint = GameColors.Green)
        else Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (reward.coins > 0) CoinIcon(30.dp)
            reward.boosters.keys.forEach { Icon(it.icon, stringResource(it.label), Modifier.size(if (reward.boosters.size > 1) 26.dp else 36.dp), tint = GameColors.Orange) }
        }
        val amount = if (reward.coins > 0) reward.coins else reward.boosters.values.max()
        Text(if (reward.coins > 0) "$amount" else "×$amount", color = GameColors.Ink, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun AchievementsScreen(menu: MenuViewModel, onBack: () -> Unit) {
    val sfx = LocalSfx.current
    ProgressScreen(stringResource(R.string.achievements_short), menu, onBack) { progress ->
        LazyColumn(
            Modifier.fillMaxSize().testTag("achievement_list"),
            contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(Achievements.all.sortedByDescending { it.isClaimable(progress) }, key = { it.id }) { achievement ->
                AchievementRow(achievement, progress) {
                    menu.claimAchievement(achievement.id)
                    sfx(Sfx.COIN, 1f)
                }
            }
        }
    }
}

@Composable
private fun AchievementRow(achievement: Achievement, progress: PlayerProgress, onClaim: () -> Unit) {
    val claimed = achievement.id in progress.claimedAchievements
    val current = achievement.current(progress)
    Panel(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (claimed) GameIcons.Check else GameIcons.Trophy, null, Modifier.size(42.dp),
                tint = when {
                    claimed -> GameColors.Green
                    achievement.isUnlocked(progress) -> GameColors.GoldDeep
                    else -> GameColors.Disabled
                },
            )
            Column(Modifier.weight(1f)) {
                Text(stringResource(achievement.title), color = GameColors.Ink, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(achievement.description), color = GameColors.InkSoft, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GameProgressBar(current / achievement.target.toFloat(), Modifier.weight(1f), if (claimed) GameColors.Green else GameColors.Orange)
                    Text(
                        "$current/${achievement.target}", Modifier.width(78.dp),
                        color = GameColors.Ink, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End,
                    )
                }
            }
            if (!claimed) Box(Modifier.width(84.dp), Alignment.Center) {
                if (achievement.isUnlocked(progress)) ChunkyButton(
                    onClaim, Modifier.fillMaxWidth().testTag("claim_${achievement.id}"), corner = 14.dp,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                ) {
                    CoinIcon(20.dp)
                    Spacer(Modifier.width(4.dp))
                    Text("${achievement.coins}")
                } else Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoinIcon(20.dp)
                    Text("${achievement.coins}", color = GameColors.InkSoft, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
