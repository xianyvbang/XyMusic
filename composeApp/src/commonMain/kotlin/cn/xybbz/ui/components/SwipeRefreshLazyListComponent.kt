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

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonDefaults.textButtonColors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.LazyColumnNotComponent
import cn.xybbz.ui.xy.XyTextSubSmall
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.icon_error
import xymusic.composeapp.generated.resources.request_failed_check_network
import xymusic.composeapp.generated.resources.retry
import xymusic.composeapp.generated.resources.retry_button

/**
 * 下拉加载封装
 *
 * implementation "com.google.accompanist:accompanist-swiperefresh:xxx"
 * */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : Any> SwipeRefreshListComponent(
    modifier: Modifier = Modifier,
    lazyState: LazyListState = rememberLazyListState(),
    collectAsLazyPagingItems: LazyPagingItems<T>?,
    lazyColumBottom: (LazyListScope.(PagingUiState, Boolean) -> Unit)? = { pagingUiState, bottomLoadingVisible ->
        lazyColumBottomComponent(
            pagingUiState = pagingUiState,
            bottomLoadingVisible = bottomLoadingVisible,
        ) { collectAsLazyPagingItems }
    },
    bottomItem: (LazyListScope.() -> Unit)? = {
        item {
            Spacer(modifier = Modifier.height(XyTheme.dimens.snackBarPlayerHeight))
        }
    },
    listContent: LazyListScope.(LazyPagingItems<T>) -> Unit,
) {
    val pagingUiState = collectAsLazyPagingItems.toPagingUiState(treatNullAsInitialLoading = true)
    // 加载页脚延迟展示，避免数据加载过快时闪烁
    val bottomLoadingVisible = rememberDelayedBottomLoading(pagingUiState.shouldShowBottomLoading)
    val state = rememberPullToRefreshState()

    PullToRefreshBox(
        state = state,
        isRefreshing = pagingUiState.shouldShowPullRefreshIndicator,
        onRefresh = {
            collectAsLazyPagingItems?.refresh()
        }
    ) {
        LazyColumnNotComponent(modifier = modifier, state = lazyState, bottomItem = bottomItem) {
            collectAsLazyPagingItems?.let {
                listContent(collectAsLazyPagingItems)

            }

            lazyColumBottom?.invoke(
                this,
                pagingUiState,
                bottomLoadingVisible
            )
        }
    }
}


/**
 * 列表封装
 *
 * */
@Composable
fun <T : Any> LazyListComponent(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    collectAsLazyPagingItems: LazyPagingItems<T>?,
    listContent: LazyListScope.(LazyPagingItems<T>) -> Unit,
) {
    val pagingUiState = collectAsLazyPagingItems.toPagingUiState(treatNullAsInitialLoading = true)
    // 加载页脚延迟展示，避免数据加载过快时闪烁
    val bottomLoadingVisible = rememberDelayedBottomLoading(pagingUiState.shouldShowBottomLoading)

    LazyColumnNotComponent(modifier = modifier, state = state) {
        collectAsLazyPagingItems?.let {
            listContent(collectAsLazyPagingItems)
        }
        lazyColumBottomComponent(
            pagingUiState = pagingUiState,
            bottomLoadingVisible = bottomLoadingVisible,
        ) { collectAsLazyPagingItems }
    }
}

/**
 * lazyColum底部组件集合
 */
fun <T : Any> LazyListScope.lazyColumBottomComponent(
    retry: (() -> Unit)? = null,
    pagingUiState: PagingUiState,
    bottomLoadingVisible: Boolean,
    onHomeMusicPagingItems: () -> LazyPagingItems<T>?
) {

    // 已确定的状态立即展示；加载状态只有在延迟时间到达后才展示。
    // 有数据但未到末页、以及首帧空档都不会创建页脚 item。
    if (pagingUiState.hasSettledBottomStatus || bottomLoadingVisible) {
        item {
            LazyLoadingAndStatus(
                text = stringResource(pagingUiState.bottomText),
                ifLoading = bottomLoadingVisible
            )
        }
    }

    when {
        pagingUiState.appendError -> {
            //加载更多异常
            item(key = 8888) {
                ErrorMoreRetryItem {
                    if (retry == null)
                        onHomeMusicPagingItems()?.retry()
                    else
                        retry.invoke()
                }
            }

        }

        pagingUiState.refreshError -> {
            item(key = 7777) {
                if (!pagingUiState.hasData) {
                    //刷新的时候，如果itemCount小于0，第一次加载异常

                    ErrorContent {
                        onHomeMusicPagingItems()?.retry()
                    }
                } else {
                    ErrorMoreRetryItem {
                        onHomeMusicPagingItems()?.retry()
                    }
                }
            }
        }
    }
}

/**
 * 底部加载更多失败处理
 * */
@Composable
fun ErrorMoreRetryItem(
    onErrorText: () -> StringResource = { Res.string.retry },
    retry: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(
            onClick = { retry() },
            modifier = Modifier
                .padding(20.dp)
//                .width(80.dp)
                .height(30.dp),
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(3.dp),
            colors = textButtonColors(containerColor = Color.Gray),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 2.dp,
                pressedElevation = 4.dp,
            ),
        ) {
            Text(text = stringResource(onErrorText()), color = Color.White)
        }
    }
}

/**
 * 页面加载失败处理
 * */
@Composable
fun ErrorContent(retry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 100.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            modifier = Modifier.padding(top = 80.dp),
            painter = painterResource(Res.drawable.icon_error),
            contentDescription = null
        )
        Text(
            text = stringResource(Res.string.request_failed_check_network),
            modifier = Modifier.padding(8.dp)
        )
        TextButton(
            onClick = { retry() },
            modifier = Modifier
                .padding(20.dp)
                .width(80.dp)
                .height(30.dp),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(5.dp),
            colors = textButtonColors(containerColor = Color.Gray),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 2.dp,
                pressedElevation = 4.dp,
            )
        ) { Text(text = stringResource(Res.string.retry_button), color = Color.White) }
    }
}

/** 底部加载页脚延迟展示时长，避免数据加载过快时页脚一闪而过。 */
private const val BottomLoadingFooterDelayMillis = 150L

/**
 * 延迟展示加载状态。
 *
 * 只有 [isLoading] 持续为 true 超过 [delayMillis] 才返回 true；
 * 加载很快结束时不会产生任何可见页脚。
 */
@Composable
internal fun rememberDelayedBottomLoading(
    isLoading: Boolean,
    delayMillis: Long = BottomLoadingFooterDelayMillis,
): Boolean {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading) {
        if (isLoading) {
            delay(delayMillis)
            visible = true
        } else {
            visible = false
        }
    }
    return visible
}

@Composable
fun LazyLoadingAndStatus(text: String, ifLoading: Boolean) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp),
        contentAlignment = Alignment.Center
    ) {
        val lineWidth = this.maxWidth / 4
        LazyLoadingAndStatusInfo(text = text, lineWidth = lineWidth, ifLoading = ifLoading)
    }
}

@Composable
fun LazyLoadingAndStatusInfo(text: String, lineWidth: Dp, ifLoading: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        HorizontalDivider(modifier = Modifier.width(lineWidth))
        Spacer(modifier = Modifier.width(XyTheme.dimens.corner))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (ifLoading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(24.dp),
                    color = Color.Gray,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(XyTheme.dimens.corner))
            }
            XyTextSubSmall(text = text)
        }
        Spacer(modifier = Modifier.width(XyTheme.dimens.corner))
        HorizontalDivider(modifier = Modifier.width(lineWidth))
    }
}
