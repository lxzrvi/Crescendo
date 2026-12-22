package com.lxzrvi.crescendo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.lxzrvi.crescendo.ui.PremiumDockApp
import com.lxzrvi.crescendo.ui.intro.CrescendoIntro

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            // Survives rotation, so the intro only plays once per launch.
            var introDone by rememberSaveable { mutableStateOf(false) }

            Crossfade(
                targetState = introDone,
                animationSpec = tween(durationMillis = 500),
                label = "intro",
            ) { done ->
                if (done) PremiumDockApp()
                else CrescendoIntro(onFinished = { introDone = true })
            }
        }
    }
}
