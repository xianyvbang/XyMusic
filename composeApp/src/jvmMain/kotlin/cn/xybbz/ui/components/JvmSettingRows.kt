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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xybbz.common.enums.toResStringInt
import cn.xybbz.localdata.enums.ThemeTypeEnum
import cn.xybbz.ui.ext.jvmHoverDebounceClickable
import cn.xybbz.ui.resources.XyIcons
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.windows.DesktopTooltipBox
import cn.xybbz.ui.xy.XySwitch
import cn.xybbz.ui.xy.XyText
import cn.xybbz.ui.xy.XyTextSub
import cn.xybbz.ui.xy.rememberXyTextHoverColor
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import xymusic.composeapp.generated.resources.*

/**
 * 带开关的设置行。
 *
 * @param icon 行首图标资源。
 * @param title 设置项标题。
 * @param description 设置项说明。
 * @param checked 当前开关状态。
 * @param onCheckedChange 状态变化回调。
 */
@Composable
internal fun JvmSettingSwitchRow(
    icon: DrawableResource,
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    JvmSettingBaseRow(
        icon = icon,
        title = title,
        description = description,
        enabled = enabled,
        // 开启状态的行首图标同步使用强调色，和设计稿的开关行保持一致。
        iconSelected = checked,
        onClick = {
            if (enabled) {
                onCheckedChange(!checked)
            }
        },
        trailing = {
            // 复用通用 ui 模块的跨端紧凑开关
            XySwitch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = {
                    if (enabled) {
                        onCheckedChange(it)
                    }
                }
            )
        }
    )
}

/**
 * 跳转型设置行。
 *
 * @param icon 行首图标资源。
 * @param title 设置项标题。
 * @param description 设置项说明。
 * @param value 行尾展示的当前值。
 * @param onClick 点击跳转回调。
 */
@Composable
internal fun JvmSettingNavigationRow(
    icon: DrawableResource,
    title: String,
    description: String,
    value: String,
    onClick: () -> Unit,
) {
    JvmSettingBaseRow(
        icon = icon,
        title = title,
        description = description,
        onClick = onClick,
        trailing = {
            JvmSettingValuePill(value = value)
            JvmSettingChevron()
        }
    )
}

/**
 * 单选列表选项行。
 *
 * 参考设置页设计稿的音质档位样式：左侧圆形单选标记，中间标题与说明，
 * 右侧可选标签用于标注码率或格式，整行可点击并带悬停底色反馈。
 *
 * @param title 选项主标题。
 * @param description 选项说明文案。
 * @param selected 是否为当前选中项。
 * @param tag 右侧标签文案；为空或空白时不展示。
 * @param enabled 是否允许点击，禁用时降低整体透明度并移除点击反馈。
 * @param onClick 点击该选项时触发。
 */
@Composable
internal fun JvmSettingPickRow(
    title: String,
    description: String,
    selected: Boolean,
    tag: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    // 禁用项不展示悬停底色，避免与可点击项混淆。
    val rowHovered = enabled && hovered
    // 禁用时整体降低内容透明度，与开关类设置项保持一致的禁用观感。
    val contentAlpha = if (enabled) 1f else 0.48f
    // 分组内横向排列时由分组统一下发固定宽度，与开关类设置项一样支持一行三个。
    val itemWidth = LocalJvmSettingItemWidth.current

    Row(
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
            .jvmHoverDebounceClickable(
                interactionSource = interactionSource,
                enabled = enabled,
                role = Role.RadioButton,
                // 禁用项不挂点击回调，避免发出无效的语言切换请求。
                onClick = if (enabled) onClick else null,
            )
            // 与其他设置项保持一致的行高，保证同一分组内各行高度统一。
            .heightIn(min = XyTheme.dimens.itemHeight)
            .padding(
                horizontal = XyTheme.dimens.contentPadding,
                vertical = XyTheme.dimens.outerVerticalPadding,
            ),
        horizontalArrangement = Arrangement.spacedBy(XyTheme.dimens.contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 单选标记复用 Material3 RadioButton，整行已承担点击，这里不再重复响应点击；
        // 固定 20dp 尺寸，避免默认 48dp 最小交互区域把行高撑高。
        RadioButton(
            modifier = Modifier.size(20.dp),
            selected = selected,
            enabled = enabled,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
            ),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                // 说明文案完整换行展示，超长时不再省略，与通用设置行保持一致。
                maxLines = Int.MAX_VALUE,
                overflow = TextOverflow.Visible
            )
        }
        if (!tag.isNullOrBlank()) {
            JvmSettingPickTag(text = tag)
        }
    }
}

/**
 * 单选列表右侧标签，用等宽字体和细边框区分格式、推荐等附加信息。
 *
 * @param text 标签文案。
 */
