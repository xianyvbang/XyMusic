package cn.xybbz.api.client.subsonic.service

import cn.xybbz.api.base.BaseApi
import cn.xybbz.api.client.subsonic.data.ScrobbleRequest
import cn.xybbz.api.client.subsonic.data.SubsonicDefaultResponse
import cn.xybbz.api.client.subsonic.data.SubsonicResponse
import cn.xybbz.api.client.subsonic.data.SubsonicUserResponse
import cn.xybbz.api.utils.toListMap
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.retry
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.http.parameters
import io.ktor.util.appendAll

/**
 * 用户相关请求实体类
 */
class SubsonicUserApi(private val httpClient: HttpClient) : BaseApi {

    /**
     * 某些服务端会对 POST /rest/ping 返回 301，不会被所有引擎自动跟随。
     * 这里改用 GET，兼容 Subsonic/OpenSubsonic 的常见部署。
     */
    suspend fun postPingSystem(): SubsonicResponse<SubsonicDefaultResponse> {
        return httpClient.get("/rest/ping") {
            // 登录链路中的连通性校验，允许一次异常重试
            retry { maxRetries = 1 }
        }.body()
    }

    /**
     * 获取用户信息
     */
    suspend fun getUser(username: String): SubsonicResponse<SubsonicUserResponse> {
        return httpClient.get("/rest/getUser") {
            // 登录链路中的用户信息请求，允许一次异常重试
            retry { maxRetries = 1 }
            parametersXy {
                append("username", username)
            }
        }.body()
    }

    /**
     * 上报播放记录
     */
    suspend fun scrobble(scrobbleRequest: ScrobbleRequest): SubsonicResponse<SubsonicDefaultResponse> {
        return httpClient.get("/rest/scrobble") {
            parametersXy {
                appendAll(*scrobbleRequest.toListMap())
            }
        }.body()
    }

}
