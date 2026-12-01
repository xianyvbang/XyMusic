package cn.xybbz.api.client.version.service

import cn.xybbz.api.base.IDownLoadApi
import cn.xybbz.api.client.version.data.ReleasesData
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText

class GitHubVersionApi(private val httpClient: HttpClient) : IDownLoadApi(httpClient) {

    suspend fun getLatestReleasesInfo(
        owner: String = "xianyvbang",
        repo: String = "XyMusic"
    ): ReleasesData? {
        return httpClient.get("/repos/${owner}/${repo}/releases/latest").body()
    }

    /**
     * 读取 XyMusic 仓库内的原始文本文件。
     *
     * @param path 相对仓库根目录的文件路径，例如 SERVICE_AGREEMENT.md。
     * @return 文件文本内容。
     */
    suspend fun getRepositoryRawText(path: String): String {
        return httpClient.get(
            "https://raw.githubusercontent.com/xianyvbang/XyMusic/main/$path"
        ).bodyAsText()
    }

}