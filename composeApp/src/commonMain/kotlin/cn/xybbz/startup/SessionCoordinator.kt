package cn.xybbz.startup

import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.api.events.ReLoginEvent
import cn.xybbz.api.state.ClientLoginInfoState
import cn.xybbz.common.enums.LoginType
import cn.xybbz.config.network.NetWorkMonitor
import cn.xybbz.entity.data.LoginStateData
import cn.xybbz.localdata.data.connection.ConnectionConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.empty_info
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * 应用会话协调器。
 * 所有恢复、登录、重试和连接切换都在这里串行执行，页面只消费会话状态。
 */
@OptIn(ExperimentalAtomicApi::class, ExperimentalCoroutinesApi::class)
class SessionCoordinator(
    private val dataSourceManager: DataSourceManager,
    private val netWorkMonitor: NetWorkMonitor,
) : KoinComponent {
    /** 当前应用会话状态。 */
    private val _state = MutableStateFlow<AppSessionState>(AppSessionState.NoConnection)
    val state: StateFlow<AppSessionState> = _state.asStateFlow()

    /** 会话就绪或媒体库切换时的统一数据刷新触发流。 */
    val readyOrLibraryChangedFlow = state.flatMapLatest { sessionState ->
        if (sessionState is AppSessionState.Ready) {
            merge(
                flowOf(Unit),
                dataSourceManager.mediaLibraryChangedFlow.map { Unit },
            )
        } else {
            emptyFlow()
        }
    }

    /**
     * 每次登录成功递增的会话代次。
     * 清空数据库后重新登录时连接 ID 可能被复用，只比较连接 ID 会漏发刷新，
     * 导致分页数据一直停留在清库前的空状态，这里用代次兜底。
     */
    private val loginGeneration = MutableStateFlow(0L)

    /**
     * 连接或媒体库发生变化时的上下文流，供分页数据重新建立查询。
     * 同时携带登录代次，保证相同连接 ID 的重新登录也能重建分页。
     */
    val dataContextChangedFlow: Flow<Unit> =
        combine(state, loginGeneration) { sessionState, generation ->
            sessionState.connection?.id?.let { it to generation }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .flatMapLatest {
                merge(
                    flowOf(Unit),
                    dataSourceManager.mediaLibraryChangedFlow.map { },
                )
            }

    private val started = AtomicBoolean(false)
    private val sessionMutex = Mutex()
    private var appScope: CoroutineScope? = null
    private var sessionJob: Job? = null
    private var playerInitialized = false
    private var loginEventBusStarted = false
    /** 应用上次进入后台的时间戳。 */
    private var appInactiveAtMs: Long? = null
    /** 进入后台时是否中断了进行中的登录，回到前台后需要补一次登录。 */
    private var loginInterruptedInBackground = false

    /** 在应用启动时开始一次连接恢复流程，登录任务由会话协调器自行创建并托管。 */
    fun start(scope: CoroutineScope) {
        if (!started.compareAndSet(expectedValue = false, newValue = true)) {
            return
        }
        appScope = scope
        /** 交互式登录可能先于应用级启动器完成，此时直接接管现有会话。 */
        if (state.value is AppSessionState.Ready) {
            return
        }
        // 会话任务归属于应用级作用域，由协调器创建和取消，避免复用调用方协程的生命周期
        sessionJob = scope.launch(Dispatchers.IO) {
            restoreAndLogin()
        }
    }

    /** 重新登录当前连接，供首页重试按钮使用。 */
    fun retry() {
        launchLogin(waitForNetwork = false)
    }

    /** 记录应用进入后台的时间，用于恢复前台时判断是否需要重登录。 */
    fun markAppInactive() {
        appInactiveAtMs = Clock.System.now().toEpochMilliseconds()
    }

    /**
     * 移动端进入后台时中断进行中的登录。
     * 移动端后台会冻结进程和网络，请求解冻后会被按实际耗时判定为超时，因此主动取消；
     * 桌面端不存在该问题，不要调用此方法。
     */
    fun interruptLoginOnMobileBackground() {
        val currentState = state.value
        if (currentState !is AppSessionState.LoggingIn) {
            return
        }
        sessionJob?.cancel()
        loginInterruptedInBackground = true
        // 回到“仅本地就绪”状态，页面继续展示缓存，不显示登录失败
        _state.value = AppSessionState.OfflineReady(currentState.connection)
    }

    /** 应用从后台恢复较久时，通过当前会话统一重登录。 */
    fun requestReloginOnAppActive() {
        val inactiveAt = appInactiveAtMs ?: return
        appInactiveAtMs = null
        if (Clock.System.now().toEpochMilliseconds() - inactiveAt >= ACTIVE_RELOGIN_INTERVAL_MS) {
            retry()
        }
    }

    /**
     * 移动端回到前台时重新登录。
     * 后台期间中断过登录、后台时间较长，或上次登录是网络类失败时都会触发，并先等待网络恢复。
     */
    fun requestReloginOnMobileAppActive() {
        val loginInterrupted = loginInterruptedInBackground
        loginInterruptedInBackground = false

        val inactiveAt = appInactiveAtMs
        appInactiveAtMs = null
        val inactiveTooLong = inactiveAt != null &&
            Clock.System.now().toEpochMilliseconds() - inactiveAt >= ACTIVE_RELOGIN_INTERVAL_MS

        if (!loginInterrupted && !inactiveTooLong && !isTransientLoginFailure()) {
            return
        }
        launchLogin(waitForNetwork = true)
    }

    /**
     * 启动一次登录任务。
     * @param [waitForNetwork] 为 true 时先等待网络可用，避免刚从息屏恢复时立即请求失败
     */
    private fun launchLogin(waitForNetwork: Boolean) {
        val scope = appScope ?: return
        sessionJob?.cancel()
        sessionJob = scope.launch {
            val connection = state.value.connection
                ?: dataSourceManager.restoreLocalDataSourceContext()
            if (connection == null) {
                _state.value = AppSessionState.NoConnection
                return@launch
            }
            lockedLogin(connection, waitForNetwork)
        }
    }

    /** 判断上次登录失败是否属于网络类失败，这类失败回到前台后可以直接重新登录。 */
    private fun isTransientLoginFailure(): Boolean {
        val failedState = state.value as? AppSessionState.LoginFailed ?: return false
        return when (failedState.loginState) {
            is ClientLoginInfoState.ConnectError,
            is ClientLoginInfoState.ServiceTimeOutState -> true

            else -> false
        }
    }

    /**
     * 等待网络恢复，最多等待固定时长；超时后仍尝试登录，由登录失败提示兜底。
     */
    private suspend fun waitForNetworkAvailable() {
        if (netWorkMonitor.isOnline.value) {
            return
        }
        withTimeoutOrNull(NETWORK_READY_TIMEOUT_MS.milliseconds) {
            netWorkMonitor.isOnline.first { it }
        }
    }

    /** 切换连接，并复用恢复、缓存和登录状态机。 */
    fun switchConnection(connection: ConnectionConfig) {
        val scope = appScope ?: return
        sessionJob?.cancel()
        sessionJob = scope.launch {
            lockedLogin(connection) {
                _state.value = AppSessionState.Restoring(connection)
                dataSourceManager.release()
                dataSourceManager.switchDataSource(connection.type, connection)
                _state.value = AppSessionState.OfflineReady(connection)
            }
        }
    }

    /** 清除当前会话，通常在删除最后一个连接时调用。 */
    fun clear() {
        sessionJob?.cancel()
        dataSourceManager.release()
        _state.value = AppSessionState.NoConnection
    }

    /**
     * 接收连接页在正式服务上完成的交互式登录，避免依赖首页创建时机。
     * 临时服务对象的探测登录不会改变当前会话，不调用这里。
     */
    suspend fun markInteractiveLoginSuccess() {
        // 使用登录流程刚写入数据库的连接，避免清空数据库后仍然复用会话里的旧连接，
        // 导致 Ready 状态值没有变化、StateFlow 不发射，首页等页面收不到刷新信号。
        val currentConnection = dataSourceManager.restoreLocalDataSourceContext()
            ?: state.value.connection
            ?: return
        onLoginSuccess(currentConnection)
    }

    /** 恢复本地连接上下文并触发启动登录。 */
    private suspend fun restoreAndLogin() {
        val connection = dataSourceManager.restoreLocalDataSourceContext()
        if (connection == null) {
            _state.value = AppSessionState.NoConnection
            return
        }
        // 本地连接恢复后直接进入离线就绪，页面可立即展示缓存，不再发布瞬时的 Restoring 状态
        _state.value = AppSessionState.OfflineReady(connection)
        lockedLogin(connection)
    }

    /**
     * 在会话锁内执行登录。
     * 等待网络放在锁外，避免阻塞其他会话操作；连接切换等前置动作通过 [beforeLogin] 在持锁期间完成。
     *
     * @param [connection] 要登录的连接配置
     * @param [waitForNetwork] 为 true 时先等待网络可用
     * @param [beforeLogin] 登录前仍需保持会话锁的执行动作
     */
    private suspend fun lockedLogin(
        connection: ConnectionConfig,
        waitForNetwork: Boolean = false,
        beforeLogin: suspend () -> Unit = {},
    ) {
        if (waitForNetwork) {
            waitForNetworkAvailable()
        }
        sessionMutex.withLock {
            beforeLogin()
            login(connection)
        }
    }

    private suspend fun login(connection: ConnectionConfig) {
        _state.value = AppSessionState.LoggingIn(connection)
        var latestLoginState: ClientLoginInfoState? = null
        val result = dataSourceManager.loginConnection(LoginType.API, connection) { progress, loginResult ->
            latestLoginState = progress
            _state.value = if (loginResult.isError) {
                buildLoginFailed(connection, progress, loginResult)
            } else {
                AppSessionState.LoggingIn(connection, progress)
            }
        }
        if (result.isError || !result.isLoginSuccess) {
            _state.value = buildLoginFailed(connection, latestLoginState, result)
        } else {
            onLoginSuccess(connection)
        }
    }

    /** 构造登录失败状态，统一封装面向用户和开发者的错误信息。 */
    private fun buildLoginFailed(
        connection: ConnectionConfig,
        loginState: ClientLoginInfoState?,
        result: LoginStateData,
    ): AppSessionState.LoginFailed {
        return AppSessionState.LoginFailed(
            connection = connection,
            loginState = loginState,
            errorHint = result.errorHint ?: Res.string.empty_info,
            errorMessage = result.errorMessage.orEmpty(),
        )
    }

    /** 登录成功后的统一收尾：启动会话服务、初始化播放器并发布就绪状态。 */
    private fun onLoginSuccess(connection: ConnectionConfig) {
        prepareSessionServices()
        initializePlayerIfNeeded()
        setReady(connection)
    }

    /**
     * 进入就绪状态。
     * 先递增登录代次再发布状态，保证相同连接 ID 的重新登录也能触发分页数据重建。
     */
    private fun setReady(connection: ConnectionConfig) {
        loginGeneration.update { it + 1 }
        _state.value = AppSessionState.Ready(connection)
    }

    /** 启动会话级登录事件监听。 */
    private fun prepareSessionServices() {
        if (!loginEventBusStarted) {
            startLoginEventBus()
            loginEventBusStarted = true
        }
    }

    /** 登录成功后初始化播放器，避免播放器生命周期参与登录和首页首帧。 */
    private fun initializePlayerIfNeeded() {
        val initializer = get<PlayerInitializer>()
        if (!playerInitialized) {
            playerInitialized = true
            initializer.initialize(dataSourceManager)
        } else {
            /** 已有播放器控制器时，只恢复当前连接自己的播放列表。 */
            initializer.restoreForConnection(dataSourceManager)
        }
    }

    /** 将 401 事件统一转为当前会话的重试请求。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun startLoginEventBus() {
        dataSourceManager.dataSourceServerFlow
            .filterNotNull()
            .flatMapLatest { server -> server.getApiClient().eventBus.events }
            .onEach { event ->
                if (event is ReLoginEvent.Unauthorized) {
                    retry()
                }
            }
            .launchIn(dataSourceManager.dataSourceScope())
    }

    private companion object {
        /** 应用在后台超过该时长后，恢复时重新验证连接。 */
        const val ACTIVE_RELOGIN_INTERVAL_MS = 5L * 60L * 1000L

        /** 回到前台后等待网络恢复的最长时间，超时后仍尝试登录。 */
        const val NETWORK_READY_TIMEOUT_MS = 5_000L
    }
}
