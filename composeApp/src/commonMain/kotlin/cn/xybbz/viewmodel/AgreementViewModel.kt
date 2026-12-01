package cn.xybbz.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.xybbz.api.client.version.VersionApiClient
import cn.xybbz.common.constants.Constants
import cn.xybbz.common.enums.AgreementType
import cn.xybbz.platform.utils.Log
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

/**
 * 服务协议与隐私政策页面 ViewModel。
 *
 * 负责按文档类型从仓库拉取 Markdown 原文，并维护加载中、失败与内容状态。
 */
@KoinViewModel
class AgreementViewModel(
    private val versionApiClient: VersionApiClient,
) : ViewModel() {

    /** 当前展示的 Markdown 文本内容。 */
    var content by mutableStateOf("")
        private set

    /** 是否正在加载文档内容。 */
    var loading by mutableStateOf(false)
        private set

    /** 加载是否失败，失败时页面展示重试入口。 */
    var failed by mutableStateOf(false)
        private set

    // 最近一次请求的文档类型，用于丢弃切换标签后返回的过期结果。
    private var requestType: AgreementType? = null

    /**
     * 加载指定类型的协议文档。
     *
     * @param type 需要加载的文档类型，对应仓库根目录下的 Markdown 文件。
     */
    fun load(type: AgreementType) {
        // 记录本次请求类型，切换标签后旧请求返回时据此丢弃结果。
        requestType = type
        // 每次加载先重置状态，避免切换标签时短暂展示上一份文档或旧错误。
        loading = true
        failed = false
        content = ""
        viewModelScope.launch {
            try {
                val text = versionApiClient.downloadApi().getRepositoryRawText(type.fileName)
                if (requestType == type) {
                    content = text
                }
            } catch (e: Exception) {
                if (requestType == type) {
                    failed = true
                    Log.e(Constants.LOG_ERROR_PREFIX, "加载协议文档失败: ${type.fileName}", e)
                }
            } finally {
                if (requestType == type) {
                    loading = false
                }
            }
        }
    }
}
