package com.lxzrvi.crescendo.ui.settings

import com.lxzrvi.crescendo.ui.Wallpaper
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import com.lxzrvi.crescendo.ui.nowplaying.softBlur
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lxzrvi.crescendo.data.Accent
import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.detail.SegmentBar
import com.lxzrvi.crescendo.ui.music.MusicColors
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingSheet

/* The pieces of the settings design: flat cards, no borders, one accent. */

internal val Danger = Color(0xFFEF4444)
private val Grey = Color(0xFF8E8E93)

internal val MusicColors.dark: Boolean get() = bg.luminance() < .5f
internal val MusicColors.card: Color
    get() = (if (dark) Color(0xFF141414) else Color.White).let {
        if (com.lxzrvi.crescendo.ui.Wallpaper.on) it.copy(alpha = com.lxzrvi.crescendo.ui.Wallpaper.cardAlpha) else it
    }

/** The chosen accent, or the cover's while it has a colour of its own, or plain blue. */
internal val accent: Color
    get() {
        val c = Accent.argb?.let { Color(it) } ?: NowPlayingSheet.accent
        val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toArgb(), it) }
        return if (Accent.argb != null || hsv[1] > .25f && hsv[2] > .35f) c else Color(0xFF3B82F6)
    }

internal fun onAccent(c: Color): Color = if (c.luminance() > .55f) Color.Black else Color.White

/** A tick under the finger, unless it was switched off. */
@Composable
internal fun rememberTick(): () -> Unit {
    val view = LocalView.current
    return remember(view) { { if (Options.flag("haptics", true)) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } }
}

@Composable
internal fun Label(colors: MusicColors, text: String) {
    /* dark or light ink, going by what is really behind: the page's own colour, or the picture under its veil */
    val ground = if (!Wallpaper.on) colors.bg.luminance() else if (colors.dark) Wallpaper.light * .58f else Wallpaper.light * .5f + .5f
    val ink = if (ground < .4f) Color.White else Color(0xFF111111)
    Text(
        text, color = ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-.3).sp,
        style = if (Wallpaper.on) LocalTextStyle.current.copy(shadow = Shadow(if (ground < .4f) Color.Black.copy(.6f) else Color.White.copy(.7f), blurRadius = 8f)) else LocalTextStyle.current,
        modifier = Modifier.padding(start = 14.dp, bottom = 9.dp),
    )
}

@Composable
internal fun Card(colors: MusicColors, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(colors.card).padding(4.dp)) { content() }
}

private val compact: Boolean get() = Options.int("density") == 1

@Composable
internal fun Line(
    colors: MusicColors,
    icon: ImageVector?,
    title: String,
    detail: String? = null,
    tone: Color = colors.fg,
    click: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val tick = rememberTick()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .then(if (click != null) Modifier.clickable { tick(); click() } else Modifier)
            .padding(horizontal = if (compact) 14.dp else 16.dp, vertical = if (compact) 9.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = if (tone == Danger) Danger else Grey, modifier = Modifier.padding(end = 14.dp).size(22.dp))
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = tone, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            if (detail != null) Text(detail, color = Grey, fontSize = 11.5.sp, lineHeight = 15.sp)
        }
        trailing()
    }
}

@Composable
internal fun Badge(colors: MusicColors, text: String) {
    Text(
        text, color = colors.fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(CircleShape).background(colors.fill).padding(horizontal = 11.dp, vertical = 5.dp),
    )
}

