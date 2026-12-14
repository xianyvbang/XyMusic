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

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cn.xybbz.ui.xy.XyIconButton
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.close_24px
import xymusic.composeapp.generated.resources.close_selection
import xymusic.composeapp.generated.resources.open_selection_function
import xymusic.composeapp.generated.resources.playlist_add_check_24px

/**
 * Android 端选择切换按钮实现：使用图标按钮，进入选择模式后切换为关闭图标。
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
    XyIconButton(
        onClick = onClick,
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(
                if (isSelecting) Res.drawable.close_24px else Res.drawable.playlist_add_check_24px
            ),
            contentDescription = stringResource(
                if (isSelecting) Res.string.close_selection else Res.string.open_selection_function
            )
        )
    }
}
