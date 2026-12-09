package cn.xybbz.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.xybbz.ui.xy.LazyColumnNotComponent
import cn.xybbz.viewmodel.ManualPageState
import org.jetbrains.compose.resources.stringResource
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.loading
import xymusic.composeapp.generated.resources.reached_bottom

@Composable
fun ScreenLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    ifLoading: Boolean = false,
    // 手写分页页面传 false，由页面自己控制加载中/到底页脚
    showEndFooter: Boolean = true,
    items: LazyListScope.() -> Unit
) {
    LazyColumnNotComponent(
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        items = {
            items()
            if (showEndFooter) {
                item {
                    LazyLoadingAndStatus(
                        if (ifLoading) stringResource(Res.string.loading) else stringResource(Res.string.reached_bottom),
                        ifLoading = ifLoading
                    )
                }
            }
        })
}

/** 手写分页页脚：初始加载/加载更多显示加载中，空数据或到底显示“已经到底了”。 */
fun LazyListScope.manualPagingFooter(state: ManualPageState<*>) {
    if (state.initialLoading || state.loadingMore) {
        item(key = "manual_paging_loading") {
            LazyLoadingAndStatus(stringResource(Res.string.loading), true)
        }
    } else if (state.isEmpty || state.endReached) {
        item(key = "manual_paging_end") {
            LazyLoadingAndStatus(stringResource(Res.string.reached_bottom), false)
        }
    }
}
