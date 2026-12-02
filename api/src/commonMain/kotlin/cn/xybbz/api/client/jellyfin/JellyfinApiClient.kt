/*
 *   XyMusic
 *   Copyright (C) 2023 xianyvbang
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 */

package cn.xybbz.api.client.jellyfin

import cn.xybbz.api.client.DefaultParentApiClient
import cn.xybbz.api.client.data.ClientLoginInfoReq
import cn.xybbz.api.client.data.LoginSuccessData
import cn.xybbz.api.client.emby.EmbyApiClient
import cn.xybbz.api.client.jellyfin.data.toLogin
import cn.xybbz.api.client.jellyfin.service.ArtistsApi
import cn.xybbz.api.client.jellyfin.service.GenreApi
import cn.xybbz.api.client.jellyfin.service.ItemApi
import cn.xybbz.api.client.jellyfin.service.LibraryApi
import cn.xybbz.api.client.jellyfin.service.LyricsApi
import cn.xybbz.api.client.jellyfin.service.PlaylistsApi
import cn.xybbz.api.client.jellyfin.service.UserApi
import cn.xybbz.api.client.jellyfin.service.UserLibraryApi
import cn.xybbz.api.client.jellyfin.service.UserViewsApi
import cn.xybbz.api.constants.ApiConstants
import cn.xybbz.api.enums.AudioCodecEnum
import cn.xybbz.api.enums.jellyfin.ImageType
import cn.xybbz.api.exception.ConnectionException
import cn.xybbz.api.exception.UnauthorizedException
import cn.xybbz.api.utils.ParameterUtils.buildParameter
import cn.xybbz.platform.utils.Log
import kotlinx.coroutines.CancellationException


/**
 * JELLYFIN API 客户端
 * @author xybbz
 * @date 2025/12/02
 * @constructor 创建[EmbyApiClient]
 */

class JellyfinApiClient : DefaultParentApiClient() {

    /**
     * 客户端名称
     */
    private var clientName: String = ""

    /**
     * 客户端版本
     */
    private var clientVersion: String = ""

    /**
     * 设备id
     */
    var deviceId: String = ""
        private set

    /**
     * 设备名称
     */
    private var deviceName: String = ""

    /**
     * api请求令牌
     */
    private var accessToken: String? = null
    private lateinit var jellyfinUserApi: UserApi
    private lateinit var jellyfinUserLibraryApi: UserLibraryApi
    private lateinit var jellyfinItemApi: ItemApi
    private lateinit var jellyfinLyricsApi: LyricsApi
    private lateinit var jellyfinUserViewsApi: UserViewsApi
    private lateinit var jellyfinPlaylistsApi: PlaylistsApi
    private lateinit var jellyfinArtistsApi: ArtistsApi
    private lateinit var jellyfinLibraryApi: LibraryApi
    private lateinit var jellyfinGenreApi: GenreApi


    /**
     * 创建客户端
     * 创建API客户端
     * @param [clientName] 客户端名称
     * @param [clientVersion] 客户端版本
     * @param [deviceId] 设备ID
     * @param [deviceName] 设备名称
     * @return [JellyfinApiClient]
     */
    fun createApiClient(
        clientName: String,
        clientVersion: String,
        deviceId: String,
        deviceName: String
    ): JellyfinApiClient {
        this.clientName = clientName
        this.clientVersion = clientVersion
        this.deviceId = deviceId
        this.deviceName = deviceName
        return this
    }

    /**
     * 更新token信息
     */
    fun updateAccessToken(accessToken: String?) {
        this.accessToken = accessToken
    }

    /**
     * 创建令牌
     * @return [String]
     */
    public override fun createToken(): String {
        val params = arrayOf(
            "Client" to clientName,
            "Version" to clientVersion,
            "DeviceId" to deviceId,
            "Device" to deviceName,
            "Token" to accessToken
        )

        // Format: `MediaBrowser key1="value1", key2="value2"`
        return params
            // Drop null values (token)
            .filterNot { (_, value) -> value == null }
            // Join parts
            .joinToString(
                separator = ", ",
                prefix = "${ApiConstants.AUTHORIZATION_SCHEME} ",
                transform = { (key, value) -> buildParameter(key, value!!) }
            )
    }

    /**
     * 获得用户接口服务
     */
    override fun userApi(restart: Boolean): UserApi {
        if (!this::jellyfinUserApi.isInitialized || restart) {
            jellyfinUserApi = UserApi(httpClient)
        }
        return jellyfinUserApi
    }

