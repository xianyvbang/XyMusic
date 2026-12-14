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

/**
 * 桌面端悬停提示封装。
 *
 * JVM 端鼠标悬停时展示 [tooltip] 文本提示，移动端没有悬停概念，
 * 因此通过 expect/actual 按平台区分实现，移动端直接渲染内容。
 *
 * @param tooltip 悬停时展示的提示文案
 * @param content 需要绑定悬停提示的内容
 */
@Composable
internal expect fun HoverTooltip(
    tooltip: String,
    content: @Composable () -> Unit,
)
