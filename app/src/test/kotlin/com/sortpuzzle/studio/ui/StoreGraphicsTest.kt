package com.sortpuzzle.studio.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sortpuzzle.studio.R
import com.sortpuzzle.studio.game.LocalGame
import com.sortpuzzle.studio.game.fruity.FruityGame
import com.sortpuzzle.studio.ui.components.ContainerImage
import com.sortpuzzle.studio.ui.components.ItemImage
import com.sortpuzzle.studio.ui.components.LocalSprites
import com.sortpuzzle.studio.ui.components.OutlinedTitle
import com.sortpuzzle.studio.ui.components.SpriteSheet
import com.sortpuzzle.studio.ui.theme.GameColors
import com.sortpuzzle.studio.ui.theme.SortTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Paints the Google Play graphics from the game's own art. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w512dp-h250dp-land-xhdpi")
class StoreGraphicsTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun save(name: String, bitmap: Bitmap) {
        val file = File(System.getProperty("screenshots.dir"), "store/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The launcher icon as phones show it: the middle 72 of 108 units, unmasked because Play rounds it. */
    @Test fun `icon`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ContextCompat.getColor(context, R.color.icon_background))
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)!!.run {
            setBounds(-128, -128, 640, 640)
            draw(canvas)
        }
        assertEquals(255, AndroidColor.alpha(bitmap.getPixel(0, 0)))
        save("icon-512", bitmap)
    }

    @Test fun `feature graphic`() {
        rule.setContent {
            val sprites = remember { SpriteSheet(FruityGame) }
            CompositionLocalProvider(LocalGame provides FruityGame, LocalSprites provides sprites) { SortTheme { FeatureGraphic() } }
        }
        rule.waitForIdle()
        val view = (rule.onNode(isRoot()).fetchSemanticsNode().root as ViewRootForTest).view
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bitmap)) }
        assertEquals(1024 to 500, bitmap.width to bitmap.height)
        save("feature-1024x500", bitmap)
    }

    @Composable
    private fun FeatureGraphic() = Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { FruityGame.world(1).paintBackground(this) }
        OutlinedTitle(
            stringResource(R.string.app_name).replace(' ', '\n'),
            Modifier.width(306.dp).align(Alignment.CenterStart).padding(start = 34.dp),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 76.sp, lineHeight = 68.sp),
            outline = GameColors.Ink, fill = GameColors.Gold, strokeWidth = 14.dp,
        )
        Row(
            Modifier.fillMaxHeight().align(Alignment.CenterEnd).padding(end = 28.dp, bottom = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.Bottom,
        ) {
            Basket(listOf(6, 6, 6, 6))
            Basket(listOf(2, 3, 3))
            Basket(listOf(9, 0, 0))
        }
        ItemImage(0, ITEM.dp, Modifier.align(Alignment.TopEnd).offset(x = (-32).dp, y = 7.dp).rotate(-14f))
    }

    @Composable
    private fun Basket(items: List<Int>) = ContainerImage(FruityGame.containerStyles.first(), (ITEM * 1.2f).dp, (ITEM * 3.95f).dp) {
        Box(Modifier.width((ITEM * 1.2f).dp).offset(y = (ITEM * 3.95f).dp), Alignment.TopCenter) {
            items.forEachIndexed { slot, type -> ItemImage(type, ITEM.dp, Modifier.offset(y = (-ITEM * (1.2f + slot * .88f)).dp)) }
        }
    }

    private companion object { const val ITEM = 46f }
}
