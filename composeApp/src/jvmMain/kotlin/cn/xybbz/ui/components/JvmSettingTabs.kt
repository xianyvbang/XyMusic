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

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.LazyColumnNotComponent

/** 设置页顶部标签之间的横向间距，对齐设计稿的标签排布。 */
private val JvmSettingTabSpacing = 26.dp

/**
 * JVM 设置页顶部标签项数据。
 *
 * @param key 标签唯一标识，同时用作滚动列表中分组 item 的 key。
 * @param title 标签展示文案。
 */
internal data class JvmSettingTabItem(
    val key: String,
    val title: String,
)

/**
 * JVM 设置页顶部标签栏。
 *
 * 固定在页面顶部，不随内容滚动；点击标签会回调对应索引，由调用方负责滚动到指定分组。
 *
 * @param tabs 标签数据列表。
 * @param selectedIndex 当前高亮的标签索引。
 * @param modifier 外层修饰符。
 * @param onSelected 标签点击回调，参数为被点击标签的索引。
 */
@Composable
internal fun JvmSettingTabBar(
    tabs: List<JvmSettingTabItem>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    onSelected: (Int) -> Unit,
) {
    // 标签数量较多时允许横向滚动，避免窄窗口下挤压变形。
    val scrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(JvmSettingTabSpacing),
            verticalAlignment = Alignment.Bottom,
        ) {
            tabs.forEachIndexed { index, tab ->
                // 复用通用下划线标签，与艺术家详情页章节导航保持一致的交互与视觉
                JvmUnderlineTab(
                    title = tab.title,
                    selected = index == selectedIndex,
                    onClick = { onSelected(index) },
                )
            }
        }

        // 标签栏底部分隔线，呼应设计稿中固定头部与滚动内容之间的细线。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
        )
    }
}

/**
 * JVM 设置页标签分区分隔线。
 *
 * 每个标签页顶部绘制一条横线，把不同标签的内容在视觉上区分开。
 */
@Composable
internal fun JvmSettingTabDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = XyTheme.dimens.outerVerticalPadding)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    )
}

/**
 * JVM 设置页专用 LazyColumn。
 *
 * 与 [JvmSettingPageScaffold] 中的通用列表不同，设置页需要“固定头部 + 独立滚动内容”，
 * 因此这里把 [LazyListState] 暴露给调用方，便于顶部标签栏做滚动定位与滚动联动。
 *
 * @param lazyState 列表滚动状态，调用方持有以便标签栏定位。
 * @param modifier 外层修饰符。
 * @param contentPadding 列表内容内边距。
 * @param verticalArrangement 列表条目之间的纵向间距。
 * @param horizontalAlignment 列表条目的横向对齐方式。
 * @param content 列表条目内容。
 */
@Composable
internal fun JvmSettingLazyColumn(
    lazyState: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = XyTheme.dimens.outerHorizontalPadding,
        vertical = XyTheme.dimens.outerVerticalPadding * 2,
    ),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(
        XyTheme.dimens.outerVerticalPadding * 2
    ),
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    content: LazyListScope.() -> Unit,
) {
    LazyColumnNotComponent(
        modifier = modifier.fillMaxSize(),
        state = lazyState,
        contentPadding = contentPadding,
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        items = content,
    )
}
