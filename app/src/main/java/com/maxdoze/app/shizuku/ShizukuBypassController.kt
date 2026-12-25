package com.maxdoze.app.shizuku

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.maxdoze.app.BuildConfig
import com.maxdoze.app.IBypassShellService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    OFFLINE,
    NEEDS_PERMISSION,
    READY
}

object ShizukuBypassController {

    private const val REQUEST_CODE = 1072

    private val _status = MutableStateFlow(ShizukuStatus.OFFLINE)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var shellService: IBypassShellService? = null

    @Volatile
    private var bindDeferred: CompletableDeferred<IBypassShellService?>? = null

    private val bindMutex = Mutex()
    private var listenersRegistered = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, BypassShellService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("bypass_shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = IBypassShellService.Stub.asInterface(service)
            shellService = stub
            bindDeferred?.complete(stub)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        _status.value = ShizukuStatus.OFFLINE
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE) {
                refreshStatus()
            }
        }

    fun init() {
        if (!listenersRegistered) {
            listenersRegistered = true
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun refreshStatus(): ShizukuStatus {
        val current = try {
            if (!Shizuku.pingBinder()) {
                ShizukuStatus.OFFLINE
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                ShizukuStatus.READY
            } else {
                ShizukuStatus.NEEDS_PERMISSION
            }
        } catch (_: Throwable) {
            ShizukuStatus.OFFLINE
        }
        _status.value = current
        return current
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (_: Throwable) {
            refreshStatus()
        }
    }

    private suspend fun ensureService(): IBypassShellService? {
        if (refreshStatus() != ShizukuStatus.READY) return null
        shellService?.let { svc ->
            if (svc.asBinder().isBinderAlive) return svc
            shellService = null
        }
        return bindMutex.withLock {
            shellService?.let { svc ->
                if (svc.asBinder().isBinderAlive) return@withLock svc
                shellService = null
            }
            val deferred = CompletableDeferred<IBypassShellService?>()
            bindDeferred = deferred
            try {
                Shizuku.bindUserService(userServiceArgs, serviceConnection)
            } catch (_: Throwable) {
                bindDeferred = null
                return@withLock null
            }
            withTimeoutOrNull(4000L) { deferred.await() }
        }
    }

    suspend fun execRaw(command: String): String? = withContext(Dispatchers.IO) {
        val svc = ensureService() ?: return@withContext null
        runCatching { svc.exec(command) }.getOrNull()
    }

    suspend fun setPassThrough(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val svc = ensureService() ?: return@withContext false
        val value = if (enabled) "1" else "0"
        val putResult = runCatching {
            svc.exec("settings put system pass_through $value")
        }.getOrDefault("ERR")
        if (putResult.startsWith("ERR")) return@withContext false

        val verify = runCatching {
            svc.exec("settings get system pass_through")
        }.getOrDefault("")
        verify.trim() == value
    }

    suspend fun isPassThroughActive(): Boolean = withContext(Dispatchers.IO) {
        val svc = ensureService() ?: return@withContext false
        val result = runCatching {
            svc.exec("settings get system pass_through")
        }.getOrDefault("")
        result.trim() == "1"
    }
}