@Composable
private fun JvmSettingPickTag(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .border(
                BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                RoundedCornerShape(4.dp)
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        XyTextSub(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                letterSpacing = 1.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/**
 * 路径展示设置行。
 *
 * 路径固定单行展示，超出设置项宽度时省略；鼠标悬停时弹出提示气泡展示完整路径。
 *
 * @param icon 行首图标资源。
 * @param title 设置项标题。
 * @param path 当前路径内容，空值时展示占位文案。
 * @param onClick 点击复制路径的回调。
 */
@Composable
internal fun JvmSettingPathRow(
    icon: DrawableResource,
    title: String,
    path: String,
    onClick: () -> Unit,
) {
    // 复用同一份行内容，空路径时无需附加悬停提示。
    val row: @Composable () -> Unit = {
        JvmSettingBaseRow(
            icon = icon,
            title = title,
            description = path.ifBlank { stringResource(Res.string.jvm_setting_components_text_01) },
            descriptionStyle = JvmSettingRowDescriptionStyle.Path,
            descriptionMaxLines = 1,
            onClick = onClick,
            trailing = {
                JvmSettingValuePill(value = stringResource(Res.string.jvm_setting_components_text_02))
            }
        )
    }
    if (path.isBlank()) {
        row()
    } else {
        DesktopTooltipBox(tooltip = path) { row() }
    }
}

/**
 * 下载并发数量选择行。
 *
 * @param selected 当前选择的并发数量。
 * @param onSelected 选择新并发数量时触发。
 */
@Composable
internal fun JvmSettingDownloadRow(
    selected: Int,
    onSelected: (Int) -> Unit,
) {
    JvmSettingBaseRow(
        icon = XyIcons.download,
        title = stringResource(Res.string.download_max_list),
        description = stringResource(Res.string.jvm_setting_components_text_03),
        trailing = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .border(
                        BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
                        RoundedCornerShape(6.dp)
                    )
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(1, 3, 5).forEach { count ->
                    JvmSettingDownloadSegment(
                        value = count,
                        selected = selected == count,
                        onClick = {
                            // 重复点击当前项不写入设置，减少无意义的数据更新。
                            if (selected != count) {
                                onSelected(count)
                            }
                        }
                    )
                }
            }
        }
    )
}

/**
 * 下载并发数量的单个分段按钮。
 *
 * @param value 分段代表的并发数量。
 * @param selected 是否为当前选中项。
 * @param onClick 点击该分段时触发。
 */
@Composable
private fun JvmSettingDownloadSegment(
    value: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)
    val interactionSource = remember { MutableInteractionSource() }
    // 未选中分段悬停时文字切换为主题色，选中态保持反色文字
    val textColorState = rememberXyTextHoverColor(
        interactionSource = interactionSource,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Box(
        modifier = Modifier
            .height(26.dp)
            .widthIn(min = 38.dp)
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                }
            )
            // 悬停时显示小手光标，无波纹背景。
            .jvmHoverDebounceClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        XyText(
            text = value.toString(),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
            ),
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                textColorState.color
            }
        )
    }
}

/**
 * 主题外观模式选择行。
 *
 * 左侧展示外观模式标题与当前模式说明，右侧用分段控件直接切换主题模式；
 * 选中段填充主题主色，未选中段保持透明，颜色完全跟随 MaterialTheme 不引入额外色值。
 *
 * @param selected 当前已保存的主题模式，用于标记选中段。
 * @param onSelected 用户切换主题模式时的回调，设置写入由调用方负责。
 */
@Composable
internal fun JvmSettingThemeRow(
    selected: ThemeTypeEnum,
    onSelected: (ThemeTypeEnum) -> Unit,
) {
    // 分段顺序与设计稿保持一致：跟随系统、浅色、深色。
    val options = listOf(ThemeTypeEnum.SYSTEM, ThemeTypeEnum.LIGHT, ThemeTypeEnum.DARK)
    JvmSettingBaseRow(
        icon = Res.drawable.settings_24px,
        title = stringResource(Res.string.jvm_setting_components_text_04),
        description = selected.themeModeDescription(),
        trailing = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .border(
                        BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
                        RoundedCornerShape(6.dp)
                    )
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEach { theme ->
                    JvmSettingThemeSegment(
                        label = stringResource(theme.toResStringInt()),
                        selected = selected == theme,
                        onClick = {
                            // 重复点击当前模式不写入设置，减少无意义的数据更新。
                            if (selected != theme) {
                                onSelected(theme)
                            }
                        },
                    )
                }
            }
        }
    )
}

/**
 * 主题外观模式的单个分段按钮。
 *
 * @param label 分段展示的主题名称。
 * @param selected 是否为当前选中段。
 * @param onClick 点击该分段时触发。
 */
@Composable
private fun JvmSettingThemeSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)
    val interactionSource = remember { MutableInteractionSource() }
    // 未选中分段悬停时文字切换为主题色，选中态保持反色文字
    val textColorState = rememberXyTextHoverColor(
        interactionSource = interactionSource,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Box(
        modifier = Modifier
            .height(26.dp)
            .widthIn(min = 40.dp)
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                }
            )
            // 悬停时显示小手光标，无波纹背景。
            .jvmHoverDebounceClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            // 分段横向内边距收紧，保证三个分段能放进设置页的单列设置项宽度。
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        XyText(
            text = label,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                textColorState.color
            }
        )
    }
}

/**
 * 主题模式对应的说明文案，沿用界面设置页原有的主题描述。
 */
@Composable
private fun ThemeTypeEnum.themeModeDescription(): String {
    return when (this) {
        ThemeTypeEnum.SYSTEM -> stringResource(Res.string.jvm_interface_setting_screen_text_10)
        ThemeTypeEnum.LIGHT -> stringResource(Res.string.jvm_interface_setting_screen_text_14)
        ThemeTypeEnum.DARK -> stringResource(Res.string.jvm_interface_setting_screen_text_13)
    }
}
