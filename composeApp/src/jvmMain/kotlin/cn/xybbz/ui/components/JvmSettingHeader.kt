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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.XyTextLarge
import cn.xybbz.ui.xy.XyTextSub

/** 页面头部大标题字号，对应设计稿顶部大标题。 */
private val JvmPageHeaderTitleSize = 32.sp

/** 页面头部大标题行高。 */
private val JvmPageHeaderTitleLineHeight = 36.sp

/** 页面头部大标题字距。 */
private val JvmPageHeaderTitleLetterSpacing = (-1.1).sp

/** 标题与右侧读数区域之间的间距。 */
private val JvmPageHeaderGap = 16.dp

/** 右侧单行读数文案字号。 */
private val JvmPageHeaderMetaSize = 10.5.sp

/**
 * JVM 页面统一头部。
 *
 * 排版对齐设计稿：左侧是加粗大标题，右侧是页面读数区域。
 * 读数区域既可以传 [meta] 展示单行等宽文案，也可以通过 [trailing] 传入自定义内容
 * （例如连接管理页的多个读数单元格）。
 *
 * @param title 页面标题。
 * @param modifier 外层修饰符。
 * @param meta 标题右侧的等宽单行读数文案，与 [trailing] 二选一。
 * @param trailing 标题右侧的自定义读数区域，优先级高于 [meta]。
 * @param trailingMaxHeight 右侧区域的限高；传入后右侧内容高度不会撑高标题行。
 */
@Composable
internal fun JvmPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    meta: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    trailingMaxHeight: Dp? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(JvmPageHeaderGap),
        verticalAlignment = Alignment.Bottom,
    ) {
        XyTextLarge(
            modifier = Modifier.weight(1f),
            text = title,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = JvmPageHeaderTitleSize,
                lineHeight = JvmPageHeaderTitleLineHeight,
                letterSpacing = JvmPageHeaderTitleLetterSpacing,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        when {
            // 自定义读数区域优先，便于不同页面自由组合读数单元格。
            trailing != null -> {
                if (trailingMaxHeight != null) {
                    // 限高后右侧内容与标题底部对齐，标题行的顶部位置不受按钮高度影响
                    Row(
                        modifier = Modifier.height(trailingMaxHeight),
                        verticalAlignment = Alignment.Bottom,
                        content = trailing,
                    )
                } else {
                    trailing()
                }
            }

            meta != null -> XyTextSub(
                text = meta,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = JvmPageHeaderMetaSize,
                    letterSpacing = 0.9.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/**
 * 一级内容页面页头的统一内边距。
 *
 * 在设置类页头内边距的基础上补充底部间距，
 * 避免大标题与紧随其后的表格表头/网格内容贴在一起。
 */
internal val JvmPageTitleBarPadding: PaddingValues
    @Composable get() = PaddingValues(
        start = XyTheme.dimens.outerHorizontalPadding,
        end = XyTheme.dimens.outerHorizontalPadding,
        top = XyTheme.dimens.outerVerticalPadding * 2,
        bottom = XyTheme.dimens.outerVerticalPadding * 2,
    )

/**
 * JVM 一级内容页面的统一页头。
 *
 * 复用设置页与连接管理页的 [JvmPageHeader]，并套用设置类页面的页头内边距，
 * 让首页、音乐、专辑、艺术家、收藏、流派、本地和下载等页面的大标题字号、字重、左右边距与顶部间距保持一致。
 *
 * @param title 页面标题。
 * @param modifier 外层修饰符。
 * @param paddingValues 页头内边距，默认与一级内容页面一致（含底部间距）。
 * @param trailing 标题右侧的自定义操作区域，例如排序、筛选与收藏按钮。
 */
@Composable
internal fun JvmPageTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = JvmPageTitleBarPadding,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    // 标题行高固定为大标题行高，右侧操作区高度不超过该行高。
    // 否则 48dp 的图标按钮会把整行撑高，标题随之下移，各页面标题的顶部间距就会不一致。
    val titleRowHeight = with(LocalDensity.current) { JvmPageHeaderTitleLineHeight.toDp() }
    JvmPageHeader(
        title = title,
        modifier = modifier.padding(paddingValues),
        trailing = trailing,
        trailingMaxHeight = titleRowHeight,
    )
}
