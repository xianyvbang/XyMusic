package cn.xybbz.api.client.jellyfin.service

import cn.xybbz.api.base.BaseApi
import cn.xybbz.api.client.jellyfin.data.AuthenticateResponse
import cn.xybbz.api.client.jellyfin.data.LoginRequest
import cn.xybbz.api.client.jellyfin.data.PlaybackStartInfo
import cn.xybbz.api.client.jellyfin.data.SystemInfoResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.retry
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody

/**
 * 用户相关请求实体类
 */
class UserApi(private val httpClient: HttpClient) : BaseApi {

    /**
     * 按用户名和密码进行身份验证
     * @param [loginRequest] 登录请求
     * @return [AuthenticateResponse]
     */
    suspend fun authenticateByName(loginRequest: LoginRequest): AuthenticateResponse {
        return httpClient.post("/Users/AuthenticateByName") {
            // 登录请求单独开启一次重试，抵御息屏恢复后首次握手被重置
            retry { maxRetries = 1 }
            postBlock { setBody(loginRequest) }
        }.body()
    }

    /**
     * POST PING系统
     * @return [String]
     */
    suspend fun postPingSystem(): String {
        return httpClient.post("/System/Ping") {
            // 登录链路中的连通性校验，允许一次异常重试
            retry { maxRetries = 1 }
        }.body()
    }

    /**
     * 获得服务端信息
     */
    suspend fun getSystemInfo(): SystemInfoResponse {
        return httpClient.get("/System/Info") {
            // 登录链路中的服务端信息请求，允许一次异常重试
            retry { maxRetries = 1 }
        }.body()
    }

    /**
     * 上报正在播放音乐
     */
    suspend fun playing(data: PlaybackStartInfo) {
        httpClient.post("/Sessions/Playing") {
            postBlock { setBody(data) }
        }
    }

    /**
     * 上报播放进度
     */
    suspend fun progress(data: PlaybackStartInfo) {
        httpClient.post("/Sessions/Playing/Progress") {
            postBlock { setBody(data) }
        }
    }

    /**
     * 上报停止播放
     */
    suspend fun stopped(data: PlaybackStartInfo) {
        httpClient.post("/Sessions/Playing/Stopped") {
            postBlock { setBody(data) }
        }
    }

}