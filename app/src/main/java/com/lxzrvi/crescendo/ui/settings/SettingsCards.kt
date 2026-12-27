package com.lxzrvi.crescendo.ui.settings

import android.app.Activity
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
import androidx.compose.ui.platform.LocalContext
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

/** One group of settings: its name outside, top left, and its rows in one card. */
@Composable
fun SettingsSection(title: String, colors: MusicColors, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(title, color = colors.fg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-.4).sp, modifier = Modifier.padding(start = 6.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.surface), content = content)
    }
}

/** A short row that opens what belongs to it, so the card stays small. */
@Composable
fun SettingsExpand(icon: ImageVector, title: String, value: String, colors: MusicColors, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "turn")
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SettingsIcon(icon, colors)
            Text(title, color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 12.dp))
            Text(value, color = colors.muted, fontSize = 12.sp, maxLines = 1)
            Icon(Ios.ChevronDown, null, tint = colors.muted, modifier = Modifier.padding(start = 8.dp).size(16.dp).graphicsLayer { rotationZ = turn })
        }
        AnimatedVisibility(open) { Box(Modifier.fillMaxWidth()) { content() } }
    }
}

@Composable
private fun SettingsIcon(icon: ImageVector, colors: MusicColors) {
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(colors.fill), Alignment.Center) {
        Icon(icon, null, tint = colors.fg, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Chips(items: List<String>, chosen: Int, colors: MusicColors, enabled: (Int) -> Boolean = { true }, pick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, name ->
            val on = i == chosen
            val can = enabled(i)
            Box(
                Modifier.weight(1f).height(34.dp).clip(CircleShape).background(if (on) colors.fg else colors.fill)
                    .then(if (can) Modifier.clickable { pick(i) } else Modifier),
                Alignment.Center,
            ) {
                Text(name, color = if (on) colors.bg else colors.fg.copy(if (can) 1f else .3f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

private val TextSizes = listOf(.9f, 1f, 1.1f, 1.2f)
private val Scales = listOf(.9f, 1f, 1.1f)

private fun nearest(list: List<Float>, v: Float) = list.indices.minByOrNull { abs(list[it] - v) } ?: 0

@Composable
fun SizeRows(colors: MusicColors) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Text size", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Chips(listOf("Small", "Default", "Large", "Larger"), nearest(TextSizes, UiPrefs.textScale), colors) { UiPrefs.textScale(TextSizes[it]) }
        Text("UI scale", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 14.dp))
        Chips(listOf("Compact", "Default", "Big"), nearest(Scales, UiPrefs.uiScale), colors) { UiPrefs.uiScale(Scales[it]) }
    }
}

@Composable
fun MotionRows(colors: MusicColors) {
    val activity = LocalContext.current as? Activity
    val rates = remember(activity) { activity?.let { UiPrefs.rates(it) }.orEmpty() }
    val wanted = listOf(0, 60, 90, 120)
    fun can(rate: Int) = rate == 0 || rates.any { abs(it - rate) <= 2 }
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Animation frame rate", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Chips(listOf("Auto", "60 fps", "90 fps", "120 fps"), wanted.indexOf(UiPrefs.fps).coerceAtLeast(0), colors, { can(wanted[it]) }) { i ->
            activity?.let { UiPrefs.fps(it, wanted[i]) }
        }
        Text(
            "This screen: " + if (rates.isEmpty()) "unknown" else rates.joinToString(" / ") { "$it Hz" },
            color = colors.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Liquid effect", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("Live blur and glass across the app", color = colors.muted, fontSize = 11.sp)
            }
            Switch(
                UiPrefs.liquid, { UiPrefs.liquid(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.surface, checkedTrackColor = colors.fg,
                    uncheckedThumbColor = colors.muted, uncheckedTrackColor = colors.fill, uncheckedBorderColor = colors.fill,
                ),
            )
        }
    }
}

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
