package com.lxzrvi.crescendo.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.UiPrefs
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.detail.rememberTint
import com.lxzrvi.crescendo.ui.music.MusicColors
import kotlin.math.abs

/** The account at the head of Settings; the picture's own colour washes in from the right. */
@Composable
fun AccountCard(name: String, detail: String, photo: String?, colors: MusicColors, modifier: Modifier = Modifier, action: @Composable () -> Unit) {
    val tint = rememberTint(photo)
    val wash = if (photo == null) colors.fill else tint.dominant
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.surface)
            .drawBehind {
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, wash.copy(.25f), wash.copy(.75f)), startX = size.width * .35f, endX = size.width))
            }
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(58.dp).clip(CircleShape).background(colors.fill), Alignment.Center) {
            if (photo == null) Icon(Ios.User, null, tint = colors.fg, modifier = Modifier.size(28.dp))
            else AsyncImage(photo, null, Modifier.size(58.dp), contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(name, color = colors.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = colors.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        action()
    }
}