/** A category or heading: the arrow leads, on the left. */
@Composable
internal fun Step(colors: MusicColors, title: String, detail: String?, icon: ImageVector, open: () -> Unit) {
    val tick = rememberTick()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { tick(); open() }
            .padding(horizontal = 12.dp, vertical = if (compact) 11.dp else 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(colors.fill), Alignment.Center) {
            Icon(Ios.ChevronRight, null, tint = colors.fg, modifier = Modifier.size(15.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, color = colors.fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (detail != null) Text(detail, color = Grey, fontSize = 11.5.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(icon, null, tint = Grey, modifier = Modifier.size(21.dp))
    }
}

/** Opens a page of its own. */
@Composable
internal fun Go(colors: MusicColors, icon: ImageVector, title: String, value: String? = null, detail: String? = null, open: () -> Unit) {
    Line(colors, icon, title, detail, click = open) {
        if (value != null) Badge(colors, value)
        Icon(Ios.ChevronRight, null, tint = Grey, modifier = Modifier.padding(start = 8.dp).size(15.dp))
    }
}

@Composable
internal fun Toggle(colors: MusicColors, icon: ImageVector?, title: String, on: Boolean, detail: String? = null, set: (Boolean) -> Unit) {
    val track by animateColorAsState(if (on) accent else colors.fill, label = "track")
    val at by animateDpAsState(if (on) 23.dp else 3.dp, label = "thumb")
    Line(colors, icon, title, detail, click = { set(!on) }) {
        Box(Modifier.size(48.dp, 28.dp).clip(CircleShape).background(track)) {
            Box(Modifier.offset(x = at, y = 3.dp).size(22.dp).clip(CircleShape).background(Color.White))
        }
    }
}

/** A full-width pill control. */
@Composable
internal fun Segments(colors: MusicColors, names: List<String>, chosen: Int, pick: (Int) -> Unit) {
    val tick = rememberTick()
    val a = accent
    Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
        SegmentBar(
            names, chosen, null, track = colors.fill, pill = a.copy(if (colors.dark) .85f else .45f), pillHeld = a.copy(.4f), text = colors.fg,
            select = { tick(); pick(it) },
        )
    }
}

/** A value that unfolds into its choices underneath. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Drop(colors: MusicColors, icon: ImageVector, title: String, options: List<String>, chosen: Int, pick: (Int) -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "turn")
    val tick = rememberTick()
    Column {
        Line(colors, icon, title, click = { open = !open }) {
            Badge(colors, options.getOrElse(chosen) { "" })
            Icon(Ios.ChevronDown, null, tint = Grey, modifier = Modifier.padding(start = 8.dp).size(15.dp).graphicsLayer { rotationZ = turn })
        }
        Unfold(open) {
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                options.forEachIndexed { i, name -> Pill(colors, name, i == chosen, tick = true) { tick(); pick(i); open = false } }
            }
        }
    }
}

/**
 * Opens softly: the room grows with a long ease while what is inside comes into focus, and its lower
 * edge stays feathered until it has arrived, so there is never a hard cut.
 */
@Composable
internal fun Unfold(open: Boolean, content: @Composable () -> Unit) {
    val ease = CubicBezierEasing(.2f, 0f, 0f, 1f)
    AnimatedVisibility(
        open,
        enter = expandVertically(tween(460, easing = ease), expandFrom = Alignment.Top) + fadeIn(tween(300, delayMillis = 60)),
        exit = shrinkVertically(tween(360, easing = ease), shrinkTowards = Alignment.Top) + fadeOut(tween(220)),
    ) {
        val there by transition.animateFloat({ tween(440, easing = ease) }, label = "focus") { if (it == EnterExitState.Visible) 1f else 0f }
        Box(
            Modifier.softBlur { (1f - there) * 18.dp.toPx() }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (there < .995f) drawRect(
                        Brush.verticalGradient(0f to Color.Black, (there * .9f) to Color.Black, 1f to Color.Black.copy(there)),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) { content() }
    }
}

@Composable
internal fun Pill(colors: MusicColors, name: String, on: Boolean, tick: Boolean = false, click: () -> Unit) {
    val a = accent
    Row(
        Modifier.clip(CircleShape).background(if (on) a else colors.fill).clickable(onClick = click).padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (on && tick) Icon(Ios.Check, null, tint = onAccent(a), modifier = Modifier.padding(end = 5.dp).size(13.dp))
        Text(name, color = if (on) onAccent(a) else colors.fg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Several of a set may be on at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Chips(colors: MusicColors, title: String, names: List<String>, key: String) {
    val on = Options.text(key).split(',').filter { it.isNotEmpty() }
    val tick = rememberTick()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, color = colors.fg, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 9.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            names.forEach { name ->
                Pill(colors, name, name in on) {
                    tick()
                    Options.set(key, (if (name in on) on - name else on + name).joinToString(","))
                }
            }
        }
    }
}

/** A flat slider with its value beside the name. [set] is called while dragging. */
@Composable
internal fun Slide(
    colors: MusicColors,
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    label: (Float) -> String,
    set: (Float) -> Unit,
) {
    val apply by rememberUpdatedState(set)
    val a = accent
    val span = range.endInclusive - range.start
    val part = ((value - range.start) / span).coerceIn(0f, 1f)
    fun at(x: Float, width: Float) {
        val raw = range.start + (x / width).coerceIn(0f, 1f) * span
        apply((Math.round(raw / step) * step).coerceIn(range.start, range.endInclusive))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = colors.fg, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Badge(colors, label(value))
        }
        Box(
            Modifier.padding(top = 8.dp).fillMaxWidth().height(28.dp)
                /* no thumb: a thick track whose filled part ends in a round tip */
                .drawBehind {
                    val h = 12.dp.toPx()
                    val y = (size.height - h) / 2
                    val round = CornerRadius(h / 2)
                    drawRoundRect(colors.fill, Offset(0f, y), Size(size.width, h), round)
                    drawRoundRect(a, Offset(0f, y), Size(h + part * (size.width - h), h), round)
                }
                .pointerInput(range, step) { detectTapGestures { at(it.x, size.width.toFloat()) } }
                .pointerInput(range, step) {
                    detectHorizontalDragGestures { change, _ -> change.consume(); at(change.position.x, size.width.toFloat()) }
                },
        )
    }
}

@Composable
internal fun Swatches(chosen: Int?, choices: List<Long>, ring: Color, pick: (Int) -> Unit) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        choices.forEach { value ->
            val argb = value.toInt()
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Color(argb))
                    .border(1.dp, ring.copy(.2f), CircleShape).clickable { pick(argb) },
                Alignment.Center,
            ) { if (chosen == argb) Box(Modifier.size(11.dp).clip(CircleShape).background(onAccent(Color(argb)))) }
        }
    }
}

internal class Ask(val title: String, val text: String, val button: String, val yes: () -> Unit)

internal object Confirm {
    var ask by mutableStateOf<Ask?>(null)
}

@Composable
internal fun ConfirmHost(colors: MusicColors) {
    val ask = Confirm.ask ?: return
    Dialog(onDismissRequest = { Confirm.ask = null }) {
        Column(Modifier.width(300.dp).clip(RoundedCornerShape(26.dp)).background(colors.card).padding(20.dp)) {
            Text(ask.title, color = colors.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(ask.text, color = Grey, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Cancel" to false, ask.button to true).forEach { (name, go) ->
                    Box(
                        Modifier.weight(1f).clip(CircleShape).background(if (go) Danger.copy(.18f) else colors.fill)
                            .clickable { Confirm.ask = null; if (go) ask.yes() }.padding(vertical = 12.dp),
                        Alignment.Center,
                    ) { Text(name, color = if (go) Danger else colors.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}
