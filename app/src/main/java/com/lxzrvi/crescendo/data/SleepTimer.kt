package com.lxzrvi.crescendo.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Pauses playback later, or when the current song ends. */
object SleepTimer {
    private val scope = MainScope()
    private var job: Job? = null

    /** What the menu shows next to "Sleep timer"; null when off. */
    var label by mutableStateOf<String?>(null)
        private set

    fun after(minutes: Int) {
        off()
        label = "$minutes min"
        job = scope.launch {
            var left = minutes
            while (left > 0) {
                label = "$left min"
                delay(60_000)
                left--
            }
            CRIPlayerManager.pause()
            label = null
        }
    }

    fun afterSong() {
        off()
        label = "After this song"
        val playing = CRIPlayerManager.state.value
        job = scope.launch {
            /* either the next song starts, or this one runs out */
            CRIPlayerManager.state.first {
                it.track?.id != playing.track?.id || (it.durationMs > 0 && it.positionMs >= it.durationMs - 900)
            }
            CRIPlayerManager.pause()
            label = null
        }
    }

    fun off() {
        job?.cancel()
        job = null
        label = null
    }
}
