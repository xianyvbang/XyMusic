package cn.xybbz.config.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities

class AndroidNetWorkMonitor(
    context: Context
) : NetWorkMonitor() {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val callback = object : ConnectivityManager.NetworkCallback() {

        override fun onAvailable(network: Network) {
            publishCurrentState()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            publishState(networkCapabilities)
        }

        override fun onLost(network: Network) {
            publishCurrentState()
        }

        override fun onUnavailable() {
            publishState(null)
        }
    }

    override fun onStart() {
        publishCurrentState(force = true)
        connectivityManager.registerDefaultNetworkCallback(callback)
    }

    override fun onStop() {
        try {
            connectivityManager.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }

    private fun publishCurrentState(force: Boolean = false) {
        publishState(
            capabilities = connectivityManager.getNetworkCapabilities(
                connectivityManager.activeNetwork
            ),
            force = force
        )
    }

    /**
     * 根据当前网络能力同时发布在线状态和非计费 Wi-Fi 状态。
     * @param [capabilities] 当前网络能力，为空表示无网络
     * @param [force] 是否强制通知监听者
     */
    private fun publishState(capabilities: NetworkCapabilities?, force: Boolean = false) {
        val hasInternet = capabilities != null &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val isUnmeteredWifi = capabilities != null &&
            hasInternet &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

        publishNetworkState(
            isOnline = hasInternet,
            isUnmeteredWifi = isUnmeteredWifi,
            force = force
        )
    }
}
