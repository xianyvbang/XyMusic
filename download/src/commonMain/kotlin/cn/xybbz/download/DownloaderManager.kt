package cn.xybbz.download

import cn.xybbz.download.core.IDownloader
import cn.xybbz.download.core.DownloadDispatcherImpl
import cn.xybbz.download.core.DownloadImpl
import cn.xybbz.download.core.DownloaderConfig
import cn.xybbz.download.core.HttpClientFactory
import cn.xybbz.localdata.dao.download.XyDownloadDao
import cn.xybbz.platform.ContextWrapper

class DownloaderManager(
    contextWrapper: ContextWrapper,
    val downloadDao: XyDownloadDao,
    var config: DownloaderConfig = DownloaderConfig.Builder(contextWrapper).build(),
    val downloadDispatcher: DownloadDispatcherImpl = DownloadDispatcherImpl(
        contextWrapper,
        downloadDao,
        config = config
    ),
    val httpClientFactory: HttpClientFactory,
) : IDownloader by DownloadImpl(downloadDispatcher, downloadDao) {
    init {
        DownloadGlobal.setDownloaderManager(this)
    }
}
