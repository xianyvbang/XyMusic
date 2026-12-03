package cn.xybbz.config.network

import java.net.NetworkInterface
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

class JvmNetWorkMonitor : NetWorkMonitor() {

    private var executor: ScheduledExecutorService? = null

    override fun onStart() {
        publishDetectedState(force = true)
        executor = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "xy-network-monitor").apply {
                isDaemon = true
            }
        }.also { scheduler ->
            scheduler.scheduleWithFixedDelay(
                {
                    runCatching {
                        publishDetectedState()
                    }
                },
                POLL_INTERVAL_SECONDS,
                POLL_INTERVAL_SECONDS,
                TimeUnit.SECONDS
            )
        }
    }

    override fun onStop() {
        executor?.shutdownNow()
        executor = null
    }

    /**
     * 同时发布在线状态与非计费 Wi-Fi 状态。
     * @param [force] 是否强制通知监听者
     */
    private fun publishDetectedState(force: Boolean = false) {
        publishNetworkState(
            isOnline = detectIsOnline(),
            isUnmeteredWifi = detectIsUnmeteredWifi(),
            force = force
        )
    }

    /**
     * 只要存在可用网络接口就算在线（包含移动数据）。
     */
    private fun detectIsOnline(): Boolean {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return false
        return Collections.list(interfaces).any { networkInterface ->
            isUsableInterface(networkInterface)
        }
    }

    /**
     * 仅非计费的 Wi-Fi/有线接口才算可用 Wi-Fi。
     */
    private fun detectIsUnmeteredWifi(): Boolean {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return false
        return Collections.list(interfaces).any { networkInterface ->
            isUsableUnmeteredInterface(networkInterface)
        }
    }

    /** 判断接口是否是非计费的可用网络。 */
    private fun isUsableUnmeteredInterface(networkInterface: NetworkInterface): Boolean {
        return runCatching {
            isUsableInterface(networkInterface) && !isExpensiveInterface(networkInterface)
        }.getOrDefault(false)
    }

    /** 判断接口是否属于移动数据等计费网络。 */
    private fun isExpensiveInterface(networkInterface: NetworkInterface): Boolean {
        val names = interfaceNames(networkInterface)
        return EXPENSIVE_INTERFACE_MARKERS.any(names::contains)
    }

    /** 拼接接口名用于关键字匹配。 */
    private fun interfaceNames(networkInterface: NetworkInterface): String {
        return listOfNotNull(networkInterface.name, networkInterface.displayName)
            .joinToString(" ")
            .lowercase()
    }

    /** 判断接口是否可用于网络访问（不区分是否计费）。 */
    private fun isUsableInterface(networkInterface: NetworkInterface): Boolean {
        return runCatching {
            val names = interfaceNames(networkInterface)

            if (!networkInterface.isUp || networkInterface.isLoopback || networkInterface.isVirtual) {
                false
            } else if (VIRTUAL_INTERFACE_MARKERS.any(names::contains)) {
                false
            } else {
                val hasUsableAddress =
                    Collections.list(networkInterface.inetAddresses).any { address ->
                        !address.isLoopbackAddress &&
                            !address.isLinkLocalAddress &&
                            address.hostAddress?.isNotBlank() == true
                    }
                hasUsableAddress
            }
        }.getOrDefault(false)
    }

    private companion object {
        private const val POLL_INTERVAL_SECONDS = 3L

        private val VIRTUAL_INTERFACE_MARKERS = listOf(
            "virtual",
            "vmware",
            "vbox",
            "hyper-v",
            "docker",
            "bridge",
            "loopback",
            "awdl",
            "tap",
            "tun"
        )

        private val EXPENSIVE_INTERFACE_MARKERS = listOf(
            "cell",
            "mobile",
            "wwan"
        )
    }
}
