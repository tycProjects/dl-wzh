package com.mayaai.assistant.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Point-in-time connectivity check used before network calls so offline failures are reported cleanly. */
class NetworkMonitor(context: Context) {
    private val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun isOnline(): Boolean {
        return try {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: SecurityException) {
            true // cannot tell; let the real request decide
        }
    }
}