    /**
     *用户资源接口服务
     */
    override fun userLibraryApi(restart: Boolean): UserLibraryApi {
        if (!this::jellyfinUserLibraryApi.isInitialized || restart) {
            jellyfinUserLibraryApi = UserLibraryApi(httpClient)
        }
        return jellyfinUserLibraryApi
    }

    /**
     * 音乐,专辑,艺术家相关接口
     */
    override fun itemApi(restart: Boolean): ItemApi {
        if (!this::jellyfinItemApi.isInitialized || restart) {
            jellyfinItemApi = ItemApi(httpClient)
        }
        return jellyfinItemApi
    }

    /**
     * 歌词接口
     */
    override fun lyricsApi(restart: Boolean): LyricsApi {
        if (!this::jellyfinLyricsApi.isInitialized || restart) {
            jellyfinLyricsApi = LyricsApi(httpClient)
        }
        return jellyfinLyricsApi
    }


    /**
     * 用户视图信息
     */
    override fun userViewsApi(restart: Boolean): UserViewsApi {
        if (!this::jellyfinUserViewsApi.isInitialized || restart) {
            jellyfinUserViewsApi = UserViewsApi(httpClient)
        }
        return jellyfinUserViewsApi
    }

    /**
     * 播放列表接口
     */
    override fun playlistsApi(restart: Boolean): PlaylistsApi {
        if (!this::jellyfinPlaylistsApi.isInitialized || restart) {
            jellyfinPlaylistsApi = PlaylistsApi(httpClient)
        }
        return jellyfinPlaylistsApi
    }

    /**
     * 艺术家接口
     */
    override fun artistsApi(restart: Boolean): ArtistsApi {
        if (!this::jellyfinArtistsApi.isInitialized || restart) {
            jellyfinArtistsApi = ArtistsApi(httpClient)
        }
        return jellyfinArtistsApi
    }

    /**
     * 资源接口
     */
    override fun libraryApi(restart: Boolean): LibraryApi {
        if (!this::jellyfinLibraryApi.isInitialized || restart) {
            jellyfinLibraryApi = LibraryApi(httpClient)
        }
        return jellyfinLibraryApi
    }

    /**
     * 流派接口
     */
    override fun genreApi(restart: Boolean): GenreApi {
        if (!this::jellyfinGenreApi.isInitialized || restart) {
            jellyfinGenreApi = GenreApi(httpClient)
        }
        return jellyfinGenreApi
    }

    /**
     * 创建下载链接
     */
    override fun createDownloadUrl(itemId: String): String {
        return "/Items/${itemId}/Download"
    }

    /**
     * 登陆接口
     */
    override suspend fun login(clientLoginInfoReq: ClientLoginInfoReq): LoginSuccessData {

        try {
            val pingData = ping()
            logger.info { "ping数据返回: $pingData" }
        } catch (e: Exception) {
            when (e) {
                // 协程取消直接透传，避免被包装成登录失败。
                is CancellationException -> throw e
                !is UnauthorizedException -> {
                    Log.e("Jellyfin", "登录失败", e)
                    throw ConnectionException()
                }

                else -> {
                    Log.e("Jellyfin", "登录鉴权失败", e)
                    throw e
                }
            }
        }

        val responseData =
            userApi().authenticateByName(clientLoginInfoReq.toLogin())
        loginAfter(responseData.accessToken, clientLoginInfoReq = clientLoginInfoReq)
        val systemInfo = userApi().getSystemInfo()
        logger.info { "Jellyfin 登录完成" }
        return LoginSuccessData(
            userId = responseData.user?.id,
            serverId = responseData.serverId,
            serverName = systemInfo.serverName,
            version = systemInfo.version,
            ifEnabledDownload = responseData.user?.policy?.enableContentDownloading ?: false,
            ifEnabledDelete = responseData.user?.policy?.enableContentDeletion ?: false
        )
    }

    override suspend fun loginAfter(
        accessToken: String?,
        userId: String?,
        subsonicToken: String?,
        subsonicSalt: String?,
        clientLoginInfoReq: ClientLoginInfoReq
    ) {
        updateAccessToken(accessToken)
        updateTokenHeaderValue()
    }

    override suspend fun ping(): String {
        return userApi().postPingSystem()
    }

