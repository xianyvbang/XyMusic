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

package cn.xybbz.router

import androidx.navigation3.runtime.NavKey
import kotlin.time.Clock

/** 返回操作的最小触发间隔，用于拦截连点导致的连续出栈 */
private const val GO_BACK_INTERVAL_MS = 300L

/**
 * Handles navigation events (forward and back) by updating the navigation state.
 */
class Navigator(
    val state: NavigationState
) {

    val onDestinationChangedListeners = mutableListOf<OnDestinationChangedListener>()

    /** 上一次返回操作的触发时间 */
    private var lastGoBackTimeMs: Long = 0L

    fun navigate(route: RouterConstants) {
        if (route in state.backStacks.keys && state.enableTopLevelRoutes) {
            // 已处于该顶层路由时直接忽略，避免重复通知
            if (state.topLevelRoute == route) return
            // This is a top level route, just switch to it.
            state.topLevelRoute = route
        } else {
            // 当前栈顶已是目标路由时忽略，避免连点把同一页面重复压栈
            if (state.backStacks[state.topLevelRoute]?.lastOrNull() == route) return
            state.backStacks[state.topLevelRoute]?.add(route)
        }
        notifyDestinationChanged(route)
    }

    fun navigateToRoot(route: RouterConstants = state.startRoute) {
        val currentStack = state.backStacks[route]
            ?: error("Stack for $route not found")
        while (currentStack.size > 1) {
            currentStack.removeLastOrNull()
        }
        state.topLevelRoute = route
        notifyDestinationChanged(route)
    }

    fun goBack() {
        // 拦截连点返回，避免一次手势连续弹出多层页面
        val currentTimeMs = Clock.System.now().toEpochMilliseconds()
        if (currentTimeMs - lastGoBackTimeMs < GO_BACK_INTERVAL_MS) return
        lastGoBackTimeMs = currentTimeMs

        val currentStack = state.backStacks[state.topLevelRoute]
            ?: error("Stack for ${state.topLevelRoute} not found")
        val currentRoute = currentStack.last()
        var route: NavKey?
        // If we're at the base of the current route, go back to the start route stack.
        if (currentRoute == state.topLevelRoute) {
            val startRoute = state.startRoute
            state.topLevelRoute = startRoute
            route = startRoute
        } else {
            currentStack.removeLastOrNull()
            route = currentStack.last()
        }

        notifyDestinationChanged(route)
    }


    fun addOnDestinationChangedListener(listener: OnDestinationChangedListener) {
        onDestinationChangedListeners.add(listener)
    }

    fun removeOnDestinationChangedListener(listener: OnDestinationChangedListener) {
        onDestinationChangedListeners.remove(listener)
    }

    private fun notifyDestinationChanged(route: NavKey) {
        for (listener in onDestinationChangedListeners.toList()) {
            listener.onDestinationChanged(
                this,
                route
            )
        }
    }
}
