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

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** JVM 设置页连接列表卡片双列布局的单卡最小宽度。 */
internal val JvmSettingConnectionCardMinWidth = 240.dp

/** JVM 设置页头像统一尺寸，连接和媒体库等头像类入口共用。 */
internal val JvmSettingAvatarSize = 56.dp

/** JVM 设置页连接表单卡片的最小高度。 */
internal val JvmSettingConnectionFormCardMinHeight = 118.dp

/** JVM 设置页内容卡片切换为双列的统一宽度断点。 */
internal val JvmSettingContentGridTwoColumnBreakpoint = 640.dp

/** JVM 设置页媒体库列表单行最小高度。 */
internal val JvmSettingLibraryRowMinHeight = 76.dp

/** JVM 设置页界面预览卡片的最小高度。 */
internal val JvmSettingInterfaceMiniPreviewHeight = 230.dp

/** 设置页统一图标容器尺寸。 */
internal val JvmSettingIconSize = 30.dp

/** 设置分组之间的纵向间距。 */
internal val JvmSettingGroupVerticalGap = 32.dp

/** 设置分组内每个设置项的最小宽度，低于该宽度时减少每行展示的数量。 */
internal val JvmSettingGroupItemMinWidth = 240.dp

/** 设置分组内设置项的横向间距。 */
internal val JvmSettingGroupItemGap = 12.dp

/** 设置分组内设置项的纵向间距。 */
internal val JvmSettingGroupItemVerticalGap = 2.dp

/** 设置分组内每行最多展示的设置项数量。 */
internal const val JvmSettingGroupMaxColumnCount = 3

/** 分组内设置项的固定宽度；为空时设置项按整行铺满。 */
internal val LocalJvmSettingItemWidth = compositionLocalOf<Dp?> { null }

/** 设置分组标题左侧强调条宽度。 */
internal val JvmSettingGroupMarkerWidth = 3.dp

/** 设置分组标题左侧强调条高度。 */
internal val JvmSettingGroupMarkerHeight = 11.dp

/** 设置行悬停时左侧强调条宽度。 */
internal val JvmSettingRowMarkerWidth = 2.dp

/** 设置行悬停时左侧强调条高度。 */
internal val JvmSettingRowMarkerHeight = 40.dp
