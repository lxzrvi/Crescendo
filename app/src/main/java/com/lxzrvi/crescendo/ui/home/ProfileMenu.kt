package com.lxzrvi.crescendo.ui.home

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PROFILE_STEP_DP = 62f
private const val PROFILE_STAGGER_MS = 65L

/** Four moving glass nodes around the profile anchor; no extra decorative background shape. */
@Composable
internal fun ProfileMenu(
    profileName: String,
    onNameChange: (String) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    pageInput: HazeInput.Sources,
    liveBlur: Boolean,
    onSettings: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences("profile", android.content.Context.MODE_PRIVATE) }
    val store = remember(context) { BackgroundPhotoStore(context, "crescendo_profile_photo") }
    var photoVersion by remember(prefs) { mutableLongStateOf(prefs.getLong("photo_version", 0L)) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var draftName by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val photo by produceState<Bitmap?>(null, photoVersion) {
        value = if (photoVersion > 0L) withContext(Dispatchers.IO) { store.load(maxSide = 256) } else null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (store.importPhoto(uri)) {
                photoVersion = System.currentTimeMillis().coerceAtLeast(1L)
                prefs.edit().putLong("photo_version", photoVersion).apply()
            } else error = "Couldn't use that photo. Please choose another image."
        }
    }

    val avatar = remember { Animatable(0f) }
    val edit = remember { Animatable(0f) }
    val settings = remember { Animatable(0f) }
    val feedback = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        coroutineScope {
            launch { avatar.animateTo(if (expanded) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 350f)) }
            val items = listOf(edit, settings, feedback)
            val damping = listOf(0.38f, 0.34f, 0.31f)
            items.forEachIndexed { index, node ->
                launch {
                    delay((if (expanded) index else 2 - index) * PROFILE_STAGGER_MS)
                    node.animateTo(if (expanded) 1f else 0f,
                        spring(dampingRatio = damping[index], stiffness = 300f))
                }
            }
        }
    }
    val scrim by animateFloatAsState(if (expanded) 1f else 0f, tween(240), label = "profileScrim")
    val visible = expanded || scrim > 0.001f || edit.value > 0.001f ||
        settings.value > 0.001f || feedback.value > 0.001f
    BackHandler(enabled = expanded) { onExpandedChange(false) }

    val tint = if (dark) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.28f)
    val fallback = if (dark) Color(0xFF222832).copy(alpha = 0.90f) else Color(0xFFF4F5F9).copy(alpha = 0.94f)
    val style = remember(fallback) {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(26.dp)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            // Real blur requires API 31+. Haze supplies a tint on older devices.
            fallbackColorEffect(HazeColorEffect.tint(fallback))
        }
    }
    val sheen = remember(dark) { Brush.verticalGradient(listOf(
        Color.White.copy(alpha = if (dark) 0.15f else 0.18f), Color.Transparent,
        Color.Black.copy(alpha = if (dark) 0.10f else 0.04f),
    )) }
    val avatarProgress = avatar.value
    val editProgress = edit.value
    val settingsProgress = settings.value
    val feedbackProgress = feedback.value
    val shape = remember(avatarProgress, editProgress, settingsProgress, feedbackProgress, rtl, density) {
        val unit = density.density
        val anchorX = (if (rtl) 34f else 116f) * unit
        val anchorY = 34f * unit
        val sign = if (rtl) 1f else -1f
        val baseRadius = (24f + 2f * avatarProgress.coerceIn(0f, 1.2f)) * unit
        val nodes = mutableListOf(GooPrimitive(anchorX, anchorY, baseRadius, baseRadius, baseRadius, 0f))
        fun node(progress: Float, x: Float, y: Float) {
            val p = progress.coerceIn(0f, 1.18f)
            if (p <= 0.001f) return
            val radius = 25f * unit * p.coerceAtMost(1f)
            nodes.add(GooPrimitive(anchorX + sign * x * unit * p, anchorY + y * unit * p,
                radius, radius, radius, 32f * unit * p.coerceAtMost(1f)))
        }
        node(editProgress, PROFILE_STEP_DP, 0f)
        node(settingsProgress, PROFILE_STEP_DP, PROFILE_STEP_DP)
        val fp = feedbackProgress.coerceIn(0f, 1.18f)
        val sp = settingsProgress.coerceIn(0f, 1.18f)
        if (fp > 0.001f) {
            val radius = 25f * unit * fp.coerceAtMost(1f)
            // A separate union (without a vertical neck) preserves the open
            // side of Crescendo's mark instead of making a closed four-node ring.
            nodes.add(GooPrimitive(anchorX, anchorY + PROFILE_STEP_DP * unit * fp,
                radius, radius, radius, 0f))
            val connection = minOf(fp, sp).coerceAtMost(1f)
            if (connection > 0.001f) {
                val bridgeRadius = 12f * unit * connection
                val settingsX = anchorX + sign * PROFILE_STEP_DP * unit * sp
                val settingsY = anchorY + PROFILE_STEP_DP * unit * sp
                val feedbackY = anchorY + PROFILE_STEP_DP * unit * fp
                nodes.add(GooPrimitive((settingsX + anchorX) / 2f, (settingsY + feedbackY) / 2f,
                    bridgeRadius, bridgeRadius, bridgeRadius, 10f * unit * connection))
            }
        }
        GooShape(nodes, 2.6f * unit)
    }

    Box(Modifier.fillMaxSize()) {
        if (visible) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.36f * scrim))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                        role = Role.Button) { onExpandedChange(false) }
                    .semantics { contentDescription = "Close profile menu" },
            )
        }
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 10.dp).size(150.dp)) {
            // One changing contour clips a live, source-backed Haze blur rather
            // than scaling a static logo or drawing a separate shape behind it.
            Box(Modifier.fillMaxSize().clip(shape)
                .then(if (liveBlur) Modifier.hazeBlur(input = pageInput, style = style,
                    performanceMode = HazePerformanceMode.Balanced) else Modifier)
                .background(if (liveBlur) tint else fallback).background(sheen))
            val dx = if (rtl) PROFILE_STEP_DP else -PROFILE_STEP_DP
            ProfileAction("Edit profile", R.drawable.ic_edit_profile, editProgress, dx, 0f, expanded) {
                draftName = profileName
                onExpandedChange(false)
                editing = true
            }
            ProfileAction("Settings", R.drawable.ic_nav_settings, settingsProgress, dx, PROFILE_STEP_DP, expanded) {
                onExpandedChange(false)
                onSettings()
            }
            ProfileAction("Feedback", R.drawable.ic_feedback, feedbackProgress, 0f, PROFILE_STEP_DP,
                expanded) {
                onExpandedChange(false)
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/lxzrvi/Crescendo/issues/new")))
                } catch (_: Exception) {
                    error = "No browser is available. Visit github.com/lxzrvi/Crescendo/issues to share feedback."
                }
            }
            Box(Modifier.align(Alignment.TopEnd).size(68.dp), contentAlignment = Alignment.Center) {
                val bubbleSize = (48f + 4f * avatarProgress.coerceIn(0f, 1f)).dp
                Box(
                    Modifier.size(bubbleSize).clip(CircleShape)
                        .clickable(role = Role.Button) { onExpandedChange(!expanded) }
                        .semantics {
                            contentDescription = "Profile, $profileName"
                            stateDescription = if (expanded) "Menu open" else "Menu closed"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (photo != null) {
                        Image(bitmap = photo!!.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(bubbleSize - 4.dp).clip(CircleShape))
                    } else {
                        Icon(painterResource(R.drawable.ic_profile_filled), contentDescription = null,
                            tint = if (dark) Color.White else Color.Black, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }

    if (editing) AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text("Edit profile") },
        text = {
            Column {
                OutlinedTextField(
                    value = draftName, onValueChange = { draftName = it.take(28) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Display name") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                Spacer(Modifier.height(10.dp))
                Text("Your name and photo stay on this device.",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f), fontSize = 12.sp, lineHeight = 17.sp)
                Row {
                    TextButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(if (photoVersion > 0L) "Change photo" else "Choose photo") }
                    if (photoVersion > 0L) TextButton(onClick = {
                        store.remove()
                        photoVersion = 0L
                        prefs.edit().remove("photo_version").apply()
                    }) { Text("Remove photo") }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = draftName.isNotBlank(), onClick = {
                onNameChange(draftName)
                editing = false
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
    )
    if (error != null) AlertDialog(
        onDismissRequest = { error = null }, title = { Text("Profile") }, text = { Text(error.orEmpty()) },
        confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
    )
}

@Composable
private fun BoxScope.ProfileAction(
    label: String,
    icon: Int,
    progress: Float,
    targetX: Float,
    targetY: Float,
    expanded: Boolean,
    surface: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val reveal = ((progress - 0.16f) / 0.55f).coerceIn(0f, 1f)
    if (reveal <= 0.001f) return
    val density = LocalDensity.current
    val travelX = with(density) { targetX.dp.toPx() }
    val travelY = with(density) { targetY.dp.toPx() }
    val foreground = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.White else Color.Black
    Box(
        modifier = Modifier.align(Alignment.TopEnd).size(68.dp).graphicsLayer {
            translationX = travelX * progress
            translationY = travelY * progress
            val scale = 0.38f + 0.62f * progress.coerceIn(0f, 1.12f)
            scaleX = scale; scaleY = scale
            alpha = reveal
        },
        contentAlignment = Alignment.Center,
    ) {
        // Clip the actual 50dp visible lobe, not the much larger travel box.
        Box(Modifier.size(50.dp).clip(CircleShape).then(surface)
            .clickable(enabled = expanded && progress > 0.70f, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = foreground, modifier = Modifier.size(26.dp))
        }
    }
}
