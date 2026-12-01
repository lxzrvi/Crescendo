package com.lxzrvi.crescendo.ui.home

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.lxzrvi.crescendo.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class SongActionsController {
    var deleteCandidate by mutableStateOf<Song?>(null)
    var detailsSong by mutableStateOf<Song?>(null)
    var shareCandidate by mutableStateOf<Song?>(null)
    var error by mutableStateOf<String?>(null)
}

/** Shares the local content URI, not an inaccessible filesystem path. */
internal fun shareLocalSong(context: Context, song: Song, onError: (String) -> Unit) {
    try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = context.contentResolver.getType(song.uri)?.takeIf { it.startsWith("audio/") } ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, song.uri)
            putExtra(Intent.EXTRA_TITLE, "${song.title} · ${song.artist}")
            putExtra(Intent.EXTRA_SUBJECT, song.title)
            putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artist}\nShared from Crescendo")
            clipData = ClipData.newUri(context.contentResolver, song.title, song.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share ${song.title}")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (_: Exception) {
        onError("Couldn't share this song. Check that the file is still available.")
    }
}

private sealed interface DeleteAttempt {
    data object Deleted : DeleteAttempt
    data class Consent(val intentSender: IntentSender) : DeleteAttempt
    data class Failed(val message: String) : DeleteAttempt
}

private suspend fun deleteDirect(context: Context, song: Song): DeleteAttempt = withContext(Dispatchers.IO) {
    try {
        if (context.contentResolver.delete(song.uri, null, null) > 0) DeleteAttempt.Deleted
        else DeleteAttempt.Failed("The song could not be deleted. It may already have been removed.")
    } catch (error: SecurityException) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && error is RecoverableSecurityException) {
            DeleteAttempt.Consent(error.userAction.actionIntent.intentSender)
        } else DeleteAttempt.Failed("Android didn't allow Crescendo to delete this file.")
    } catch (_: Exception) {
        DeleteAttempt.Failed("The song could not be deleted. Check that the file is still available.")
    }
}

/** Explicit app confirmation plus Android's MediaStore consent wherever the OS requires it. */
@Composable
internal fun SongActionDialogs(controller: SongActionsController, onDeleted: (Song) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestDeleted by rememberUpdatedState(onDeleted)
    var pendingConsent by remember { mutableStateOf<Song?>(null) }
    var retryAfterConsent by remember { mutableStateOf(false) }
    var pendingPermission by remember { mutableStateOf<Song?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun finish(song: Song) {
        busy = false
        latestDeleted(song)
        Toast.makeText(context, "Deleted ${song.title}", Toast.LENGTH_SHORT).show()
    }

    val systemConfirmation = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val song = pendingConsent
        val retry = retryAfterConsent
        pendingConsent = null
        retryAfterConsent = false
        if (song == null) {
            busy = false
        } else if (result.resultCode != Activity.RESULT_OK) {
            busy = false
            Toast.makeText(context, "Song was not deleted", Toast.LENGTH_SHORT).show()
        } else if (!retry) {
            // Android 11+ performs the deletion as part of the approved request.
            finish(song)
        } else {
            // Android 10 grants access; the app must repeat the delete itself.
            scope.launch {
                when (val attempt = deleteDirect(context, song)) {
                    DeleteAttempt.Deleted -> finish(song)
                    is DeleteAttempt.Consent -> { busy = false; controller.error = "Android didn't grant access to delete this song." }
                    is DeleteAttempt.Failed -> { busy = false; controller.error = attempt.message }
                }
            }
        }
    }

    fun deleteOnOlderAndroid(song: Song) {
        busy = true
        scope.launch {
            when (val attempt = deleteDirect(context, song)) {
                DeleteAttempt.Deleted -> finish(song)
                is DeleteAttempt.Failed -> { busy = false; controller.error = attempt.message }
                is DeleteAttempt.Consent -> {
                    pendingConsent = song
                    retryAfterConsent = true
                    try { systemConfirmation.launch(IntentSenderRequest.Builder(attempt.intentSender).build()) }
                    catch (_: Exception) {
                        pendingConsent = null; busy = false
                        controller.error = "Couldn't open Android's deletion confirmation."
                    }
                }
            }
        }
    }

    val writePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val song = pendingPermission
        pendingPermission = null
        if (granted && song != null) deleteOnOlderAndroid(song)
        else { busy = false; controller.error = "Storage permission is needed to delete a song on this Android version." }
    }

    fun beginDeletion(song: Song) {
        if (busy) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            busy = true
            scope.launch {
                try {
                    val sender = withContext(Dispatchers.IO) {
                        // Repeat the API guard inside the coroutine for lint and older devices.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                            MediaStore.createDeleteRequest(context.contentResolver, listOf(song.uri)).intentSender
                        else error("MediaStore deletion requests require Android 11")
                    }
                    pendingConsent = song
                    retryAfterConsent = false
                    systemConfirmation.launch(IntentSenderRequest.Builder(sender).build())
                } catch (_: Exception) {
                    pendingConsent = null; busy = false
                    controller.error = "Couldn't request Android's permission to delete this song."
                }
            }
        } else if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingPermission = song
            busy = true
            writePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else deleteOnOlderAndroid(song)
    }

    controller.deleteCandidate?.let { song ->
        AlertDialog(
            onDismissRequest = { controller.deleteCandidate = null },
            title = { Text("Delete from device?") },
            text = { Text("${song.title} will be permanently deleted from this device. This can't be undone. Android may ask you to confirm as well.") },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                controller.deleteCandidate = null
                beginDeletion(song)
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { controller.deleteCandidate = null }) { Text("Cancel") } },
        )
    }
    controller.detailsSong?.let { song ->
        AlertDialog(
            onDismissRequest = { controller.detailsSong = null },
            title = { Text("Song details") },
            text = { Text("${song.title}\n${song.artist}\n${song.album}\n${formatSongDuration(song.durationMs) ?: "Duration unavailable"}") },
            confirmButton = { TextButton(onClick = { controller.detailsSong = null }) { Text("Done") } },
        )
    }
    controller.error?.let { message ->
        AlertDialog(onDismissRequest = { controller.error = null }, title = { Text("Song") },
            text = { Text(message) }, confirmButton = { TextButton(onClick = { controller.error = null }) { Text("OK") } })
    }
}
