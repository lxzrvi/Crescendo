package com.lxzrvi.crescendo.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether the phone can reach the internet right now; the pages redraw when it changes. */
object Online {
    private var connected by mutableStateOf(true)

    /** False without internet, and also when offline mode was chosen in Settings. */
    val online: Boolean get() = connected && !Options.flag("offlineMode")
    private var watching = false

    fun init(context: Context) {
        if (watching) return
        val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return
        watching = true
        val main = Handler(Looper.getMainLooper())
        fun usable(caps: NetworkCapabilities?) = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        connected = usable(manager.getNetworkCapabilities(manager.activeNetwork))
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                main.post { connected = usable(caps) }
            }

            override fun onLost(network: Network) {
                main.post { connected = false }
            }
        })
    }
}

/** What a person can do something about, instead of the network library's own words. */
fun plain(error: Throwable, fallback: String): String =
    if (error is java.io.IOException || error.message.orEmpty().contains("resolve", true)) "No internet connection"
    else fallback
