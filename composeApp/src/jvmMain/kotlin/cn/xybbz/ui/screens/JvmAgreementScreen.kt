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

package cn.xybbz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.xybbz.common.enums.AgreementType
import cn.xybbz.ui.components.JvmPageHeader
import cn.xybbz.ui.components.JvmSettingLazyColumn
import cn.xybbz.ui.components.JvmSettingPageContentPadding
import cn.xybbz.ui.components.JvmSettingPageHeaderPadding
import cn.xybbz.ui.components.JvmSettingTabBar
import cn.xybbz.ui.components.JvmSettingTabItem
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.XyColumnScreen
import cn.xybbz.ui.xy.XyIconTextButton
import cn.xybbz.ui.xy.XyTextSub
import cn.xybbz.viewmodel.AgreementViewModel
import com.mikepenz.markdown.m3.Markdown
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.agreement_load_failed
import xymusic.composeapp.generated.resources.legal_terms
import xymusic.composeapp.generated.resources.privacy_policy
import xymusic.composeapp.generated.resources.refresh_24px
import xymusic.composeapp.generated.resources.retry_button
import xymusic.composeapp.generated.resources.service_agreement

/** 加载中/失败状态占位区域的最小高度，避免状态内容过于贴顶。 */
private val JvmAgreementStatusMinHeight = 240.dp

/**
 * JVM 桌面端服务协议与隐私政策页面。
 *
 * 复用桌面端设置类页面的排版：固定标题与下划线标签栏、内容区独立滚动，
 * 通过页面内的标签在「服务协议」与「隐私政策」之间切换。
 *
 * @param agreementViewModel 协议内容 ViewModel。
 */
@Composable
fun JvmAgreementScreen(
    agreementViewModel: AgreementViewModel = koinViewModel<AgreementViewModel>(),
) {
    // 当前选中的文档类型，默认展示服务协议。
    var selectedType by remember { mutableStateOf(AgreementType.SERVICE_AGREEMENT) }
    val lazyState = rememberLazyListState()

    // 切换标签时回到内容顶部并加载对应文档。
    LaunchedEffect(selectedType) {
        lazyState.scrollToItem(0)
        agreementViewModel.load(selectedType)
    }

    // 标签项与页面内文档类型一一对应。
    val tabs = listOf(
        JvmSettingTabItem(
            key = AgreementType.SERVICE_AGREEMENT.name,
            title = stringResource(Res.string.service_agreement),
        ),
        JvmSettingTabItem(
            key = AgreementType.PRIVACY_POLICY.name,
            title = stringResource(Res.string.privacy_policy),
        ),
    )
    val selectedIndex = if (selectedType == AgreementType.SERVICE_AGREEMENT) 0 else 1
    val pageTitle = stringResource(Res.string.legal_terms)

    XyColumnScreen {
        Column(modifier = Modifier.fillMaxSize()) {
            // 固定头部：标题与标签栏不随内容滚动，与 JVM 设置页保持一致。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(JvmSettingPageHeaderPadding),
                verticalArrangement = Arrangement.spacedBy(XyTheme.dimens.outerVerticalPadding * 2),
            ) {
                JvmPageHeader(title = pageTitle)

                JvmSettingTabBar(
                    tabs = tabs,
                    selectedIndex = selectedIndex,
                    onSelected = { index ->
                        selectedType = if (index == 0) {
                            AgreementType.SERVICE_AGREEMENT
                        } else {
                            AgreementType.PRIVACY_POLICY
                        }
                    },
                )
            }

            // 内容区独立滚动，复用桌面端设置页的滚动列表与统一内边距。
            JvmSettingLazyColumn(
                lazyState = lazyState,
                modifier = Modifier.weight(1f),
                contentPadding = JvmSettingPageContentPadding,
            ) {
                item(key = selectedType.name) {
                    when {
                        // 加载中：居中展示进度指示器。
                        agreementViewModel.loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = JvmAgreementStatusMinHeight),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                        // 加载失败：展示错误文案与重试入口。
                        agreementViewModel.failed -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = JvmAgreementStatusMinHeight),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                XyTextSub(
                                    text = stringResource(Res.string.agreement_load_failed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                XyIconTextButton(
                                    modifier = Modifier.padding(top = XyTheme.dimens.contentPadding),
                                    onClick = { agreementViewModel.load(selectedType) },
                                    text = stringResource(Res.string.retry_button),
                                    icon = Res.drawable.refresh_24px,
                                )
                            }
                        }
                        // 加载成功：渲染 Markdown 文档内容。
                        else -> {
                            Markdown(
                                content = agreementViewModel.content,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
