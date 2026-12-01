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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import cn.xybbz.common.enums.AgreementType
import cn.xybbz.compositionLocal.LocalNavigator
import cn.xybbz.ui.components.TopAppBarComponent
import cn.xybbz.ui.components.TopAppBarTitle
import cn.xybbz.ui.theme.XyTheme
import cn.xybbz.ui.xy.XyColumnScreen
import cn.xybbz.ui.xy.XyIconTextButton
import cn.xybbz.viewmodel.AgreementViewModel
import com.mikepenz.markdown.m3.Markdown
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.agreement_load_failed
import xymusic.composeapp.generated.resources.arrow_back_24px
import xymusic.composeapp.generated.resources.legal_terms
import xymusic.composeapp.generated.resources.privacy_policy
import xymusic.composeapp.generated.resources.refresh_24px
import xymusic.composeapp.generated.resources.retry_button
import xymusic.composeapp.generated.resources.return_setting_screen
import xymusic.composeapp.generated.resources.service_agreement
import cn.xybbz.ui.xy.XyIconButton as IconButton

/**
 * 服务协议与隐私政策页面。
 *
 * 单一入口进入后，通过顶部标签在「服务协议」与「隐私政策」之间切换，
 * 内容按当前标签从仓库拉取的 Markdown 文件渲染。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgreementScreen(
    agreementViewModel: AgreementViewModel = koinViewModel<AgreementViewModel>(),
) {
    val navigator = LocalNavigator.current
    // 当前选中的文档类型，默认展示服务协议。
    var selectedType by remember { mutableStateOf(AgreementType.SERVICE_AGREEMENT) }

    // 切换标签或首次进入时，按当前类型加载对应文档内容。
    LaunchedEffect(selectedType) {
        agreementViewModel.load(selectedType)
    }

    // 标签项：类型与标题文案一一对应。
    val tabs = listOf(
        AgreementType.SERVICE_AGREEMENT to Res.string.service_agreement,
        AgreementType.PRIVACY_POLICY to Res.string.privacy_policy,
    )
    val selectedIndex = tabs.indexOfFirst { it.first == selectedType }.coerceAtLeast(0)

    XyColumnScreen {
        TopAppBarComponent(
            title = {
                TopAppBarTitle(title = stringResource(Res.string.legal_terms))
            },
            navigationIcon = {
                IconButton(
                    onClick = {
                        navigator.goBack()
                    },
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.arrow_back_24px),
                        contentDescription = stringResource(Res.string.return_setting_screen)
                    )
                }
            })

        // 页面内切换标签：服务协议 / 隐私政策。
        PrimaryTabRow(
            selectedTabIndex = selectedIndex,
            containerColor = MaterialTheme.colorScheme.background,
            divider = {},
        ) {
            tabs.forEachIndexed { index, (type, titleRes) ->
                Tab(
                    selected = selectedIndex == index,
                    onClick = { selectedType = type },
                    text = { Text(text = stringResource(titleRes)) },
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                // 加载中：居中展示进度指示器。
                agreementViewModel.loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                // 加载失败：展示错误文案与重试入口。
                agreementViewModel.failed -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = XyTheme.dimens.outerHorizontalPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(XyTheme.dimens.contentPadding),
                    ) {
                        Text(
                            text = stringResource(Res.string.agreement_load_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        XyIconTextButton(
                            onClick = { agreementViewModel.load(selectedType) },
                            text = stringResource(Res.string.retry_button),
                            icon = Res.drawable.refresh_24px,
                        )
                    }
                }
                // 加载成功：滚动展示 Markdown 内容。
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = XyTheme.dimens.outerHorizontalPadding,
                                vertical = XyTheme.dimens.outerVerticalPadding,
                            ),
                    ) {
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
