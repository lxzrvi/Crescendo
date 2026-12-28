package com.lxzrvi.crescendo.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.detail.PopMenu
import com.lxzrvi.crescendo.ui.theme.AppFont
import com.lxzrvi.crescendo.ui.theme.FontSettings
import dev.chrisbanes.haze.HazeState

/** The floating list of typefaces; the last one takes a font file from the phone. */
object FontCard {
    var open by mutableStateOf(false)
}

@Composable
fun FontCardHost(haze: HazeState) {
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !FontSettings.setCustom(context, uri)) Toast.makeText(context, "That file is not a font", Toast.LENGTH_SHORT).show()
    }
    if (!FontCard.open) return
    PopMenu(haze, null, onGone = { FontCard.open = false }) { close ->
        AppFont.entries.forEach { font ->
            val on = FontSettings.current == font
            Row(
                Modifier.fillMaxWidth()
                    .clickable(null, null) {
                        if (font == AppFont.CUSTOM) close { pick.launch(arrayOf("font/*", "application/octet-stream", "application/x-font-ttf")) }
                        else FontSettings.set(font)
                    }
                    .padding(horizontal = 22.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (font == AppFont.CUSTOM) "Custom file…" else font.label, color = Color.White, fontSize = 16.sp,
                    fontFamily = font.family, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f),
                )
                if (on) Icon(Ios.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}
