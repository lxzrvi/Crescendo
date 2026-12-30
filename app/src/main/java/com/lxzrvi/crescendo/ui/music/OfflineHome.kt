package com.lxzrvi.crescendo.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.DeviceSongs
import kotlinx.coroutines.launch

/** Shown first when there is no internet. */
@Composable
fun OfflineBanner(colors: MusicColors) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Color(0xFFD9822B).copy(.18f)).padding(16.dp),
    ) {
        Text("You are offline", color = colors.fg, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Want to listen online? Check your internet connection.",
            color = colors.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** Offered while the app may not yet read the phone's own music. */
@Composable
fun AllowDeviceSongs(colors: MusicColors) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { allowed -> if (allowed) scope.launch { DeviceSongs.load(context) } }
    Text(
        "Tap to show the songs on this phone", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.fg.copy(.08f))
            .clickable { ask.launch(DeviceSongs.permission) }.padding(14.dp),
    )
}
