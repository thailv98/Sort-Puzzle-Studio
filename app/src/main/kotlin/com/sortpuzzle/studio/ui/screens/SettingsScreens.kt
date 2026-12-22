package com.sortpuzzle.studio.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sortpuzzle.studio.BuildConfig
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.monetization.AdsManager
import com.sortpuzzle.studio.ui.components.GameDialog
import com.sortpuzzle.studio.ui.components.GameIcons
import com.sortpuzzle.studio.ui.components.ItemImage
import com.sortpuzzle.studio.ui.components.Panel
import com.sortpuzzle.studio.ui.components.TextButtonChunky
import com.sortpuzzle.studio.ui.theme.GameColors

@Composable
fun SettingsScreen(menu: MenuViewModel, ads: AdsManager, onBack: () -> Unit, onAbout: () -> Unit) {
    val privacyOptions by ads.privacyOptionsRequired.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    ProgressScreen(stringResource(R.string.settings), menu, onBack, showCoins = false) { progress ->
        val settings = progress.settings
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally,
        ) {
            Panel(Modifier.fillMaxWidth()) {
                Toggle(GameIcons.Sound, stringResource(R.string.setting_sound), settings.sound, "sound") { on -> menu.updateSettings { it.copy(sound = on) } }
                Toggle(GameIcons.Music, stringResource(R.string.setting_music), settings.music, "music") { on -> menu.updateSettings { it.copy(music = on) } }
                Toggle(GameIcons.Vibration, stringResource(R.string.setting_vibration), settings.vibration, "vibration") { on -> menu.updateSettings { it.copy(vibration = on) } }
            }
            if (privacyOptions && activity != null) {
                TextButtonChunky(stringResource(R.string.privacy_options), { ads.showPrivacyOptions(activity) }, Modifier.fillMaxWidth(), GameColors.Purple)
            }
            TextButtonChunky(stringResource(R.string.about), onAbout, Modifier.fillMaxWidth().testTag("about"), GameColors.Blue, GameIcons.Info)
            TextButtonChunky(stringResource(R.string.reset_progress), { confirmReset = true }, Modifier.fillMaxWidth().testTag("reset"), GameColors.Red, GameIcons.Restart)
        }
    }
    if (confirmReset) GameDialog(stringResource(R.string.reset_progress), { confirmReset = false }) {
        Text(stringResource(R.string.reset_text), color = GameColors.Ink, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        TextButtonChunky(
            stringResource(R.string.reset_confirm), { menu.resetProgress(); confirmReset = false },
            Modifier.fillMaxWidth().testTag("reset_confirm"), GameColors.Red,
        )
        TextButtonChunky(stringResource(R.string.cancel), { confirmReset = false }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Toggle(icon: ImageVector, label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .heightIn(min = 60.dp)
        .toggleable(checked, role = Role.Switch, onValueChange = onChange)
        .testTag("toggle_$tag"),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    Icon(icon, null, Modifier.size(32.dp), tint = GameColors.Orange)
    Text(label, Modifier.weight(1f), color = GameColors.Ink, style = MaterialTheme.typography.titleLarge)
    Switch(
        checked, onCheckedChange = null,
        colors = SwitchDefaults.colors(
            checkedTrackColor = GameColors.Green, checkedThumbColor = Color.White, checkedBorderColor = GameColors.Green,
            uncheckedTrackColor = Color(0xFFD8C6A8), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color(0xFFD8C6A8),
        ),
    )
}

@Composable
fun AboutScreen(menu: MenuViewModel, onBack: () -> Unit) {
    val activity = LocalActivity.current
    val game = LocalGame.current
    ProgressScreen(stringResource(R.string.about), menu, onBack, showCoins = false) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp), Arrangement.spacedBy(14.dp)) {
            Panel(Modifier.fillMaxWidth()) {
                Row(Modifier.align(Alignment.CenterHorizontally)) { listOf(0, 2, 3, 6).forEach { ItemImage(it.coerceAtMost(game.items.lastIndex), 54.dp) } }
                Text(stringResource(R.string.app_name), Modifier.fillMaxWidth(), color = GameColors.Ink, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), Modifier.fillMaxWidth(), color = GameColors.InkSoft, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            Panel(Modifier.fillMaxWidth()) { Text(stringResource(R.string.about_text), color = GameColors.Ink, style = MaterialTheme.typography.bodyLarge) }
            Panel(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.credits), color = GameColors.Ink, style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.credits_text), color = GameColors.InkSoft, style = MaterialTheme.typography.bodyMedium)
            }
            if (BuildConfig.PRIVACY_POLICY_URL.isNotEmpty() && activity != null) TextButtonChunky(
                stringResource(R.string.privacy_policy),
                {
                    try {
                        activity.startActivity(Intent(Intent.ACTION_VIEW, BuildConfig.PRIVACY_POLICY_URL.toUri()))
                    } catch (e: ActivityNotFoundException) {
                        // No browser installed; the policy is also linked from the store listing.
                    }
                },
                Modifier.fillMaxWidth(), GameColors.Blue,
            )
        }
    }
}
