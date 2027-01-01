package com.lxzrvi.crescendo.ui.settings

import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.lxzrvi.crescendo.core.cri.player.CRIEffects
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicColors

/** Opens the phone maker's own sound panel: Dolby Atmos and the like, on phones that have one. */
@Composable
internal fun PhoneSound(colors: MusicColors) {
    val context = LocalContext.current
    val panel = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    Go(colors, Ios.Speaker, "Phone sound effects", detail = "Dolby Atmos or your phone's own equaliser, if it has one") {
        val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
            .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, CRIEffects.current)
            .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        runCatching { panel.launch(intent) }.onFailure { say(context, "This phone has no sound effects panel") }
    }
}
