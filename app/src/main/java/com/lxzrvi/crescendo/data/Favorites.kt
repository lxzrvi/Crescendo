package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Favourite songs for the Now Playing star. Local and persisted; the YouTube "liked songs" list (when the
 * account is connected) is merged in as a seed, and songs the user un-stars here are remembered so a later
 * library refresh does not bring them back.
 */
object Favorites {
    private var prefs: SharedPreferences? = null
    var ids by mutableStateOf<Set<String>>(emptySet())
        private set
    private var hidden: Set<String> = emptySet()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("favorites", Context.MODE_PRIVATE).also {
            ids = it.getStringSet("ids", emptySet())?.toSet() ?: emptySet()
            hidden = it.getStringSet("hidden", emptySet())?.toSet() ?: emptySet()
        }
    }

    fun has(id: String): Boolean = id in ids

    /** Flip the star; returns the new state. */
    fun toggle(track: Track): Boolean {
        val on = !has(track.id)
        ids = if (on) ids + track.id else ids - track.id
        hidden = if (on) hidden - track.id else hidden + track.id
        LocalStore.setLiked(track, on)
        prefs?.edit()?.putStringSet("ids", ids)?.putStringSet("hidden", hidden)?.apply()
        return on
    }

    /** Merge the account's liked songs (never re-adds something the user un-starred locally). */
    fun syncRemote(liked: List<Track>) {
        if (liked.isEmpty()) return
        val add = liked.map { it.id }.filter { it !in hidden && it !in ids }
        if (add.isEmpty()) return
        ids = ids + add
        prefs?.edit()?.putStringSet("ids", ids)?.apply()
    }
}
