package com.lxzrvi.crescendo.data

import android.content.Context
import android.media.MediaScannerConnection
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val audioExtensions = setOf(
    "mp3", "m4a", "m4b", "aac", "flac", "ogg", "opus", "wav", "wma", "aif", "aiff", "ape", "alac", "amr", "mka",
)
private const val MAX_NEW_SCAN_FILES = 256
private const val MAX_WALK_ENTRIES = 30_000
private const val INDEX_QUERY_BATCH_SIZE = 128
private const val DISCOVERY_BUDGET_MS = 3_000L

internal fun isPotentialAudioFile(name: String): Boolean =
    !name.startsWith('.') && name.substringAfterLast('.', "").lowercase(Locale.ROOT) in audioExtensions

/**
 * Ask Android to index discoverable, not-yet-indexed audio in common public
 * folders, then let the caller re-query MediaStore. No all-files permission is
 * requested; scoped storage, .nomedia, provider limits and the bounded walk can
 * prevent discovery, so this is deliberately best effort.
 */
internal suspend fun rescanDiscoverableAudio(context: Context) {
    val paths = try {
        withContext(Dispatchers.IO) { discoverUnindexedAudio(context) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        return // The indexed library query can still succeed.
    }
    if (paths.isEmpty()) return
    withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine<Unit> { continuation ->
            val remaining = AtomicInteger(paths.size)
            val completed = AtomicBoolean(false)
            fun finish() {
                if (completed.compareAndSet(false, true)) continuation.resume(Unit)
            }
            try {
                MediaScannerConnection.scanFile(context, paths.toTypedArray(), null) { _, _ ->
                    if (remaining.decrementAndGet() == 0) finish()
                }
            } catch (_: RuntimeException) {
                finish()
            }
        }
    }
}

@Suppress("DEPRECATION") // DATA is used only to avoid re-scanning already indexed files.
private suspend fun discoverUnindexedAudio(context: Context): List<String> {
    val deadline = SystemClock.elapsedRealtime() + DISCOVERY_BUDGET_MS
    val job = currentCoroutineContext()
    val mainHandler = Handler(Looper.getMainLooper())
    val found = ArrayList<String>()
    val candidates = ArrayList<String>(INDEX_QUERY_BATCH_SIZE)

    // Query only the current batch, rather than reading every indexed file on a
    // device. A cancellation signal bounds a cooperative provider query as well.
    // If a provider cannot answer, don't misclassify already indexed files.
    fun checkCandidates(): Boolean {
        if (candidates.isEmpty()) return true
        job.ensureActive()
        val remainingMs = deadline - SystemClock.elapsedRealtime()
        if (remainingMs <= 0L) return false
        val signal = CancellationSignal()
        val cancelQuery = Runnable { signal.cancel() }
        mainHandler.postDelayed(cancelQuery, remainingMs)
        val indexed = try {
            val placeholders = List(candidates.size) { "?" }.joinToString(",")
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns.DATA),
                "${MediaStore.MediaColumns.DATA} IN ($placeholders)",
                candidates.toTypedArray(), null, signal,
            )?.use { rows ->
                val column = rows.getColumnIndex(MediaStore.MediaColumns.DATA)
                if (column < 0) return@use null
                buildSet<String> {
                    while (rows.moveToNext()) {
                        val path = rows.getString(column)
                        if (path != null) add(path)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } finally {
            mainHandler.removeCallbacks(cancelQuery)
        }
        job.ensureActive()
        if (indexed == null) return false
        for (path in candidates) {
            if (path !in indexed && found.size < MAX_NEW_SCAN_FILES) found += path
        }
        candidates.clear()
        return found.size < MAX_NEW_SCAN_FILES && SystemClock.elapsedRealtime() < deadline
    }

    // getExternalFilesDirs identifies mounted volumes without asking for the
    // broad MANAGE_EXTERNAL_STORAGE permission. Never walk Android/data itself.
    val roots = ContextCompat.getExternalFilesDirs(context, null).mapNotNull { appDir ->
        val path = appDir?.absolutePath ?: return@mapNotNull null
        val marker = path.indexOf("/Android/data/")
        if (marker > 0) File(path.substring(0, marker)) else null
    }.distinctBy { it.absolutePath }.filterNot { File(it, ".nomedia").exists() }
    val folders = roots.flatMap { root -> listOf("Music", "Download", "Podcasts", "Audiobooks").map { File(root, it) } }
    var examined = 0
    var continueDiscovery = true
    for (folder in folders) {
        job.ensureActive()
        if (!continueDiscovery || SystemClock.elapsedRealtime() >= deadline || examined >= MAX_WALK_ENTRIES) break
        try {
            val walker = folder.walkTopDown().maxDepth(16).onEnter { directory ->
                !directory.name.startsWith('.') && !Files.isSymbolicLink(directory.toPath()) &&
                    !File(directory, ".nomedia").exists() && SystemClock.elapsedRealtime() < deadline
            }
            for (file in walker) {
                if (++examined % 128 == 0) job.ensureActive()
                if (examined > MAX_WALK_ENTRIES || SystemClock.elapsedRealtime() >= deadline) break
                if (file.isFile && !Files.isSymbolicLink(file.toPath()) && file.canRead() &&
                    isPotentialAudioFile(file.name)) {
                    candidates += file.absolutePath
                    if (candidates.size >= INDEX_QUERY_BATCH_SIZE && !checkCandidates()) {
                        continueDiscovery = false
                        break
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { /* Another volume or the indexed query may still work. */ }
    }
    if (continueDiscovery) checkCandidates()
    return found.distinct()
}
