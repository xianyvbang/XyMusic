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

package cn.xybbz

import android.app.Application
import cn.xybbz.api.client.KtorClient
import cn.xybbz.di.initKoin
import cn.xybbz.platform.utils.Log
import org.koin.android.ext.koin.androidContext

class XyApplication : Application() {

    override fun onCreate() {
        // kotlin-logging 必须在任何日志输出之前切换到 Android 原生后端，
        // 否则 Log 门面会落到 Android 上无绑定的 SLF4J 实现，导致启动阶段日志丢失。
        System.setProperty("kotlin-logging-to-android-native", "true")
        installCrashHandler()
        super.onCreate()
        // 注入运行日志落盘器，把 INFO 及以上日志写入应用私有 logs 目录，便于线上问题排查。
        AppLogFileWriter.init(this)
        // 根据当前 APK 的构建类型自动控制 HTTP 请求日志，Release 包始终关闭。
        KtorClient.debug = BuildConfig.DEBUG
        initKoin {
            androidContext(applicationContext)
        }
    }

    /**
     * 安装全局未捕获异常处理器：把崩溃堆栈交给日志门面，统一写入运行日志。
     */
    private fun installCrashHandler() {
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e(TAG, "未捕获异常, 线程: ${thread.name}", throwable)
        }
    }

    private companion object {
        /** 全局异常与启动日志统一使用的 tag。 */
        const val TAG = "App"
    }
}
