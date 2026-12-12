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

package cn.xybbz.ui.resources

import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import xymusic.ui.generated.resources.Res
import xymusic.ui.generated.resources.back
import xymusic.ui.generated.resources.cancel
import xymusic.ui.generated.resources.check_24px
import xymusic.ui.generated.resources.confirm
import xymusic.ui.generated.resources.download_24px
import xymusic.ui.generated.resources.downloaded
import xymusic.ui.generated.resources.favorite_24px
import xymusic.ui.generated.resources.favorite_border_24px
import xymusic.ui.generated.resources.info_24px
import xymusic.ui.generated.resources.refresh
import xymusic.ui.generated.resources.refresh_24px
import xymusic.ui.generated.resources.warning_24px

/**
 * ui 模块对外暴露的通用图标资源。
 *
 * ui 与 composeApp 共用同一批图标，统一从这里引用，避免两个模块重复维护同名资源。
 */
object XyIcons {

    /** 勾选图标 */
    val check: DrawableResource = Res.drawable.check_24px

    /** 下载图标 */
    val download: DrawableResource = Res.drawable.download_24px

    /** 已收藏图标（实心） */
    val favorite: DrawableResource = Res.drawable.favorite_24px

    /** 未收藏图标（描边） */
    val favoriteBorder: DrawableResource = Res.drawable.favorite_border_24px

    /** 信息提示图标 */
    val info: DrawableResource = Res.drawable.info_24px

    /** 警告/错误图标 */
    val warning: DrawableResource = Res.drawable.warning_24px

    /** 刷新图标 */
    val refresh: DrawableResource = Res.drawable.refresh_24px
}

/**
 * ui 模块对外暴露的通用文案资源。
 *
 * 仅收纳 composeApp 需要跨模块复用的通用文案，其余文案仍保留在 composeApp 中。
 */
object XyStrings {

    /** 返回 */
    val back: StringResource = Res.string.back

    /** 取消 */
    val cancel: StringResource = Res.string.cancel

    /** 确定 */
    val confirm: StringResource = Res.string.confirm

    /** 已下载 */
    val downloaded: StringResource = Res.string.downloaded

    /** 刷新 */
    val refresh: StringResource = Res.string.refresh
}
