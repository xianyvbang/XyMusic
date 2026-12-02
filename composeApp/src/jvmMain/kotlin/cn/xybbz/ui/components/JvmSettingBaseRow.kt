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
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xybbz.ui.ext.jvmHoverDebounceClickable
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.XyText
import cn.xybbz.ui.xy.XyTextSub
import org.jetbrains.compose.resources.DrawableResource

/**
 * 设置行基础布局。
 *
 * @param icon 行首图标资源。
 * @param title 设置项标题。
 * @param description 设置项说明。
 * @param descriptionStyle 说明文本样式。
 * @param descriptionMaxLines 说明文本最大行数，默认不限制，超长说明换行完整展示。
 * @param descriptionOverflow 说明文本超出时的处理方式，默认完整换行展示而非省略。
 * @param enabled 是否启用点击和正常内容透明度。
 * @param minHeight 行最小高度。
 * @param horizontalPadding 行横向内边距。
 * @param verticalPadding 行纵向内边距。
 * @param iconSelected 是否使用强调色图标样式。
 * @param iconColor 图标强调色；为空时使用默认主色。
 * @param contentAlpha 内容透明度，禁用态默认降低透明度。
 * @param onClick 可选整行点击事件。
 * @param trailing 行尾控件内容。
 */
@Composable
internal fun JvmSettingBaseRow(
    icon: DrawableResource,
    title: String,
    description: String,
    descriptionStyle: JvmSettingRowDescriptionStyle = JvmSettingRowDescriptionStyle.Normal,
    // 说明文案默认不限制行数并完整换行展示，避免超长描述被省略号截断。
    descriptionMaxLines: Int = Int.MAX_VALUE,
    descriptionOverflow: TextOverflow = TextOverflow.Visible,
    enabled: Boolean = true,
    minHeight: Dp = XyTheme.dimens.itemHeight,
    horizontalPadding: Dp = XyTheme.dimens.contentPadding,
    verticalPadding: Dp = XyTheme.dimens.outerVerticalPadding,
    iconSelected: Boolean = false,
    iconColor: Color? = null,
    contentAlpha: Float = if (enabled) 1f else 0.48f,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    // 行悬停状态用于绘制设计稿里的浅色背景与左侧强调条。
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val rowHovered = enabled && hovered
    // 分组内横向排列时由分组统一下发固定宽度，未下发时保持整行铺满。
    val itemWidth = LocalJvmSettingItemWidth.current
    // 可点击且启用的行才附加点击交互，禁用行保持占位尺寸不变。
    val clickableModifier = if (enabled && onClick != null) {
        // 悬停时显示小手光标，无波纹背景。
        Modifier.jvmHoverDebounceClickable(
            interactionSource = interactionSource,
            enabled = enabled,
            indication = null,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .then(
                if (itemWidth == null) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.width(itemWidth)
                }
            )
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (rowHovered) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                } else {
                    Color.Transparent
                }
            )
            .hoverable(interactionSource)
            .then(clickableModifier)
    ) {
        if (rowHovered) {
            // 悬停时左侧出现强调条，对齐设计稿的设置行反馈。
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(JvmSettingRowMarkerWidth)
                    .height(JvmSettingRowMarkerHeight)
                    .background(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(JvmSettingRowMarkerWidth),
                    )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .padding(
                    horizontal = horizontalPadding,
                    vertical = verticalPadding
                ),
            horizontalArrangement = Arrangement.spacedBy(XyTheme.dimens.contentPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(XyTheme.dimens.contentPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JvmSettingIcon(
                    icon = icon,
                    selected = iconSelected,
                    color = iconColor,
                    contentAlpha = contentAlpha,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    XyText(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    XyTextSub(
                        text = description,
                        style = if (descriptionStyle == JvmSettingRowDescriptionStyle.Path) {
                            MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Normal,
                                lineHeight = 16.sp,
                            )
                        } else {
                            MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Normal,
                                lineHeight = 16.sp,
                            )
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                        maxLines = descriptionMaxLines,
                        overflow = descriptionOverflow
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                trailing()
            }
        }
    }
}
