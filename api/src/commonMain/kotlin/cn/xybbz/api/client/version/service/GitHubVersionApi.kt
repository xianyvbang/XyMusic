package cn.xybbz.api.client.version.service

import cn.xybbz.api.base.IDownLoadApi
import cn.xybbz.api.client.version.data.ReleasesData
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText

class GitHubVersionApi(private val httpClient: HttpClient) : IDownLoadApi(httpClient) {

    /**
     * 获取仓库的 Release 列表（按发布时间倒序，不包含草稿）。
     *
     * 不使用 /releases/latest：该接口会忽略标记为预发布（prerelease）的版本，
     * 当仓库把新版本按预发布发布时会一直返回旧版本，导致检查更新失效。
     *
     * @param perPage 拉取数量，需要覆盖最近的若干个发布。
     * @return Release 列表。
     */
    suspend fun getReleasesInfoList(
        owner: String = "xianyvbang",
        repo: String = "XyMusic",
        perPage: Int = 30,
    ): List<ReleasesData> {
        return httpClient.get("/repos/${owner}/${repo}/releases?per_page=${perPage}").body()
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