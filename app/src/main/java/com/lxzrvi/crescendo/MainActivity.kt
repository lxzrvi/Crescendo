package com.lxzrvi.crescendo

import android.content.Context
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
import com.lxzrvi.crescendo.ui.onboarding.CrescendoOnboardingApp

private const val PREFS = "crescendo"
private const val KEY_ONBOARDED = "onboarding_done"

private enum class Stage { Intro, Onboarding, App }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        setContent {
            // Survives rotation, so the intro only plays once per launch.
            var stage by rememberSaveable { mutableStateOf(Stage.Intro) }

            Crossfade(
                targetState = stage,
                animationSpec = tween(durationMillis = 500),
                label = "stage",
            ) { s ->
                when (s) {
                    Stage.Intro -> CrescendoIntro(
                        onFinished = {
                            stage = if (prefs.getBoolean(KEY_ONBOARDED, false)) Stage.App else Stage.Onboarding
                        },
                    )

                    Stage.Onboarding -> CrescendoOnboardingApp(
                        onComplete = {
                            prefs.edit().putBoolean(KEY_ONBOARDED, true).apply()
                            stage = Stage.App
                        },
                    )

                    Stage.App -> PremiumDockApp()
                }
            }
        }
    }
}
