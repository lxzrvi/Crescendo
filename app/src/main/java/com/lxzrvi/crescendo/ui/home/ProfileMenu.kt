package com.lxzrvi.crescendo.ui.home

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import com.styropyr0.prismal.PrismalBackdrop
import dev.chrisbanes.haze.HazeInput
import kotlinx.coroutines.launch

/** A compact, text-labelled profile options card anchored below the avatar. */
@Composable
internal fun ProfileMenu(
    profileName: String,
    onNameChange: (String) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSettings: () -> Unit,
    onPhotoVersionChange: (Long) -> Unit,
    pageBackdrop: PrismalBackdrop,
    pageInput: HazeInput.Sources,
    liveBlur: Boolean,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences("profile", android.content.Context.MODE_PRIVATE) }
    val store = remember(context) { BackgroundPhotoStore(context, "crescendo_profile_photo") }
    var photoVersion by remember(prefs) { mutableLongStateOf(prefs.getLong("photo_version", 0L)) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var draftName by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (store.importPhoto(uri)) {
                photoVersion = System.currentTimeMillis().coerceAtLeast(1L)
                prefs.edit().putLong("photo_version", photoVersion).apply()
                onPhotoVersionChange(photoVersion)
            } else error = "Couldn't use that photo. Please choose another image."
        }
    }
    BackHandler(enabled = expanded) { onExpandedChange(false) }

    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val foreground = colors.onSurface
    val surface = if (dark) Color(0xFF202126).copy(alpha = if (liveBlur) 0.76f else 0.97f)
        else Color(0xFFFAFAFC).copy(alpha = if (liveBlur) 0.82f else 0.98f)
    val shape = RoundedCornerShape(18.dp)

    Box(Modifier.fillMaxSize()) {
        if (expanded) {
            Box(
                Modifier.fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = { onExpandedChange(false) },
                    )
                    .semantics { contentDescription = "Close profile menu" },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = statusInset + 58.dp, end = 12.dp),
            enter = fadeIn(tween(150)) + scaleIn(
                initialScale = 0.96f,
                transformOrigin = TransformOrigin(1f, 0f),
                animationSpec = tween(170),
            ),
            exit = fadeOut(tween(120)) + scaleOut(
                targetScale = 0.96f,
                transformOrigin = TransformOrigin(1f, 0f),
                animationSpec = tween(120),
            ),
        ) {
            Column(
                Modifier.width(224.dp)
                    .shadow(14.dp, shape)
                    .prismalLiveSurface(
                        backdrop = pageBackdrop, fallbackInput = pageInput, liveBlur = liveBlur,
                        tint = surface, cornerRadius = 18.dp, blurRadius = 16.dp,
                        refractionHeight = 14.dp, refractionAmount = 22.dp,
                    )
                    .padding(vertical = 7.dp),
            ) {
                ProfileMenuItem("Edit profile", R.drawable.ic_edit_profile, foreground) {
                    draftName = profileName
                    onExpandedChange(false)
                    editing = true
                }
                ProfileMenuItem("Settings", R.drawable.ic_nav_settings, foreground) {
                    onExpandedChange(false)
                    onSettings()
                }
                ProfileMenuItem("Feedback", R.drawable.ic_feedback, foreground) {
                    onExpandedChange(false)
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/lxzrvi/Crescendo/issues/new")))
                    } catch (_: Exception) {
                        error = "No browser is available. Visit github.com/lxzrvi/Crescendo/issues to share feedback."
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
                    value = draftName,
                    onValueChange = { draftName = it.take(28) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Display name") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Your name and photo stay on this device.",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Row {
                    TextButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(if (photoVersion > 0L) "Change photo" else "Choose photo") }
                    if (photoVersion > 0L) TextButton(onClick = {
                        store.remove()
                        photoVersion = 0L
                        prefs.edit().remove("photo_version").apply()
                        onPhotoVersionChange(photoVersion)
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
        onDismissRequest = { error = null },
        title = { Text("Profile") },
        text = { Text(error.orEmpty()) },
        confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
    )
}

@Composable
private fun ProfileMenuItem(label: String, icon: Int, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}
