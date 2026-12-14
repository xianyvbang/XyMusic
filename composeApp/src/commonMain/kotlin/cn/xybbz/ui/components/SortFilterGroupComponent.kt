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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cn.xybbz.common.enums.SortTypeEnum
import cn.xybbz.platform.utils.DateUtil
import cn.xybbz.ui.ext.composeClick
import cn.xybbz.ui.icons.filter_alt
import cn.xybbz.ui.popup.MenuItemDefaultData
import cn.xybbz.ui.popup.XyDropdownMenu
import cn.xybbz.ui.resources.XyIcons
import cn.xybbz.ui.resources.XyStrings
import cn.xybbz.ui.xy.LazyColumnBottomSheetComponent
import cn.xybbz.ui.xy.XyItemIconSelect
import cn.xybbz.ui.xy.XyRow
import cn.xybbz.ui.xy.XyText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.calendar_today_24px
import xymusic.composeapp.generated.resources.can_cancel_favorite_filter
import xymusic.composeapp.generated.resources.can_get_favorite_music
import xymusic.composeapp.generated.resources.cancel_favorite_filter
import xymusic.composeapp.generated.resources.clear_filters
import xymusic.composeapp.generated.resources.close_24px
import xymusic.composeapp.generated.resources.filter
import xymusic.composeapp.generated.resources.get_favorite_music
import xymusic.composeapp.generated.resources.select_sort_method
import xymusic.composeapp.generated.resources.sort_24px
import xymusic.composeapp.generated.resources.sort_method
import xymusic.composeapp.generated.resources.year_filter
import xymusic.composeapp.generated.resources.year_selection
import cn.xybbz.ui.xy.XyIconButton as IconButton

