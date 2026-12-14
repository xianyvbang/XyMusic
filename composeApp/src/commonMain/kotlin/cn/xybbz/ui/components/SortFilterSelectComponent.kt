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

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cn.xybbz.common.enums.SortTypeEnum

/**
 * 选择切换按钮。
 *
 * 两端统一使用与筛选、排序入口一致的图标按钮样式，不带文字；
 * 进入选择与退出选择使用各平台现有图标，因此通过 expect/actual 按平台拆分实现。
 *
 * @param isSelecting 当前是否处于选择模式
 * @param onClick 点击回调，由调用方根据当前状态执行进入或退出选择模式
 * @param modifier 外层修饰符
 */
@Composable
expect fun SelectionToggleButton(
    isSelecting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
)

/**
 * 排序筛选选择组合组件。
 *
 * 把「排序筛选通用组」与「选择切换按钮」封装为一个整体，供同时具备
 * 筛选、排序、选择能力的页面复用（音乐列表、专辑详情等）。
 * 进入选择模式后自动隐藏排序筛选入口，只保留退出选择按钮。
 *
 * @param modifier 外层修饰符
 * @param ifSelecting 当前是否处于选择模式
 * @param onToggleSelection 点击选择切换按钮
 * @param ifShowSortAndFilter 是否展示排序筛选通用组（按数据源能力开关）
 * @param onIfSelectOneYear 是否支持单年筛选
 * @param onIfStartEndYear 是否支持年份范围筛选
 * @param onIfSort 是否支持排序
 * @param onIfFavoriteFilter 是否支持收藏筛选
 * @param onSortTypeClick 点击排序类型
 * @param onSortType 当前排序类型
 * @param onDefaultSortType 默认排序类型
 * @param sortTypeList 可选的排序类型列表
 * @param onIfFavorite 当前是否为收藏筛选
 * @param setFavorite 设置收藏筛选
 * @param onYearSet 可选的年份集合
 * @param onSelectYear 当前选中的单年
 * @param onSetSelectYear 设置单年筛选
 * @param onSelectRangeYear 当前选中的年份范围
 * @param onSetSelectRangeYear 设置年份范围筛选
 * @param onEnabledClearClick 清除按钮是否可用
 * @param onClearFilterOrShort 清除筛选或排序
 */
@Composable
fun SortFilterSelectComponent(
    modifier: Modifier = Modifier,
    ifSelecting: Boolean,
    onToggleSelection: () -> Unit,
    ifShowSortAndFilter: () -> Boolean = { true },
    onIfSelectOneYear: () -> Boolean?,
    onIfStartEndYear: () -> Boolean?,
    onIfSort: () -> Boolean?,
    onIfFavoriteFilter: () -> Boolean?,
    onSortTypeClick: suspend (SortTypeEnum) -> Unit,
    onSortType: () -> SortTypeEnum?,
    onDefaultSortType: () -> SortTypeEnum,
    sortTypeList: List<SortTypeEnum> = SortTypeEnum.entries,
    onIfFavorite: () -> Boolean,
    setFavorite: suspend (Boolean) -> Unit,
    onYearSet: () -> Set<Int>,
    onSelectYear: () -> Int?,
    onSetSelectYear: suspend (Int?) -> Unit,
    onSelectRangeYear: () -> List<Int>?,
    onSetSelectRangeYear: suspend (List<Int?>) -> Unit,
    onEnabledClearClick: () -> Boolean,
    onClearFilterOrShort: suspend () -> Unit,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 选择模式下隐藏排序筛选入口，避免与选择操作栏重复
        if (!ifSelecting && ifShowSortAndFilter()) {
            SortFilterGroupComponent(
                onIfSelectOneYear = onIfSelectOneYear,
                onIfStartEndYear = onIfStartEndYear,
                onIfSort = onIfSort,
                onIfFavoriteFilter = onIfFavoriteFilter,
                onSortTypeClick = onSortTypeClick,
                onSortType = onSortType,
                onDefaultSortType = onDefaultSortType,
                sortTypeList = sortTypeList,
                onIfFavorite = onIfFavorite,
                setFavorite = setFavorite,
                onYearSet = onYearSet,
                onSelectYear = onSelectYear,
                onSetSelectYear = onSetSelectYear,
                onSelectRangeYear = onSelectRangeYear,
                onSetSelectRangeYear = onSetSelectRangeYear,
                onEnabledClearClick = onEnabledClearClick,
                onClearFilterOrShort = onClearFilterOrShort,
            )
        }
        SelectionToggleButton(
            isSelecting = ifSelecting,
            onClick = onToggleSelection,
        )
    }
}