    /**
     * 创建图像URL
     * @param [itemId] 项目ID
     * @param [imageType] 图像类型
     * @param [fillWidth] 填充宽度
     * @param [fillHeight] 填充高度
     * @param [quality] 质量
     * @param [tag] 标签
     * @return [String]
     */
    fun createImageUrl(
        itemId: String,
        imageType: ImageType,
        fillWidth: Int? = null,
        fillHeight: Int? = null,
        quality: Int? = null,
        tag: String? = null
    ): String {
        return getItemImageUrl(
            itemId = itemId,
            imageType = imageType,
            fillWidth = fillWidth,
            fillHeight = fillHeight,
            quality = quality,
            tag = tag
        )
    }

    /**
     * 获得艺术家图片链接
     * @param [name] 姓名
     * @param [imageType] 图像类型
     * @param [imageIndex] 图像索引
     * @param [tag] 标签
     * @param [quality] 质量
     * @param [fillWidth] 填充宽度
     * @param [fillHeight] 填充高度
     * @return [String]
     */
    fun createArtistImageUrl(
        name: String,
        imageType: ImageType,
        imageIndex: Int,
        tag: String? = null,
        quality: Int? = null,
        fillWidth: Int? = null,
        fillHeight: Int? = null,
    ): String {
        return getArtistImageUrl(
            name = name,
            imageType = imageType,
            fillWidth = fillWidth,
            fillHeight = fillHeight,
            quality = quality,
            tag = tag,
            imageIndex = imageIndex
        )
    }

    /**
     * 创建音频URL
     * @param [itemId] 项目编号
     * @param [container] 容器
     * @param [audioCodec] 音频编解码器
     * @param [static] 是否是静态不转码的
     * @return [String]
     */

    fun createAudioUrl(
        itemId: String,
        audioCodec: AudioCodecEnum? = null,
        static: Boolean = true,
        audioBitRate: Int? = null
    ): String {
        return getAudioStreamUrl(
            itemId = itemId,
            audioCodec = audioCodec,
            static = static,
            audioBitRate = audioBitRate
        )
    }

    /**
     * 获取项目图像URL
     * @param [itemId] 项目ID
     * @param [imageType] 图像类型
     * @param [fillWidth] 填充宽度
     * @param [fillHeight] 填充高度
     * @param [quality] 质量
     * @param [tag] 标签
     * @return [String]
     */
    fun getItemImageUrl(
        itemId: String,
        imageType: ImageType,
        fillWidth: Int? = null,
        fillHeight: Int? = null,
        quality: Int? = null,
        tag: String? = null,
    ): String {
        return "/Items/${itemId}/Images/${imageType}?fillHeight=${fillHeight}&fillWidth=${fillWidth}&quality=${quality}&tag=${tag}"
    }

    /**
     * 获取艺术家图像URL
     * @param [name] 姓名
     * @param [imageType] 图像类型
     * @param [imageIndex] 图像索引
     * @param [tag] 标签
     * @param [quality] 质量
     * @param [fillWidth] 填充宽度
     * @param [fillHeight] 填充高度
     * @return [String]
     */
    fun getArtistImageUrl(
        name: String,
        imageType: ImageType,
        imageIndex: Int,
        tag: String? = null,
        quality: Int? = null,
        fillWidth: Int? = null,
        fillHeight: Int? = null,
    ): String {
        return "/Artists/${name}/Images/${imageType}/${imageIndex}?fillHeight=${fillHeight}&fillWidth=${fillWidth}&quality=${quality}&tag=${tag}"
    }

    private fun getAudioStreamUrl(
        itemId: String,
        audioCodec: AudioCodecEnum? = null,
        static: Boolean = true,
        audioBitRate: Int? = null
    ): String {
        return if (static){
            "/Audio/${itemId}/stream?" +
                    "deviceId=${deviceId}&static=${static}"
        }else {
            "/Audio/${itemId}/universal?" +
                    "deviceId=${deviceId}" +
                    "&AudioCodec=${audioCodec}&MaxStreamingBitrate=${audioBitRate}" +
                    "&Container=opus%2Cwebm%7Copus%2Cts%7Cmp3%2Cmp3%2Caac%2Cm4a%7Caac%2Cm4b%7Caac%2Cflac%2Cwebma%2Cwebm%7Cwebma%2Cwav%2Cogg" +
                    "&EnableRedirection=true&EnableRemoteMedia=false&EnableAudioVbrEncoding=true" +
                    "&transcodingProtocol=hls"
        }
    }

    /**
     * 清空数据
     */
    override fun release() {
        // 先释放基类持有的 HttpClient 连接池。
        super.release()
        createApiClient("", "", "", "")
    }

}
