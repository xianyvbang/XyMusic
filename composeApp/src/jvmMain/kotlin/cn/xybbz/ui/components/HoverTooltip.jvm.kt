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

package cn.xybbz.ui.components

import androidx.compose.runtime.Composable
import cn.xybbz.ui.windows.DesktopTooltipBox

/**
 * JVM 端悬停提示实现：鼠标悬停时展示桌面提示框。
 *
 * @param tooltip 悬停时展示的提示文案
 * @param content 需要绑定悬停提示的内容
 */
@Composable
internal actual fun HoverTooltip(
    tooltip: String,
    content: @Composable () -> Unit,
) {
    DesktopTooltipBox(tooltip = tooltip, content = content)
}
