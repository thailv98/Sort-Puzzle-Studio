package com.sortpuzzle.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.sortpuzzle.studio.ui.SortGameApp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val container get() = (application as SortApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(transparent), SystemBarStyle.dark(transparent))
        lifecycleScope.launch {
            container.progress.progress.filterNotNull().map { it.settings }.distinctUntilChanged()
                .collect(container.sound::applySettings)
        }
        setContent { SortGameApp(container) }
    }

    override fun onStart() {
        super.onStart()
        container.sound.onForeground()
    }

    override fun onStop() {
        container.sound.onBackground()
        super.onStop()
    }
}
