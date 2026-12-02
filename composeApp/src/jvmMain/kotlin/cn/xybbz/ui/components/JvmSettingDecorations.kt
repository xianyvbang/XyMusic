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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.XyText
import cn.xybbz.ui.xy.XyTextSub
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.chevron_right_24px

/**
 * 设置页提示块。
 *
 * @param text 提示内容。
 */
@Composable
internal fun JvmSettingNote(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = XyTheme.dimens.outerVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // 设计稿提示条使用左侧细强调线，不再使用整块提示卡片。
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .width(2.dp)
                .height(13.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(1.dp),
                )
        )
        XyTextSub(
            modifier = Modifier.weight(1f),
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 设置页统一图标容器。
 *
 * @param icon 图标资源。
 * @param size 外层容器尺寸。
 * @param selected 是否使用主色强调样式。
 * @param color 选中态强调色；为空时使用主题主色。
 * @param contentAlpha 图标整体内容透明度，用于禁用态。
 */
@Composable
internal fun JvmSettingIcon(
    icon: DrawableResource,
    size: Dp = JvmSettingIconSize,
    selected: Boolean = false,
    color: Color? = null,
    contentAlpha: Float = 1f,
) {
    // 统一计算强调色，设置页不传色值时仍然沿用 Material 主题主色。
    val accentColor = color ?: MaterialTheme.colorScheme.primary
    val iconShape = RoundedCornerShape(7.dp)

    Box(
        modifier = Modifier
            .size(size)
            .background(
                color = if (selected) {
                    accentColor.copy(alpha = 0.16f * contentAlpha)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f * contentAlpha)
                },
                shape = iconShape
            )
            .border(
                BorderStroke(
                    width = 1.dp,
                    color = if (selected) {
                        accentColor.copy(alpha = 0.30f * contentAlpha)
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f * contentAlpha)
                    }
                ),
                shape = iconShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(size * 0.52f),
            tint = if (selected) {
                accentColor.copy(alpha = contentAlpha)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
            }
        )
    }
}

/**
 * 设置行右侧的值标签。
 *
 * @param value 当前值文案。
 */
@Composable
internal fun JvmSettingValuePill(value: String) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
        )
    ) {
        XyText(
            modifier = Modifier
                .widthIn(max = 190.dp)
                .padding(horizontal = 8.dp, vertical = 3.dp),
            text = value,
            fontWeight = FontWeight.Normal,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 设置行右侧的进入箭头。
 */
@Composable
internal fun JvmSettingChevron() {
    Icon(
        painter = painterResource(Res.drawable.chevron_right_24px),
        contentDescription = null,
        modifier = Modifier.size(14.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * 设置行说明文本的样式类型。
 */
internal enum class JvmSettingRowDescriptionStyle {
    /** 普通说明文本，单行展示。 */
    Normal,

    /** 路径说明文本，允许两行展示以保留更多路径信息。 */
    Path,
}
