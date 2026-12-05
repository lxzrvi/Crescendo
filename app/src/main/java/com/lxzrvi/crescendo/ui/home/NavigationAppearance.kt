@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lxzrvi.crescendo.ui.home

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.MusicPreferences
import com.lxzrvi.crescendo.ui.components.DesignStyleSelector
import com.lxzrvi.crescendo.ui.theme.styledCorner
import com.lxzrvi.crescendo.ui.theme.AppText
import com.lxzrvi.crescendo.ui.theme.UiStyle
import com.lxzrvi.crescendo.ui.theme.LocalDefaultAccent
import com.lxzrvi.crescendo.ui.theme.useDarkTextOnAccent
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.rememberPrismalCanvasSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal enum class AppThemeMode(val label: String) { System("System"), Dark("Dark"), Light("Light") }
internal enum class AccentChoice(val label: String, val color: Color) {
    Crescendo("Default", Color(0xFFF2293A)), Coral("Coral", Color(0xFFF36F66)),
    Violet("Violet", Color(0xFFAA76EF)), Ocean("Blue", Color(0xFF4B9FF5)), Mint("Mint", Color(0xFF45C9A1)),
    Custom("Custom", Color(0xFFF2293A)),
}
internal data class NavigationAppearance(
    val liveBlur: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.System,
    val accent: AccentChoice = AccentChoice.Crescendo,
    val customAccentArgb: Int = 0xFFF2293A.toInt(),
    val uiStyle: UiStyle = UiStyle.Crescendo,
    val backgroundPhotoVersion: Long = 0,
    val photoBlur: Float = 12f,
    val photoDim: Float = 0.55f,
    val animateHero: Boolean = true,
)
internal class NavigationAppearancePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("navigation_appearance", Context.MODE_PRIVATE)
    fun load(): NavigationAppearance = NavigationAppearance(
        liveBlur = prefs.getBoolean("live_blur", true),
        themeMode = enumValues<AppThemeMode>().firstOrNull { it.name == prefs.getString("theme_mode", null) } ?: AppThemeMode.System,
        accent = enumValues<AccentChoice>().firstOrNull { it.name == prefs.getString("accent", null) } ?: AccentChoice.Crescendo,
        customAccentArgb = prefs.getInt("custom_accent", 0xFFF2293A.toInt()) or (0xFF shl 24),
        uiStyle = enumValues<UiStyle>().firstOrNull { it.name == prefs.getString("ui_style", null) } ?: UiStyle.Crescendo,
        backgroundPhotoVersion = prefs.getLong("background_photo_version", 0),
        photoBlur = prefs.getFloat("photo_blur", 12f).coerceIn(0f, 24f),
        photoDim = prefs.getFloat("photo_dim", 0.55f).coerceIn(0.20f, 0.85f),
        animateHero = prefs.getBoolean("animate_hero", true),
    )
    fun save(appearance: NavigationAppearance) {
        prefs.edit().putBoolean("live_blur", appearance.liveBlur).putString("theme_mode", appearance.themeMode.name)
            .putString("accent", appearance.accent.name).putInt("custom_accent", appearance.customAccentArgb)
            .putString("ui_style", appearance.uiStyle.name).putLong("background_photo_version", appearance.backgroundPhotoVersion)
            .putFloat("photo_blur", appearance.photoBlur.coerceIn(0f, 24f))
            .putFloat("photo_dim", appearance.photoDim.coerceIn(0.20f, 0.85f))
            .putBoolean("animate_hero", appearance.animateHero).remove("blur_radius").remove("blur_type").apply()
    }
}
internal fun NavigationAppearance.accentColor(): Color? = when (accent) {
    AccentChoice.Crescendo -> null // Use the current style's native/default accent.
    AccentChoice.Custom -> Color(customAccentArgb)
    else -> accent.color
}

@Composable
internal fun navigationSolidColor(dark: Boolean): Color = when (com.lxzrvi.crescendo.ui.theme.LocalUiStyle.current) {
    UiStyle.Crescendo -> if (dark) Color(0xFF252529) else Color(0xFFF6F4F4)
    else -> MaterialTheme.colorScheme.surfaceContainerHigh
}
internal fun settingsSurfaceColor(dark: Boolean): Color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.045f)

