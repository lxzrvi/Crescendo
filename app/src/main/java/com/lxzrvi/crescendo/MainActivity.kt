package com.lxzrvi.crescendo

import com.lxzrvi.crescendo.ui.settings.EqPanelHost
import com.lxzrvi.crescendo.data.UiPrefs
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.lxzrvi.crescendo.data.RecentSearches
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.lxzrvi.crescendo.core.cri.artwork.CRIArtworkResolver
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.Favorites
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.data.LyricsHub
import com.lxzrvi.crescendo.data.Saved
import com.lxzrvi.crescendo.data.CustomCovers
import com.lxzrvi.crescendo.data.YouTubeMusic
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager as PlayerController
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingHost
import com.lxzrvi.crescendo.ui.PremiumDockApp
import com.lxzrvi.crescendo.ui.intro.CrescendoIntro
import com.lxzrvi.crescendo.ui.onboarding.CrescendoOnboardingApp
import com.lxzrvi.crescendo.ui.theme.CrescendoTheme

private const val PREFS = "crescendo"
private const val KEY_ONBOARDED = "onboarding_done"

private enum class Stage { Intro, Onboarding, App }

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* optional: media notification */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        YouTubeMusic.init(this)
        CRIArtworkResolver.init(this)
        Favorites.init(this)
        Saved.init(this)
        com.lxzrvi.crescendo.data.Follows.init(this)
        com.lxzrvi.crescendo.data.Marks.init(this)
        CustomCovers.init(this)
        RecentSearches.init(this)
        LocalStore.init(this)
        LyricsHub.init(this)
        Downloads.init(this)
        PlayerController.connect(this)
        com.lxzrvi.crescendo.data.Reque.init(this)
        com.lxzrvi.crescendo.data.Accent.init(this)
        UiPrefs.init(this)
        com.lxzrvi.crescendo.data.Options.init(this)
        com.lxzrvi.crescendo.data.Online.init(this)
        clearOldCache()
        com.lxzrvi.crescendo.data.PlaybackPrefs.init(this)
        com.lxzrvi.crescendo.widget.WidgetHub.start(this)
        UiPrefs.applyFps(this)
        askNotificationPermission()

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        setContent {
            CrescendoTheme {
                // Survives rotation, so the intro only plays once per launch.
                var stage by rememberSaveable {
                    mutableStateOf(if (UiPrefs.skipIntro && prefs.getBoolean(KEY_ONBOARDED, false)) Stage.App else Stage.Intro)
                }

                /* the two size settings scale every dp and sp in the app */
                val base = LocalDensity.current
                val sized = Density(base.density * UiPrefs.uiScale, base.fontScale * UiPrefs.textScale)
                CompositionLocalProvider(LocalDensity provides sized) {
                AnimatedContent(
                    targetState = stage,
                    modifier = Modifier.fillMaxSize().background(Color.Black),
                    transitionSpec = {
                        // Incoming screen fades + settles in from 96%; outgoing fades out quickly.
                        (fadeIn(tween(520, delayMillis = 80, easing = LinearOutSlowInEasing)) +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(600, delayMillis = 80, easing = LinearOutSlowInEasing))) togetherWith
                            (fadeOut(tween(260, easing = FastOutSlowInEasing)) +
                                scaleOut(targetScale = 1.02f, animationSpec = tween(260, easing = FastOutSlowInEasing)))
                    },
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

                        Stage.App -> Box(Modifier.fillMaxSize()) {
                            PremiumDockApp()
                            NowPlayingHost()
                            /* above the player, which also opens it */
                            EqPanelHost()
                        }
                    }
                }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing && !com.lxzrvi.crescendo.widget.WidgetHub.hasWidgets(this)) PlayerController.disconnect()
        super.onDestroy()
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Empties the cover cache when the period chosen in Settings has passed. */
    private fun clearOldCache() {
        val options = com.lxzrvi.crescendo.data.Options
        val days = options.int("clearDays")
        if (days == 0) return
        val now = (System.currentTimeMillis() / 86_400_000L).toInt()
        if (now - options.int("clearedOn") < days) return
        options.set("clearedOn", now)
        val app = applicationContext
        Thread { coil3.SingletonImageLoader.get(app).diskCache?.clear() }.start()
    }
}
