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
import androidx.compose.ui.Modifier

/**
 * JVM 端选择切换按钮实现：复用全局统一的图标式批量选择开关按钮。
 *
 * @param isSelecting 当前是否处于选择模式
 * @param onClick 点击回调
 * @param modifier 外层修饰符
 */
@Composable
actual fun SelectionToggleButton(
    isSelecting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    JvmSelectionToggleButton(
        isSelecting = isSelecting,
        onClick = onClick,
        modifier = modifier,
    )
}
