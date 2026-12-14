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

package cn.xybbz.api.converter

import cn.xybbz.platform.json.baseJson
import kotlinx.serialization.json.Json

/*
val module = SerializersModule {
    polymorphic(Request::class) {
        subclass(ItemRequest::class, ItemRequest.serializer())
        subclass(ScrobbleRequest::class, ScrobbleRequest.serializer())
        subclass(SubsonicSearchRequest::class, SubsonicSearchRequest.serializer())
        subclass(ViewRequest::class, ViewRequest.serializer())
        // 其他子类都要注册
    }
}
*/

/**
 * 网络层统一使用的 JSON 编解码器。
 *
 * 基础配置（容忍未知字段、写入默认值、不输出 null）来自跨模块共享的 [baseJson]，
 * 这里只叠加网络层特有的多态类型字段名配置。
 */
val jsonSerializer = Json(from = baseJson) {
    // 多态序列化时用于区分具体子类型的字段名
    classDiscriminator = "__type"
}