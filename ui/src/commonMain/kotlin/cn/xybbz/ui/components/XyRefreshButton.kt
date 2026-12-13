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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.xybbz.ui.resources.XyIcons
import cn.xybbz.ui.resources.XyStrings
import cn.xybbz.ui.xy.XyIconTextButton
import org.jetbrains.compose.resources.stringResource

/** 刷新按钮高度，与页头标题行对齐，避免按钮把页头撑高。 */
private val XyRefreshButtonHeight = 32.dp

/** 刷新按钮左右内边距，保持与页头文字按钮一致的横向留白。 */
private val XyRefreshButtonHorizontalPadding = 8.dp

/** 刷新中图标旋转一圈的时长。 */
private const val XyRefreshButtonRotationMillis = 900

/**
 * 通用刷新按钮。
 *
 * 采用桌面首页刷新按钮的「图标 + 文字」样式：透明底色配合悬停微亮，
 * 与页头其他文字按钮保持同一视觉层级；刷新过程中图标匀速旋转并置为禁用态，
 * 既提供加载中的视觉反馈，也避免重复触发刷新。
 *
 * @param modifier 外层修饰符。
 * @param isRefreshing 是否正在刷新，刷新过程中图标旋转且按钮不可点击。
 * @param onClick 点击刷新回调。
 */
@Composable
fun XyRefreshButton(
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    onClick: () -> Unit,
) {
    // 仅刷新时启动无限旋转动画，结束后回到 0 度并停止帧刷新
    val iconRotation = if (isRefreshing) {
        val infiniteTransition = rememberInfiniteTransition(label = "XyRefreshButton")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = XyRefreshButtonRotationMillis,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "XyRefreshButtonIconRotation",
        ).value
    } else {
        0f
    }

    XyIconTextButton(
        // 与页头标题行高度对齐，避免按钮把标题行撑高
        modifier = modifier.height(XyRefreshButtonHeight),
        onClick = onClick,
        text = stringResource(XyStrings.refresh),
        icon = XyIcons.refresh,
        iconModifier = Modifier.rotate(iconRotation),
        enabled = !isRefreshing,
        color = MaterialTheme.colorScheme.onSurface,
        // 透明底色配合悬停微亮，与页头其他文字按钮保持同一视觉层级
        backgroundColor = Color.Transparent,
        paddingValues = PaddingValues(
            horizontal = XyRefreshButtonHorizontalPadding,
            vertical = 0.dp,
        ),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
    )
}
