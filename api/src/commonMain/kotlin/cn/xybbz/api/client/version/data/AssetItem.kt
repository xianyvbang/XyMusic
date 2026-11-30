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

package cn.xybbz.api.client.version.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AssetItem(
    // GitHub 返回的资源 id 为数字，避免按字符串解析导致反序列化失败
    val id: Long,
    val name:String,
    val size: Long,
    // 摘要字段在部分资源上可能为空
    val digest:String? = null,
    //私有仓库下载地址
    val url:String,
    //公开仓库下载地址
    @SerialName(value = "browser_download_url")
    val browserDownloadUrl:String,
    @SerialName(value = "content_type")
    val contentType:String,
    @SerialName(value = "created_at")
    val createdAt:String,
    @SerialName(value = "updated_at")
    val updatedAt:String
)
