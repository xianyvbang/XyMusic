package cn.xybbz.api.client.data

import cn.xybbz.api.client.jellyfin.data.LoginRequest
import cn.xybbz.api.client.jellyfin.data.toLogin
import cn.xybbz.api.client.navidrome.data.NavidromeLoginRequest
import cn.xybbz.api.client.navidrome.data.toNavidromeLogin
import cn.xybbz.api.client.plex.data.PlexLoginRequest
import cn.xybbz.api.client.plex.data.toPlexLogin
import cn.xybbz.api.client.subsonic.data.SubsonicDefaultResponse
import cn.xybbz.api.client.subsonic.data.SubsonicError
import cn.xybbz.api.client.subsonic.data.SubsonicResponse
import cn.xybbz.api.client.subsonic.data.throwIfFailed
import cn.xybbz.api.enums.subsonic.Status
import cn.xybbz.api.exception.ServiceException
import cn.xybbz.api.exception.UnauthorizedException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * 数据源登录请求映射与 Subsonic 响应校验测试。
 *
 * 这些转换是各服务端协议适配的第一道关卡，字段映射错误会直接表现为登录失败或错误吞没。
 */
class DtoMappingTest {

    /**
     * 构造统一登录请求，覆盖 username/password 之外的必填上下文字段。
     */
    private fun loginInfo(): ClientLoginInfoReq {
        return ClientLoginInfoReq(
            username = "demo-user",
            password = "demo-pass",
            address = "http://demo.test",
            appName = "XyMusic",
            clientVersion = "1.0.0",
        )
    }

    /**
     * Jellyfin/Emby 登录请求应保持用户名与密码原样映射。
     */
    @Test
    fun jellyfinLoginRequestMapsCredentials() {
        val request: LoginRequest = loginInfo().toLogin()

        assertEquals("demo-user", request.username)
        assertEquals("demo-pass", request.password)
    }

    /**
     * Navidrome 登录请求应保持用户名与密码原样映射。
     */
    @Test
    fun navidromeLoginRequestMapsCredentials() {
        val request: NavidromeLoginRequest = loginInfo().toNavidromeLogin()

        assertEquals("demo-user", request.username)
        assertEquals("demo-pass", request.password)
    }

    /**
     * Plex 使用 login 字段承载用户名，不能误写成 username。
     */
    @Test
    fun plexLoginRequestMapsUsernameToLoginField() {
        val request: PlexLoginRequest = loginInfo().toPlexLogin()

        assertEquals("demo-user", request.login)
        assertEquals("demo-pass", request.password)
    }

    /**
     * 成功响应不应抛出异常。
     */
    @Test
    fun okSubsonicResponseDoesNotThrow() {
        SubsonicResponse(defaultResponse(status = Status.Ok, error = null)).throwIfFailed()
    }

    /**
     * 错误码 40 代表账号或密码错误，应转换为未授权异常并把错误码传给上层。
     */
    @Test
    fun failedSubsonicResponseWithCode40ThrowsUnauthorized() {
        val exception = assertFailsWith<UnauthorizedException> {
            SubsonicResponse(
                defaultResponse(
                    status = Status.Failed,
                    error = SubsonicError(code = 40, message = "Wrong username or password"),
                )
            ).throwIfFailed()
        }

        assertEquals(40, exception.statusCode)
        assertEquals("Wrong username or password", exception.message)
    }

    /**
     * 其余业务错误应转换为服务异常，并保留服务端返回的错误信息。
     */
    @Test
    fun failedSubsonicResponseWithOtherCodesThrowsServiceException() {
        val exception = assertFailsWith<ServiceException> {
            SubsonicResponse(
                defaultResponse(
                    status = Status.Failed,
                    error = SubsonicError(code = 70, message = "Requested data was not found"),
                )
            ).throwIfFailed()
        }

        assertEquals("Requested data was not found", exception.message)
    }

    /**
     * Subsonic 报文解析应正确处理 subsonic-response 根节点、状态枚举和错误对象。
     */
    @Test
    fun subsonicJsonDecodesStatusAndError() {
        val json = Json { ignoreUnknownKeys = true }
        val payload = """
            {
              "subsonic-response": {
                "status": "failed",
                "version": "1.16.1",
                "type": "navidrome",
                "openSubsonic": true,
                "error": {
                  "code": 40,
                  "message": "Wrong username or password"
                }
              }
            }
        """.trimIndent()

        val response = json.decodeFromString<SubsonicResponse<SubsonicDefaultResponse>>(payload)

        assertEquals(Status.Failed, response.subsonicResponse.status)
        assertEquals("navidrome", response.subsonicResponse.type)
        assertEquals("1.16.1", response.subsonicResponse.version)
        assertEquals(40, response.subsonicResponse.error?.code)
        assertEquals("Wrong username or password", response.subsonicResponse.error?.message)
    }

    /**
     * 构造只用于校验状态的 Subsonic 默认响应。
     */
    private fun defaultResponse(status: Status, error: SubsonicError?): SubsonicDefaultResponse {
        return SubsonicDefaultResponse(
            version = "1.16.1",
            status = status,
            error = error,
        )
    }
}