/** Prismal's grouped liquid-glass settings style, retaining Crescendo's existing preferences. */
@Composable
internal fun NavigationBlurSettings(
    appearance: NavigationAppearance,
    onChange: (NavigationAppearance) -> Unit,
    music: MusicPreferences,
    onMusicChange: (MusicPreferences) -> Unit,
    sleepDeadlineMs: Long,
    onSleepTimer: (Int) -> Unit,
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    backdrop: PrismalBackdrop,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val context = LocalContext.current
    val store = remember(context) { BackgroundPhotoStore(context) }
    val scope = rememberCoroutineScope()
    val latestAppearance by rememberUpdatedState(appearance)
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var editingAccent by remember { mutableStateOf(false) }
    var editingName by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            importing = true; error = null
            if (store.importPhoto(uri)) {
                onChange(latestAppearance.copy(backgroundPhotoVersion = System.currentTimeMillis().coerceAtLeast(1L)))
            } else error = "Couldn't use this image. Please choose another photo."
            importing = false
        }
    }
    val solidColor = navigationSolidColor(dark)
    val solidDraw: DrawScope.() -> Unit = remember(solidColor) { { drawRect(solidColor) } }
    val solidBackdrop = rememberPrismalCanvasSource(solidDraw)
    val source = if (appearance.liveBlur) backdrop else solidBackdrop

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(styledCorner(22.dp)))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(
                colors.primary.copy(alpha = 0.30f), colors.surfaceVariant.copy(alpha = 0.80f))))
            .padding(18.dp)) {
            Column {
                Text("Made for $profileName", color = colors.onBackground, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Text("Your sound, your space, your way.", color = colors.onBackground.copy(alpha = 0.66f), fontSize = 13.sp)
                TextButton(onClick = { editingName = true }) { Text("Edit name") }
            }
        }
        SettingsHeader("Interface")
        GlassSettingsGroup(source, dark) {
            Text("Design style", color = colors.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("Applies across the app", color = colors.onBackground.copy(alpha = 0.60f), fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            DesignStyleSelector(appearance.uiStyle, { onChange(appearance.copy(uiStyle = it)) })
            GlassDivider()
            Text("Theme", color = colors.onBackground, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.height(9.dp))
            SolidThemeSegments(appearance.themeMode, dark) { mode ->
                onChange(appearance.copy(themeMode = mode))
            }
            GlassDivider()
            Text("Accent color", color = colors.onBackground, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            FlowRow(Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AccentChoice.entries.forEach { accent ->
                    val selectedAccent = appearance.accent == accent
                    val swatch = when (accent) {
                        AccentChoice.Custom -> Color(appearance.customAccentArgb)
                        AccentChoice.Crescendo -> LocalDefaultAccent.current
                        else -> accent.color
                    }
                    val foreground = if (useDarkTextOnAccent(swatch.luminance())) Color.Black else Color.White
                    // A larger hit target wraps each colored swatch, including in narrow windows.
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .clickable(role = Role.RadioButton) {
                            if (accent == AccentChoice.Custom) editingAccent = true
                            else onChange(appearance.copy(accent = accent))
                        }.semantics { contentDescription = if (accent == AccentChoice.Custom) "Choose custom accent" else accent.label
                            this.selected = selectedAccent }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(swatch), contentAlignment = Alignment.Center) {
                            if (selectedAccent) Icon(painterResource(R.drawable.ic_home_check), contentDescription = null,
                                tint = foreground, modifier = Modifier.size(18.dp))
                            else if (accent == AccentChoice.Custom) Text("+", color = foreground,
                                fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            GlassDivider()
            SettingSwitch("Live glass blur", "Blur navigation, player and controls", appearance.liveBlur, source) {
                onChange(appearance.copy(liveBlur = it))
            }
            GlassDivider()
            SettingSwitch("Moving cover colors", "Animate covers and mood cards", appearance.animateHero, source) {
                onChange(appearance.copy(animateHero = it))
            }
        }
        Spacer(Modifier.height(6.dp))
        SettingsHeader("Playback & privacy")
        GlassSettingsGroup(source, dark) {
            SettingSwitch("Skip silence", "Skip silent sections during playback", music.skipSilence, source) {
                onMusicChange(music.copy(skipSilence = it))
            }
            GlassDivider()
            SettingSwitch("Pause on unplug", "Pause when headphones disconnect", music.pauseOnUnplug, source) {
                onMusicChange(music.copy(pauseOnUnplug = it))
            }
            GlassDivider()
            SettingSwitch("Hide short songs", "Hide tracks shorter than 30 seconds", music.hideShortSongs, source) {
                onMusicChange(music.copy(hideShortSongs = it))
            }
            GlassDivider()
            SettingSwitch("Haptic feedback", "Feel ticks for navigation and player gestures", music.haptics, source) {
                onMusicChange(music.copy(haptics = it))
            }
            GlassDivider()
            SettingSwitch("Online lyrics", "If local lyrics are missing, send title, artist, album and duration to LRCLIB and, if needed, SyncLRC. Each service sees your IP.", music.onlineLyrics, source) {
                onMusicChange(music.copy(onlineLyrics = it))
            }
            GlassDivider()
            SleepTimerSetting(sleepDeadlineMs, onSleepTimer)
        }
        Spacer(Modifier.height(6.dp))
        SettingsHeader("Home background")
        GlassSettingsGroup(source, dark) {
            Text("Background photo", color = colors.onBackground, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text("Shown on Home · saved privately on this device", color = colors.onBackground.copy(alpha = 0.6f), fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = !importing, onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(if (importing) "Adding…" else if (appearance.backgroundPhotoVersion > 0) "Replace photo" else "Choose photo") }
                if (appearance.backgroundPhotoVersion > 0) TextButton(onClick = {
                    store.remove(); onChange(appearance.copy(backgroundPhotoVersion = 0))
                }) { Text("Remove") }
            }
            if (error != null) Text(error!!, color = colors.error, fontSize = 12.sp)
            if (appearance.backgroundPhotoVersion > 0) {
                GlassDivider()
                Text("Photo blur · ${appearance.photoBlur.roundToInt()}", color = colors.onBackground, fontSize = 14.sp)
                Slider(value = appearance.photoBlur, onValueChange = { onChange(appearance.copy(photoBlur = it)) },
                    valueRange = 0f..24f, colors = settingSliderColors())
                Text("Photo dim · ${(appearance.photoDim * 100).roundToInt()}%", color = colors.onBackground, fontSize = 14.sp)
                Slider(value = appearance.photoDim, onValueChange = { onChange(appearance.copy(photoDim = it)) },
                    valueRange = 0.20f..0.85f, colors = settingSliderColors())
            }
        }
    }
    if (editingAccent) {
        var hex by remember(appearance.customAccentArgb) {
            mutableStateOf("%06X".format(appearance.customAccentArgb and 0xFFFFFF))
        }
        val parsed = parseAccentHex(hex)
        AlertDialog(onDismissRequest = { editingAccent = false }, title = { Text("Custom accent") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Enter a six-digit RGB color.")
                    OutlinedTextField(value = hex, onValueChange = { hex = it.take(7) },
                        singleLine = true, label = { Text("Hex color, for example F2293A") },
                        isError = hex.isNotEmpty() && parsed == null)
                    Box(Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(12.dp))
                        .background(parsed?.let { Color(it) } ?: colors.surfaceVariant))
                }
            },
            confirmButton = { TextButton(enabled = parsed != null, onClick = {
                if (parsed != null) onChange(appearance.copy(accent = AccentChoice.Custom, customAccentArgb = parsed))
                editingAccent = false
            }) { Text("Use color") } },
            dismissButton = { TextButton(onClick = { editingAccent = false }) { Text("Cancel") } })
    }
    if (editingName) {
        var name by remember(profileName) { mutableStateOf(profileName) }
        AlertDialog(onDismissRequest = { editingName = false }, title = { Text("Your name") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(28) },
                singleLine = true, label = { Text("Name") }) },
            confirmButton = { TextButton(enabled = name.trim().isNotEmpty(), onClick = {
                onProfileNameChange(name.trim()); editingName = false
            }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editingName = false }) { Text("Cancel") } })
    }
}

