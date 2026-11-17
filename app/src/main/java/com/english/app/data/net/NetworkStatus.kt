package com.english.app.data.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** 当前默认网络是否具备 Internet 能力。 */
class NetworkStatus(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(ConnectivityManager::class.java)

    fun isOnline(): Boolean {
        val manager = connectivityManager ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
