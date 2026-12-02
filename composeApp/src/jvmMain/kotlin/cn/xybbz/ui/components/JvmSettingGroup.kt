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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.XyText

/**
 * JVM 设置页分组网格。
 *
 * 分组按标签页内的先后顺序纵向排列，每组独占整行宽度；
 * 回调参数为每个分组应使用的宽度，保证调用方无需关心布局细节。
 *
 * @param modifier 外层修饰符。
 * @param verticalGap 分组纵向间距。
 * @param content 分组内容，参数为单个分组的宽度。
 */
@Composable
internal fun JvmSettingGroupGrid(
    modifier: Modifier = Modifier,
    verticalGap: Dp = JvmSettingGroupVerticalGap,
    content: @Composable (groupWidth: Dp) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // 先取出可用宽度，避免在 Column 作用域内隐式接收者遮蔽 maxWidth。
        val groupWidth = maxWidth
        // 分组纵向堆叠，宽度统一铺满内容区。
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(verticalGap),
        ) {
            content(groupWidth)
        }
    }
}

/**
 * JVM 设置页分组。
 *
 * 分组使用设计稿的小标题加左侧强调条；分组内的设置项横向排列，
 * 每行最多三个，窄窗口下自动减少每行数量。
 *
 * @param title 分组标题。
 * @param modifier 外层修饰符，通常由 [JvmSettingGroupGrid] 下发宽度。
 * @param content 分组内的设置行。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JvmSettingGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable FlowRowScope.() -> Unit,
) {
    Column(modifier = modifier) {
        JvmSettingGroupHeader(title = title)
        Spacer(modifier = Modifier.height(XyTheme.dimens.outerVerticalPadding))
        JvmSettingItemFlow(content = content)
    }
}

/**
 * JVM 设置页设置项横向排列容器。
 *
 * 按可用宽度计算每行能放下的设置项数量，最多三个并等宽平分整行；
 * 供分组内容和需要混排整行信息的宽内容分组复用。
 *
 * @param modifier 外层修饰符。
 * @param content 需要横向排列的设置项。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JvmSettingItemFlow(
    modifier: Modifier = Modifier,
    content: @Composable FlowRowScope.() -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        // 先取整成像素再计算，避免 Dp 换算取整导致同一行放不下第三个设置项。
        val maxWidthPx = with(density) { maxWidth.roundToPx() }
        val itemGapPx = with(density) { JvmSettingGroupItemGap.roundToPx() }
        val itemMinWidthPx = with(density) { JvmSettingGroupItemMinWidth.roundToPx() }
        // 按可用宽度计算每行能放下的设置项数量，最多三个，窄窗口退化为单个。
        val columnCount = ((maxWidthPx + itemGapPx) / (itemMinWidthPx + itemGapPx))
            .coerceIn(1, JvmSettingGroupMaxColumnCount)
        // 设置项等宽平分整行并向下取整，保证同一行内的设置项一定放得下。
        val itemWidthPx = (maxWidthPx - itemGapPx * (columnCount - 1)) / columnCount
        val itemWidth = with(density) { itemWidthPx.toDp() }
        CompositionLocalProvider(LocalJvmSettingItemWidth provides itemWidth) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JvmSettingGroupItemGap),
                verticalArrangement = Arrangement.spacedBy(JvmSettingGroupItemVerticalGap),
                itemVerticalAlignment = Alignment.Top,
                content = content,
            )
        }
    }
}

/**
 * 设置项宽度比例覆盖容器。
 *
 * 用于让个别设置项突破分组默认的等分宽度，例如路径类设置项按整行宽度的三分之二展示；
 * 内部设置项通过覆盖 [LocalJvmSettingItemWidth] 读取到按比例换算后的固定宽度。
 *
 * @param fraction 宽度比例，取值为 0 到 1，例如 2f / 3f 表示占整行宽度的三分之二。
 * @param content 需要覆盖宽度的设置项内容。
 */
@Composable
internal fun JvmSettingItemWidthFraction(
    fraction: Float,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints {
        // 以当前可用宽度为基准换算目标宽度，兼容不同窗口尺寸下的分组宽度。
        val targetWidth = maxWidth * fraction
        CompositionLocalProvider(LocalJvmSettingItemWidth provides targetWidth) {
            content()
        }
    }
}

/**
 * JVM 设置页宽内容分组。
 *
 * 标题与普通设置分组保持一致，内容区不再切分固定宽度，
 * 用于存储占用、路径管理等需要整行展示的信息块。
 *
 * @param title 分组标题。
 * @param modifier 外层修饰符，通常由设置页分组网格下发宽度。
 * @param content 分组内的整行内容。
 */
@Composable
internal fun JvmSettingWideGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        JvmSettingGroupHeader(title = title)
        Spacer(modifier = Modifier.height(XyTheme.dimens.outerVerticalPadding))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(XyTheme.dimens.contentPadding),
            content = content,
        )
    }
}

/**
 * 设置分组标题行：左侧强调条加小标题，保证普通分组与宽内容分组视觉一致。
 *
 * @param title 分组标题。
 */
@Composable
private fun JvmSettingGroupHeader(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(XyTheme.dimens.outerVerticalPadding),
    ) {
        Box(
            modifier = Modifier
                .width(JvmSettingGroupMarkerWidth)
                .height(JvmSettingGroupMarkerHeight)
                .background(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(2.dp),
                )
        )
        XyText(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