internal fun parseAccentHex(value: String): Int? {
    val text = value.trim().removePrefix("#")
    if (text.length != 6 || text.any { it !in '0'..'9' && it !in 'A'..'F' && it !in 'a'..'f' }) return null
    return (0xFF000000L or text.toLong(16)).toInt()
}

/** A solid, sliding selector; unlike the surrounding cards it never samples live glass. */
@Composable
private fun SolidThemeSegments(current: AppThemeMode, dark: Boolean, onSelect: (AppThemeMode) -> Unit) {
    val items = AppThemeMode.entries
    BoxWithConstraints(Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(13.dp))
        .background(if (dark) Color(0xFF25252B) else Color(0xFFE7E7EC))) {
        val segment = maxWidth / items.size.toFloat()
        val position by animateDpAsState(segment * items.indexOf(current).coerceAtLeast(0).toFloat(),
            spring(dampingRatio = 0.88f, stiffness = 420f), label = "solidThemeSelection")
        Box(Modifier.offset(x = position).width(segment).height(42.dp).padding(3.dp)
            .clip(RoundedCornerShape(10.dp)).background(if (dark) Color(0xFF55555F) else Color.White))
        Row(Modifier.fillMaxWidth().height(42.dp)) {
            items.forEach { mode ->
                Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.RadioButton) { onSelect(mode) }
                    .semantics { selected = current == mode; contentDescription = "${mode.label} theme" },
                    contentAlignment = Alignment.Center) {
                    Text(mode.label, color = if (dark) Color.White else Color(0xFF202026),
                        style = AppText.settingsDetail, fontWeight = if (current == mode) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SleepTimerSetting(deadlineMs: Long, onSelectMinutes: (Int) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(deadlineMs) {
        now = System.currentTimeMillis()
        while (deadlineMs > now) {
            delay(10_000)
            now = System.currentTimeMillis()
        }
    }
    val remaining = ((deadlineMs - now).coerceAtLeast(0L) + 59_999L) / 60_000L
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text("Sleep timer", style = AppText.settingsTitle, color = MaterialTheme.colorScheme.onBackground)
            Text(if (remaining > 0L) "$remaining min remaining" else "Off · pause playback after a set time",
                style = AppText.settingsDetail, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f))
        }
        TextButton(onClick = { choosing = true }) { Text(if (remaining > 0L) "Change" else "Set") }
    }
    if (choosing) AlertDialog(onDismissRequest = { choosing = false }, title = { Text("Sleep timer") },
        text = {
            Column {
                listOf(15, 30, 45, 60, 90).forEach { minutes ->
                    TextButton(onClick = { onSelectMinutes(minutes); choosing = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("$minutes minutes")
                    }
                }
                if (deadlineMs > 0L) TextButton(onClick = { onSelectMinutes(0); choosing = false },
                    modifier = Modifier.fillMaxWidth()) { Text("Turn off") }
                Text("Playback continues in the background until the timer ends.", style = AppText.settingsDetail,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        },
        confirmButton = { TextButton(onClick = { choosing = false }) { Text("Cancel") } })
}

@Composable
private fun SettingsHeader(title: String) {
    Text(title.uppercase(), color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
        fontSize = 12.sp, letterSpacing = 0.7.sp, modifier = Modifier.padding(start = 12.dp, top = 4.dp))
}

@Composable
private fun GlassSettingsGroup(backdrop: PrismalBackdrop, dark: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    val radius = styledCorner(22.dp)
    val shape = remember(radius) { PrismalRoundedRectangle(radius) }
    Column(Modifier.fillMaxWidth().drawPrismalGlass(
        backdrop = backdrop, shape = { shape }, specular = null, depthShadow = null,
        effects = { applyPrismalGlassEffects(density = density, adaptiveLuminance = false, luminance = 0.5f,
            blurRadiusPx = with(density) { 10.dp.toPx() }, refractionHeightPx = with(density) { 16.dp.toPx() },
            refractionAmountPx = with(density) { 25.dp.toPx() }) },
        onDrawSurface = { drawRect(if (dark) Color(0xFF171719).copy(alpha = 0.50f) else Color.White.copy(alpha = 0.56f)) },
    ).clip(RoundedCornerShape(radius)).padding(16.dp), content = content)
}

@Composable
private fun GlassDivider() {
    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp).height(0.5.dp)
        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)))
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, backdrop: PrismalBackdrop, onCheckedChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val thumbX by animateDpAsState(if (checked) 24.dp else 2.dp, spring(stiffness = 450f), label = "glassToggle")
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = colors.onBackground, style = AppText.settingsTitle)
            Text(subtitle, color = colors.onBackground.copy(alpha = 0.62f), style = AppText.settingsDetail)
        }
        Box(Modifier.width(54.dp).height(32.dp).clip(PrismalCapsule())
            .background(if (checked) colors.primary else colors.onBackground.copy(alpha = 0.20f))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { contentDescription = title }, contentAlignment = Alignment.CenterStart) {
            Box(Modifier.offset(x = thumbX).size(28.dp).drawPrismalGlass(
                backdrop = backdrop, shape = { PrismalCapsule() }, specular = null, depthShadow = null,
                effects = { applyPrismalGlassEffects(density = density, adaptiveLuminance = false, luminance = 0.5f,
                    blurRadiusPx = with(density) { 6.dp.toPx() }, refractionHeightPx = with(density) { 9.dp.toPx() },
                    refractionAmountPx = with(density) { 16.dp.toPx() }) },
                onDrawSurface = { drawRect(Color.White.copy(alpha = 0.72f)) },
            ))
        }
    }
}

@Composable
private fun settingSliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f),
)
