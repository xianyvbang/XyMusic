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

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import cn.xybbz.common.utils.MessageUtils
import cn.xybbz.compositionLocal.LocalNavigator
import cn.xybbz.config.update.supportsSelfUpdate
import cn.xybbz.router.Agreement
import cn.xybbz.ui.components.SettingItemComponent
import cn.xybbz.ui.components.TopAppBarComponent
import cn.xybbz.ui.components.TopAppBarTitle
import cn.xybbz.ui.components.rememberAppUpdateDialog
import cn.xybbz.ui.components.show
import cn.xybbz.ui.xy.LazyColumnNotComponent
import cn.xybbz.ui.xy.XyColumnScreen
import cn.xybbz.ui.xy.XyRow
import cn.xybbz.ui.xy.XyText
import cn.xybbz.viewmodel.AboutViewModel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.about
import xymusic.composeapp.generated.resources.app_icon_info
import xymusic.composeapp.generated.resources.app_name
import xymusic.composeapp.generated.resources.arrow_back_24px
import xymusic.composeapp.generated.resources.check_updates
import xymusic.composeapp.generated.resources.current_version
import xymusic.composeapp.generated.resources.function_not_implemented
import xymusic.composeapp.generated.resources.latest_version
import xymusic.composeapp.generated.resources.legal_terms
import xymusic.composeapp.generated.resources.logo_new
import xymusic.composeapp.generated.resources.new_version_detected
import xymusic.composeapp.generated.resources.no_official_website_yet
import xymusic.composeapp.generated.resources.official_website
import xymusic.composeapp.generated.resources.problem_feedback
import xymusic.composeapp.generated.resources.return_setting_screen
import cn.xybbz.ui.xy.XyIconButton as IconButton


@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun AboutScreen(
    aboutViewModel: AboutViewModel = koinViewModel<AboutViewModel>()
) {
    val navigator = LocalNavigator.current

    // 更新弹窗对象，下载进度与安装状态由 ViewModel 驱动。
    val updateDialog = rememberAppUpdateDialog(aboutViewModel)
    // 进入关于页时刷新一次平台版本，避免展示上一次进入时的旧值。
    LaunchedEffect(Unit) {
        aboutViewModel.getPlatformInfo()
    }

    val functionNotImplemented = stringResource(Res.string.function_not_implemented)
    val noOfficialWebsiteYet = stringResource(Res.string.no_official_website_yet)
    val logoSize = with(LocalDensity.current) { 128.sp.toDp() }

    XyColumnScreen(
        modifier = Modifier
    ) {
        TopAppBarComponent(
            title = {
                TopAppBarTitle(
                    title = stringResource(Res.string.about)
                )
            }, navigationIcon = {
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

        LazyColumnNotComponent(
            contentPadding = PaddingValues()
        ) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        modifier = Modifier.size(logoSize),
                        painter = painterResource(Res.drawable.logo_new),
                        contentScale = ContentScale.Fit,
                        contentDescription = stringResource(Res.string.app_icon_info)
                    )
                }
            }
            item {
                XyRow(
                    modifier = Modifier,
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XyText(text = stringResource(Res.string.app_name))
                }

            }
            item {
                SettingItemComponent(
                    title = stringResource(Res.string.current_version),
                    info = aboutViewModel.versionInfo
                ) {

                }

            }
            if (supportsSelfUpdate) {
                // 仅支持应用内自更新的平台展示检查更新入口，iOS 保持隐藏。
                item {
                    SettingItemComponent(
                        title = stringResource(Res.string.check_updates),
                        info = if (aboutViewModel.ifMaxVersion) {
                            stringResource(Res.string.latest_version)
                        } else {
                            stringResource(
                                Res.string.new_version_detected,
                                aboutViewModel.latestVersion
                            )
                        },
                        ifOpenBadge = !aboutViewModel.ifMaxVersion
                    ) {
                        aboutViewModel.checkUpdate { hasUpdate ->
                            if (hasUpdate) {
                                updateDialog.show()
                            }
                        }
                    }
                }
            }
            item {
                SettingItemComponent(title = stringResource(Res.string.problem_feedback)) {
                    MessageUtils.sendPopTip(functionNotImplemented)
                }
            }

            item {
                SettingItemComponent(title = stringResource(Res.string.official_website)) {
                    MessageUtils.sendPopTip(noOfficialWebsiteYet)
                }
            }

            item {
                // 服务协议与隐私政策统一入口，进入后由页面内标签切换。
                SettingItemComponent(title = stringResource(Res.string.legal_terms)) {
                    navigator.navigate(Agreement)
                }
            }
        }
    }
}

