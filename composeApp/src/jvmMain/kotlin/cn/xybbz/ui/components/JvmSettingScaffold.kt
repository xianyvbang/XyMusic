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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.XyColumnScreen

/**
 * JVM 设置页统一换行容器。
 *
 * @param modifier 外层修饰符，默认铺满父级宽度。
 * @param horizontalArrangement 横向间距和对齐方式。
 * @param verticalArrangement 纵向间距。
 * @param itemVerticalAlignment 每个 item 在所在行内的垂直对齐方式。
 * @param content 容器内的可换行内容。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JvmSettingFlowRow(
    modifier: Modifier = Modifier.fillMaxWidth(),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(XyTheme.dimens.contentPadding),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(XyTheme.dimens.contentPadding),
    itemVerticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable FlowRowScope.() -> Unit,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement,
        itemVerticalAlignment = itemVerticalAlignment,
        content = content
    )
}

/**
 * 设置类页面固定头部的统一内边距：左右对齐窗口边距，顶部预留与内容区一致的页头间距。
 */
internal val JvmSettingPageHeaderPadding: PaddingValues
    @Composable get() = PaddingValues(
        start = XyTheme.dimens.outerHorizontalPadding,
        end = XyTheme.dimens.outerHorizontalPadding,
        top = XyTheme.dimens.outerVerticalPadding * 2,
    )

/**
 * 设置类页面内容的统一内边距：左右对齐窗口边距，顶部预留页头间距，底部留出滚动余量。
 */
internal val JvmSettingPageContentPadding: PaddingValues
    @Composable get() = PaddingValues(
        start = XyTheme.dimens.outerHorizontalPadding,
        end = XyTheme.dimens.outerHorizontalPadding,
        top = XyTheme.dimens.outerVerticalPadding * 2,
        bottom = XyTheme.dimens.outerVerticalPadding * 6,
    )

/**
 * JVM 设置类页面的通用列表外壳。
 *
 * @param modifier 传给内部列表的修饰符。
 * @param contentPadding 列表内容内边距，默认使用设置类页面的统一内边距。
 * @param verticalArrangement 列表条目之间的纵向间距。
 * @param topBar 页面顶部栏；为空时不显示。
 * @param content 页面主体内容，默认按设置页统一纵向间距排列。
 */
@Composable
internal fun JvmSettingPageScaffold(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = JvmSettingPageContentPadding,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(
        XyTheme.dimens.outerVerticalPadding * 2
    ),
    topBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    XyColumnScreen {
        topBar?.invoke()
        JvmLazyListComponent(
            modifier = modifier.fillMaxSize(),
            pagingItems = null,
            contentPadding = contentPadding,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = verticalArrangement,
            lazyColumnBottom = null
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(XyTheme.dimens.outerVerticalPadding * 2),
                    content = content
                )
            }
        }
    }
}
