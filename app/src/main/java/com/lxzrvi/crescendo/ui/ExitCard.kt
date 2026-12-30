package com.lxzrvi.crescendo.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.ui.detail.frost
import dev.chrisbanes.haze.HazeState

/** Asked before the app closes: a frosted card over the dimmed page. */
@Composable
internal fun ExitCard(visible: Boolean, haze: HazeState, onStay: () -> Unit) {
    val context = LocalContext.current
    /* fades only: a scaled or moved layer would blur the wrong part of the page */
    AnimatedVisibility(visible, enter = fadeIn(tween(220)), exit = fadeOut(tween(160))) {
        BackHandler(onBack = onStay)
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(.45f)).clickable(null, null, onClick = onStay),
            Alignment.Center,
        ) {
            val shape = RoundedCornerShape(28.dp)
            Column(
                Modifier.padding(horizontal = 36.dp).fillMaxWidth()
                    .frost(haze, shape, Color(0xFF17171B).copy(.62f))
                    .border(.6.dp, Color.White.copy(.18f), shape)
                    .clickable(null, null) {}
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Leaving so soon?", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    if (CRIPlayerManager.state.value.playing) "Your music will keep playing in the background."
                    else "There is always one more song waiting for you.",
                    color = Color.White.copy(.7f), fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Choice("Cancel", Color.White.copy(.14f), Color.White, Modifier.weight(1f), onStay)
                    Choice("Okay", Color.White, Color.Black, Modifier.weight(1f)) { context.activity()?.finish() }
                }
            }
        }
    }
}

@Composable
private fun Choice(label: String, fill: Color, ink: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(46.dp).clip(RoundedCornerShape(23.dp)).background(fill).clickable(onClick = onClick),
        Alignment.Center,
    ) { Text(label, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
