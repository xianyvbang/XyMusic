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

package cn.xybbz.localdata.enums

import kotlinx.serialization.Serializable

/**
 * 主题类型
 * @author 刘梦龙
 * @date 2024/12/20
 * @constructor 创建[ThemeTypeEnum]
 */
@Serializable
enum class ThemeTypeEnum {

    /**
     * 跟随系统
     */
    SYSTEM,
    /**
     * 暗色
     */
    DARK,
    /**
     * 亮色
     */
    LIGHT

}