/**
 * 筛选菜单组件。
 *
 * 从原「排序 + 筛选」合并组件中拆分出来，只负责筛选相关交互：
 * 收藏筛选切换、单年筛选、年份范围筛选与清除筛选。
 * 筛选按钮与筛选下拉菜单、年份选择弹层一起封装，页面只需传入数据回调。
 *
 * @param modifier 外层修饰符
 * @param onIfSelectOneYear 是否支持单年筛选
 * @param onIfStartEndYear 是否支持年份范围筛选
 * @param onIfFavoriteFilter 是否支持收藏筛选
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterMenuComponent(
    modifier: Modifier = Modifier,
    onIfSelectOneYear: () -> Boolean?,
    onIfStartEndYear: () -> Boolean?,
    onIfFavoriteFilter: () -> Boolean?,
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
    val coroutineScope = rememberCoroutineScope()

    // 筛选菜单是否展示
    var ifShowFilterMenu by remember {
        mutableStateOf(false)
    }

    // 单年筛选弹层是否打开
    var ifOpenYearFilterBottom by remember {
        mutableStateOf(false)
    }

    // 年份范围筛选弹层是否打开
    var ifOpenYearRangeFilterBottom by remember {
        mutableStateOf(false)
    }

    // 筛选按钮文案同时作为无障碍描述与桌面悬停提示
    val filterText = stringResource(Res.string.filter)
    Box(modifier = modifier) {
        HoverTooltip(tooltip = filterText) {
            IconButton(onClick = {
                ifShowFilterMenu = true
            }) {
                Icon(
                    imageVector = filter_alt,
                    contentDescription = filterText
                )
            }
        }

        XyDropdownMenu(
            onIfShowMenu = { ifShowFilterMenu },
            onSetIfShowMenu = { ifShowFilterMenu = it },
            modifier = Modifier
                .width(250.dp),
            itemDataList = listOf(
                // 收藏筛选
                MenuItemDefaultData(
                    title = if (onIfFavorite()) stringResource(Res.string.cancel_favorite_filter) else stringResource(
                        Res.string.get_favorite_music
                    ),
                    trailingIcon = {
                        Icon(
                            painter = painterResource(if (onIfFavorite()) XyIcons.favoriteBorder else XyIcons.favorite),
                            contentDescription = if (onIfFavorite()) stringResource(Res.string.can_cancel_favorite_filter) else stringResource(
                                Res.string.can_get_favorite_music
                            ),
                            tint = if (onIfFavorite()) Color.Red else MaterialTheme.colorScheme.onSurface
                        )

                    },
                    onClick = composeClick {
                        ifShowFilterMenu = false
                        coroutineScope.launch {
                            setFavorite(!onIfFavorite())
                        }
                    }, ifItemShow = { onIfFavoriteFilter() == true }),
                // 单年筛选
                MenuItemDefaultData(
                    title = stringResource(Res.string.year_filter),
                    trailingIcon = {
                        Icon(
                            painter = painterResource(Res.drawable.calendar_today_24px),
                            contentDescription = stringResource(Res.string.year_filter),
                        )

                    },
                    onClick = composeClick {
                        ifShowFilterMenu = false
                        ifOpenYearFilterBottom = true
                    },
                    ifItemShow = { onIfSelectOneYear.invoke() == true }),
                // 年份范围筛选
                MenuItemDefaultData(
                    title = stringResource(Res.string.year_filter),
                    trailingIcon = {
                        Icon(
                            painter = painterResource(Res.drawable.calendar_today_24px),
                            contentDescription = stringResource(Res.string.year_filter),
                        )

                    },
                    onClick = composeClick {
                        ifShowFilterMenu = false
                        ifOpenYearRangeFilterBottom = true
                    },
                    ifItemShow = { onIfStartEndYear.invoke() == true }),
                // 清除筛选
                MenuItemDefaultData(
                    title = stringResource(Res.string.clear_filters),
                    enabled = onEnabledClearClick(),
                    trailingIcon = {
                        Icon(
                            painter = painterResource(Res.drawable.close_24px),
                            contentDescription = stringResource(Res.string.clear_filters),
                        )

                    },
                    onClick = composeClick {
                        ifShowFilterMenu = false
                        coroutineScope.launch {
                            onClearFilterOrShort()
                        }
                    },
                    ifItemShow = { true })
            )
        )
    }

    YearFilterComponent(
        ifDisplay = { ifOpenYearFilterBottom },
        onSetDisplay = { ifOpenYearFilterBottom = it },
        onYearSet = onYearSet,
        onSelectYear = onSelectYear,
        onSetSelectYear = onSetSelectYear
    )

    YearRangeFilterComponent(
        ifDisplay = { ifOpenYearRangeFilterBottom },
        onSetDisplay = { ifOpenYearRangeFilterBottom = it },
        onYearSet = { listOf(onYearSet(), onYearSet()) },
        onSelectRangeYear = onSelectRangeYear,
        onSetSelectRangeYear = onSetSelectRangeYear
    )
}

/**
 * 排序菜单组件。
 *
 * 从原「排序 + 筛选」合并组件中拆分出来，只负责排序入口与排序方式弹层；
 * 排序方式弹层在 JVM 端表现为右侧抽屉，在移动端表现为底部弹层（见 [SortFilterPlatformSheet]）。
 *
 * @param modifier 外层修饰符
 * @param onSortTypeClick 点击排序类型
 * @param onSortType 当前排序类型
 * @param onDefaultSortType 默认排序类型，重复点击当前排序时回退到该值
 * @param sortTypeList 可选的排序类型列表
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortMenuComponent(
    modifier: Modifier = Modifier,
    onSortTypeClick: suspend (SortTypeEnum) -> Unit,
    onSortType: () -> SortTypeEnum?,
    onDefaultSortType: () -> SortTypeEnum,
    sortTypeList: List<SortTypeEnum> = SortTypeEnum.entries,
) {
    // 排序方式弹层是否打开
    var ifOpenSortSheet by remember {
        mutableStateOf(false)
    }

    // 保留隐藏、半展开、全展开三种停靠位置（默认三态，故只需指定初始值）
    val bottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden
    )

    // 排序按钮文案同时作为无障碍描述与桌面悬停提示
    val sortText = stringResource(Res.string.sort_method)
    Box(modifier = modifier) {
        HoverTooltip(tooltip = sortText) {
            IconButton(onClick = {
                ifOpenSortSheet = true
            }) {
                Icon(
                    painter = painterResource(Res.drawable.sort_24px),
                    contentDescription = sortText
                )
            }
        }
    }

    SortTypeBottomSheet(
        bottomSheetState = bottomSheetState,
        ifDisplay = { ifOpenSortSheet },
        onSetDisplay = { ifOpenSortSheet = it },
        sortTypeList = sortTypeList,
        onSortType = onSortType,
        onSortTypeClick = onSortTypeClick,
        onDefaultSortType = onDefaultSortType
    )
}

/**
 * 排序筛选通用组。
 *
 * 把筛选入口与排序入口组合在同一行，供各级音乐/专辑列表复用；
 * 排序入口按数据源能力 [onIfSort] 决定是否展示，筛选入口保持常驻。
 *
 * @param modifier 外层修饰符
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
fun SortFilterGroupComponent(
    modifier: Modifier = Modifier,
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
        FilterMenuComponent(
            onIfSelectOneYear = onIfSelectOneYear,
            onIfStartEndYear = onIfStartEndYear,
            onIfFavoriteFilter = onIfFavoriteFilter,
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
        // 排序入口只在数据源支持排序时展示
        if (onIfSort() == true) {
            SortMenuComponent(
                onSortTypeClick = onSortTypeClick,
                onSortType = onSortType,
                onDefaultSortType = onDefaultSortType,
                sortTypeList = sortTypeList,
            )
        }
    }
}

/**
 * 排序方式弹层。
 *
 * @param modifier 外层修饰符
 * @param bottomSheetState 弹层状态
 * @param ifDisplay 是否展示
 * @param onSetDisplay 设置是否展示
 * @param sortTypeList 可选的排序类型列表
 * @param onSortType 当前排序类型
 * @param onSortTypeClick 点击排序类型
 * @param onDefaultSortType 默认排序类型，重复点击当前排序时回退到该值
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortTypeBottomSheet(
    modifier: Modifier = Modifier,
    // 保留隐藏、半展开、全展开三种停靠位置（默认三态，故只需指定初始值）
    bottomSheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden
    ),
    ifDisplay: () -> Boolean,
    onSetDisplay: (Boolean) -> Unit,
    sortTypeList: List<SortTypeEnum>,
    onSortType: () -> SortTypeEnum?,
    onSortTypeClick: suspend (SortTypeEnum) -> Unit,
    onDefaultSortType: () -> SortTypeEnum,
) {
    val coroutineScope = rememberCoroutineScope()
    SortFilterPlatformSheet(
        bottomSheetState = bottomSheetState,
        modifier = modifier,
        onIfDisplay = ifDisplay,
        onClose = onSetDisplay,
        dragHandle = null,
        titleText = stringResource(Res.string.select_sort_method)
    ) {
        LazyColumnBottomSheetComponent(vertical = 0.dp) {
            items(sortTypeList) { item ->
                XyItemIconSelect(
                    text = stringResource(item.title),
                    painter = item.painter,
                    onIfSelected = { onSortType() == item }) {
                    coroutineScope.launch {
                        if (onSortType() == item) {
                            onSortTypeClick(onDefaultSortType())
                        } else {
                            onSortTypeClick(item)
                        }
                        hideSortFilterPlatformSheet(bottomSheetState)
                        onSetDisplay(false)
                    }
                }
            }
        }
    }
}

/**
 * 单年筛选弹层。
 *
 * @param modifier 外层修饰符
 * @param bottomSheetState 弹层状态
 * @param ifDisplay 是否展示
 * @param onSetDisplay 设置是否展示
 * @param onYearSet 可选的年份集合
 * @param onSelectYear 当前选中的单年
 * @param onSetSelectYear 设置单年筛选
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YearFilterComponent(
    modifier: Modifier = Modifier,
    // 保留隐藏、半展开、全展开三种停靠位置（默认三态，故只需指定初始值）
    bottomSheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden
    ),
    ifDisplay: () -> Boolean,
    onSetDisplay: (Boolean) -> Unit,
    onYearSet: () -> Set<Int>,
    onSelectYear: () -> Int?,
    onSetSelectYear: suspend (Int?) -> Unit
) {
    SortFilterPlatformSheet(
        bottomSheetState = bottomSheetState,
        modifier = modifier,
        onIfDisplay = ifDisplay,
        onClose = onSetDisplay,
        dragHandle = null
    ) {

        val coroutineScope = rememberCoroutineScope()

        var year by remember {
            mutableIntStateOf(onSelectYear() ?: onYearSet().first())
        }

        XyRow {
            TextButton(onClick = {
                coroutineScope.launch {
                    hideSortFilterPlatformSheet(bottomSheetState)
                }.invokeOnCompletion {
                    onSetDisplay(false)
                }
            }) {
                Text(stringResource(XyStrings.cancel))
            }

            XyText(text = stringResource(Res.string.year_selection))

            TextButton(onClick = {
                coroutineScope.launch {
                    onSetSelectYear(year)
                    hideSortFilterPlatformSheet(bottomSheetState)
                }.invokeOnCompletion {
                    onSetDisplay(false)
                }
            }) {
                Text(stringResource(XyStrings.confirm))
            }
        }
        Picker(
            items = onYearSet(),
            backgroundColor = Color.Transparent,
            selectedItem = year,
            onValueChange = {
                year = it
            })
    }
}

/**
 * 年份范围筛选弹层。
 *
 * @param modifier 外层修饰符
 * @param bottomSheetState 弹层状态
 * @param ifDisplay 是否展示
 * @param onSetDisplay 设置是否展示
 * @param onYearSet 可选的年份集合
 * @param onSelectRangeYear 当前选中的年份范围
 * @param onSetSelectRangeYear 设置年份范围筛选
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YearRangeFilterComponent(
    modifier: Modifier = Modifier,
    // 保留隐藏、半展开、全展开三种停靠位置（默认三态，故只需指定初始值）
    bottomSheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden
    ),
    ifDisplay: () -> Boolean,
    onSetDisplay: (Boolean) -> Unit,
    onYearSet: () -> List<Set<Int>>,
    onSelectRangeYear: () -> List<Int>?,
    onSetSelectRangeYear: suspend (List<Int?>) -> Unit
) {

    var yearList by remember {
        mutableStateOf(onSelectRangeYear() ?: listOf(DateUtil.thisYear(), DateUtil.thisYear()))
    }

    val coroutineScope = rememberCoroutineScope()

    SortFilterPlatformSheet(
        bottomSheetState = bottomSheetState,
        modifier = modifier,
        onIfDisplay = ifDisplay,
        onClose = onSetDisplay,
        dragHandle = null
    ) {
        XyRow {
            TextButton(onClick = {
                coroutineScope.launch {
                    hideSortFilterPlatformSheet(bottomSheetState)
                }.invokeOnCompletion {
                    onSetDisplay(false)
                }
            }) {
                Text(stringResource(XyStrings.cancel))
            }
            XyText(text = stringResource(Res.string.year_selection))

            TextButton(onClick = {
                coroutineScope.launch {
                    onSetSelectRangeYear(yearList)
                    hideSortFilterPlatformSheet(bottomSheetState)
                }.invokeOnCompletion {
                    onSetDisplay(false)
                }

            }) {
                Text(stringResource(XyStrings.confirm))
            }
        }
        MultiPicker(
            items = onYearSet(),
            selectedItems = yearList,
            backgroundColor = Color.Transparent,
            onValueChange = {
                yearList = it
            })

    }
}
