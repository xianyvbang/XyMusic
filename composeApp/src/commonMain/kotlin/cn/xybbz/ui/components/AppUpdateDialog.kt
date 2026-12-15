package cn.xybbz.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cn.xybbz.localdata.enums.DownloadStatus
import cn.xybbz.ui.xy.XyButton
import cn.xybbz.ui.xy.XyTextSubSmall
import cn.xybbz.viewmodel.AboutViewModel
import org.jetbrains.compose.resources.stringResource
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.cancel_download
import xymusic.composeapp.generated.resources.close
import xymusic.composeapp.generated.resources.current_download_progress
import xymusic.composeapp.generated.resources.download_completed
import xymusic.composeapp.generated.resources.download_failed
import xymusic.composeapp.generated.resources.download_install
import xymusic.composeapp.generated.resources.install_now
import xymusic.composeapp.generated.resources.new_version_download
import xymusic.composeapp.generated.resources.update_log
import xymusic.composeapp.generated.resources.version_number

/**
 * 创建更新弹窗对象。
 *
 * 弹窗内容直接读取 [AboutViewModel] 中的版本与下载状态，下载进度变化会自动重组。
 *
 * @param aboutViewModel 关于页 ViewModel，提供版本检查与下载安装能力。
 * @return 可直接调用 show() 展示的弹窗对象。
 */
@Composable
fun rememberAppUpdateDialog(aboutViewModel: AboutViewModel): AlertDialogObject {
    val title = stringResource(Res.string.new_version_download)
    return remember(aboutViewModel, title) {
        AlertDialogObject(
            title = title,
            content = { AppUpdateDialogContent(aboutViewModel) },
            // 保留默认关闭按钮，下载/安装动作放在内容区随状态切换。
            onDismissRequest = {},
            dismissText = Res.string.close,
        )
    }
}

/**
 * 更新弹窗内容：更新日志、版本号、下载进度与操作按钮。
 *
 * @param aboutViewModel 关于页 ViewModel。
 */
@Composable
fun AppUpdateDialogContent(aboutViewModel: AboutViewModel) {
    val downloadInfo = aboutViewModel.apkDownloadInfo
    val releaseNotes = aboutViewModel.releasesInfo?.body.orEmpty()
    // Android 低版本需要存储权限，其他平台 actual 为空实现。
    val permissionLauncher = downloadPermission(ifDownloadApk = true) {
        aboutViewModel.downloadAndInstall()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (releaseNotes.isNotBlank()) {
            XyTextSubSmall(text = stringResource(Res.string.update_log))
            // 更新日志可能较长，限制高度并允许内部滚动，避免弹窗溢出屏幕。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                XyTextSubSmall(text = releaseNotes)
            }
        }

        XyTextSubSmall(
            text = stringResource(Res.string.version_number, aboutViewModel.latestVersion)
        )

        if (downloadInfo != null) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                progress = { (downloadInfo.progress / 100f).coerceIn(0f, 1f) },
            )
            XyTextSubSmall(
                text = stringResource(
                    Res.string.current_download_progress,
                    downloadInfo.progress.toInt(),
                )
            )
            if (downloadInfo.status == DownloadStatus.FAILED) {
                XyTextSubSmall(
                    text = stringResource(Res.string.download_failed),
                    color = MaterialTheme.colorScheme.error,
                )
                // 补充展示下载核心返回的具体失败原因，便于区分网络超时、存储权限和磁盘空间问题。
                downloadInfo.error?.takeIf { it.isNotBlank() }?.let { reason ->
                    XyTextSubSmall(
                        text = reason,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else if (downloadInfo.status == DownloadStatus.COMPLETED) {
                XyTextSubSmall(text = stringResource(Res.string.download_completed))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val actionText = when (downloadInfo?.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED ->
                    stringResource(Res.string.cancel_download)

                DownloadStatus.COMPLETED -> stringResource(Res.string.install_now)
                else -> stringResource(Res.string.download_install)
            }
            XyButton(
                modifier = Modifier.weight(1f),
                text = actionText,
                enabled = !aboutViewModel.checking,
                onClick = {
                    when (downloadInfo?.status) {
                        // 下载中再次点击改为取消，避免重复投递任务。
                        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED ->
                            aboutViewModel.cancelDownload()

                        DownloadStatus.COMPLETED -> aboutViewModel.installDownloaded()
                        else -> permissionLauncher.launchMultiplePermissionRequest()
                    }
                },
            )
        }
    }
}
