package cn.xybbz.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.api.client.provideClient
import cn.xybbz.api.okhttp.proxy.getProxyConfig
import cn.xybbz.common.utils.MessageUtils
import cn.xybbz.config.proxy.ProxyConfigServer
import cn.xybbz.localdata.config.LocalDatabaseClient
import cn.xybbz.localdata.data.proxy.XyProxyConfig
import cn.xybbz.platform.utils.Log
import io.ktor.client.request.prepareGet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.KoinViewModel
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.proxy_address_cannot_be_empty
import xymusic.composeapp.generated.resources.proxy_test_connection_no_server
import xymusic.composeapp.generated.resources.proxy_test_connection_proxy_unavailable
import xymusic.composeapp.generated.resources.proxy_test_connection_server_unreachable
import xymusic.composeapp.generated.resources.save_failed
import xymusic.composeapp.generated.resources.save_success
import xymusic.composeapp.generated.resources.test_connection_success

/**
 * 代理连通性测试结果。
 *
 * 区分代理端口不可达与服务端不可达，便于用户判断问题出在代理配置还是服务端或代理规则。
 */
enum class ProxyTestState {
    /** 通过代理收到了服务端响应，代理链路可用。 */
    Success,

    /** 当前没有数据源地址，缺少可以验证的服务端目标。 */
    NoServerAddress,

    /** 代理地址无效或代理端口不可达。 */
    ProxyUnavailable,

    /** 代理可达，但通过代理访问服务端失败。 */
    ServerUnreachable
}

@KoinViewModel
class ProxyConfigViewModel(
    val db: LocalDatabaseClient,
    val poxyConfigServer: ProxyConfigServer,
    private val dataSourceManager: DataSourceManager
) : ViewModel() {

    var proxyConfig by mutableStateOf<XyProxyConfig?>(null)

    /**
     * 是否开启代理
     */
    var enabled by mutableStateOf(false)
        private set

    var addressValue by mutableStateOf(TextFieldValue(text = "", selection = TextRange(0)))
        private set

    init {
        getProxyConfig()
    }

    fun getProxyConfig() {
        viewModelScope.launch {
            proxyConfig = db.proxyConfigDao.getConfig()
            enabled = proxyConfig?.enabled ?: false
            val addressTmp = proxyConfig?.address ?: ""
            addressValue =
                TextFieldValue(text = addressTmp, selection = TextRange(addressTmp.length))
        }
    }

    fun updateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            this@ProxyConfigViewModel.enabled = enabled
        }
    }

    /**
     * 更新代理地址输入状态，保留光标、选区和输入法组合状态。
     */
    fun updateAddress(value: TextFieldValue) {
        addressValue = value
    }

    fun saveConfig() {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    poxyConfigServer.updateAddressAndEnabled(addressValue.text, enabled)
                }
                MessageUtils.sendPopTipSuccess(Res.string.save_success)
            } catch (e: Exception) {
                Log.e("ProxyConfig", "保存代理配置失败", e)
                MessageUtils.sendPopTipError(Res.string.save_failed)
            }
        }
    }

    fun testProxyConfig() {
        viewModelScope.launch {
            val proxyAddress = addressValue.text.trim()
            if (proxyAddress.isBlank()) {
                MessageUtils.sendPopTipError(Res.string.proxy_address_cannot_be_empty)
                return@launch
            }

            when (testUrlProxy(proxyAddress)) {
                ProxyTestState.Success ->
                    MessageUtils.sendPopTipSuccess(Res.string.test_connection_success)

                ProxyTestState.NoServerAddress ->
                    MessageUtils.sendPopTipError(Res.string.proxy_test_connection_no_server)

                ProxyTestState.ProxyUnavailable ->
                    MessageUtils.sendPopTipError(Res.string.proxy_test_connection_proxy_unavailable)

                ProxyTestState.ServerUnreachable ->
                    MessageUtils.sendPopTipError(Res.string.proxy_test_connection_server_unreachable)
            }
        }
    }


    /**
     * 通过指定代理访问当前数据源地址，验证“代理 -> 服务端”整条链路。
     *
     * 拿到响应即视为成功：401/404/405/302 等状态码同样说明请求已经穿过代理到达服务端，
     * 真正失败的是连接异常，再按异常区分是代理不可达还是服务端不可达。
     */
    suspend fun testUrlProxy(proxyAddress: String = addressValue.text.trim()): ProxyTestState {
        return withContext(Dispatchers.IO) {
            val connectionAddress = dataSourceManager.getConnectionAddress()
                .takeIf { it.isNotBlank() }
                ?: return@withContext ProxyTestState.NoServerAddress

            val proxyConfig = try {
                getProxyConfig(proxyAddress)
            } catch (e: Exception) {
                Log.w("ProxyConfig", "解析代理配置失败", e)
                null
            } ?: return@withContext ProxyTestState.ProxyUnavailable

            val baseClient = try {
                provideClient(proxyConfig)
            } catch (e: Exception) {
                Log.w("ProxyConfig", "创建代理 HttpClient 失败", e)
                return@withContext ProxyTestState.ProxyUnavailable
            }

            val httpClient = baseClient.config {
                expectSuccess = false
                followRedirects = true
            }

            try {
                // 使用 GET 是因为部分服务端不支持 HEAD；execute 结束时会自动释放响应体，不读取业务数据。
                httpClient.prepareGet(connectionAddress).execute { response ->
                    Log.i("ProxyConfig", "代理测试收到服务端响应: ${response.status.value}")
                    ProxyTestState.Success
                }
            } catch (e: Exception) {
                Log.w("ProxyConfig", "代理连通性测试失败", e)
                if (isProxyConnectFailure(e, proxyAddress)) {
                    ProxyTestState.ProxyUnavailable
                } else {
                    ProxyTestState.ServerUnreachable
                }
            } finally {
                httpClient.close()
                // provideClient 返回的客户端持有独立 engine 与连接池，不关闭会随每次测试累积。
                baseClient.close()
            }
        }
    }

    /**
     * 判断异常是否由“连不上代理端口”引起。
     *
     * 连接代理失败时异常消息里带有代理地址，配合连接异常类型，把“代理没启动/地址写错”
     * 和“代理正常但服务端不可达”区分成不同提示。
     */
    private fun isProxyConnectFailure(e: Exception, proxyAddress: String): Boolean {
        val endpoint = proxyAddress.substringAfter("://", proxyAddress).substringBefore('/')
        if (endpoint.isBlank()) return false
        var cause: Throwable? = e
        while (cause != null) {
            val message = cause.message.orEmpty()
            val causeName = cause::class.simpleName
            if (
                message.contains(endpoint, ignoreCase = true) ||
                causeName == "ConnectException" ||
                causeName == "ConnectTimeoutException"
            ) {
                return true
            }
            cause = cause.cause
        }
        return false
    }


    /**
     * 获取连接地址
     */
    fun getConnectionAddress(): String{
        return dataSourceManager.getConnectionAddress()
    }

}
