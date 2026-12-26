package com.brex.booster.permissions

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.brex.booster.games.GameCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku
import java.io.Closeable
import java.util.concurrent.Executors

/** Lifecycle-scoped Shizuku bridge. UI callbacks and StateFlow updates are marshalled to Main. */
class ShizukuController(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val commandExecutor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "Brex-Shizuku-Command").apply { isDaemon = true }
    }
    private val mutableStatus = MutableStateFlow(ShizukuStatus())
    val status: StateFlow<ShizukuStatus> = mutableStatus.asStateFlow()

    @Volatile
    private var remoteService: IPrivilegedCommandService? = null
    private var started = false
    private var closed = false
    private var binding = false
    private var operationInFlight = false
    private var pendingOperation: PendingOperation? = null

    private val bindingTimeout: Runnable = Runnable {
        if (binding && remoteService == null) {
            binding = false
            if (runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
                runCatching { Shizuku.unbindUserService(serviceArgs, serviceConnection, true) }
            }
            val pending = pendingOperation
            pendingOperation = null
            pending?.callback?.invoke(
                PrivilegedOperationResult(
                    false,
                    "Shizuku command service did not connect within the allowed time. The binding was cleaned up."
                )
            )
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener { refreshStatus() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        mainHandler.post {
            remoteService = null
            binding = false
            mainHandler.removeCallbacks(bindingTimeout)
            failPending("Shizuku disconnected before the operation started.")
            refreshStatus()
        }
    }
    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == PERMISSION_REQUEST_CODE) {
            mainHandler.post {
                refreshStatus()
                if (grantResult != PackageManager.PERMISSION_GRANTED) {
                    mutableStatus.value = mutableStatus.value.copy(
                        message = "Brex Booster was not granted Shizuku permission. No system command was run."
                    )
                }
            }
        }
    }

    private val serviceArgs: Shizuku.UserServiceArgs
        get() = Shizuku.UserServiceArgs(ComponentName(appContext, PrivilegedCommandService::class.java))
            .daemon(false)
            .version(USER_SERVICE_VERSION)
            .tag(USER_SERVICE_TAG)

    private val serviceConnection: ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            mainHandler.post {
                if (closed) return@post
                mainHandler.removeCallbacks(bindingTimeout)
                remoteService = IPrivilegedCommandService.Stub.asInterface(service)
                binding = false
                refreshStatus()
                pendingOperation?.let { pending ->
                    pendingOperation = null
                    executeWithRemoteService(pending)
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            mainHandler.post {
                remoteService = null
                binding = false
                mainHandler.removeCallbacks(bindingTimeout)
                failPending("The privileged command service disconnected.")
                refreshStatus()
            }
        }
    }

    fun start() {
        if (started || closed) return
        started = true
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshStatus()
    }

    fun refreshStatus() {
        if (closed) return
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) {
            mutableStatus.value = ShizukuStatus(
                binderAlive = false,
                permissionGranted = false,
                message = "Shizuku is not running. Start it using Wireless debugging or an authorized ADB connection."
            )
            return
        }
        if (runCatching { Shizuku.isPreV11() }.getOrDefault(true)) {
            mutableStatus.value = ShizukuStatus(
                binderAlive = true,
                permissionGranted = false,
                message = "This Shizuku server is too old. Brex Booster requires Shizuku API/server v11 or newer."
            )
            return
        }

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val uid = if (granted) runCatching { Shizuku.getUid() }.getOrNull() else null
        val identity = when (uid) {
            0 -> "Root-backed Shizuku service"
            2000 -> "ADB shell-backed Shizuku service"
            null -> null
            else -> "Shizuku service (UID $uid)"
        }
        mutableStatus.value = ShizukuStatus(
            binderAlive = true,
            permissionGranted = granted,
            serverIdentity = identity,
            message = if (granted) {
                "Connected and authorized. Allowlisted game-mode and selected-app suspend/restore actions are available."
            } else {
                "Shizuku is running, but Brex Booster still needs permission."
            }
        )
    }

    fun requestPermission() {
        if (closed) return
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            refreshStatus()
            return
        }
        try {
            if (Shizuku.isPreV11()) {
                mutableStatus.value = mutableStatus.value.copy(message = "Shizuku server v11 or newer is required.")
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                refreshStatus()
                return
            }
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                mutableStatus.value = mutableStatus.value.copy(
                    message = "Permission was previously denied. Open Shizuku's app-permission list and grant Brex Booster access there."
                )
                return
            }
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
            mutableStatus.value = mutableStatus.value.copy(
                message = "Permission request sent. Approve Brex Booster in the Shizuku prompt."
            )
        } catch (error: Exception) {
            mutableStatus.value = mutableStatus.value.copy(
                message = "Could not request Shizuku permission: ${error.message ?: error.javaClass.simpleName}"
            )
        }
    }

    fun setGameMode(packageName: String, mode: String, callback: (PrivilegedOperationResult) -> Unit) {
        if (!GameCatalog.isSupportedPackage(packageName)) {
            callbackOnMain(callback, PrivilegedOperationResult(false, "This game package is not allowlisted."))
            return
        }
        if (mode != GameModeCommandPolicy.PERFORMANCE && mode != GameModeCommandPolicy.STANDARD) {
            callbackOnMain(callback, PrivilegedOperationResult(false, "Unsupported game-mode request."))
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            callbackOnMain(callback, PrivilegedOperationResult(false, "Android Game Mode commands require Android 12 or newer."))
            return
        }
        submit(PendingOperation(OperationType.GAME_MODE, packageName, mode, emptyList(), callback))
    }

    fun freezeUserApps(packageNames: List<String>, callback: (PrivilegedOperationResult) -> Unit) {
        val normalized = packageNames.distinct()
        if (!FreezeCommandPolicy.isValidBatch(normalized)) {
            callbackOnMain(callback, PrivilegedOperationResult(false, "Select up to ${FreezeCommandPolicy.MAX_BATCH_SIZE} eligible apps. Games and protected/system packages are excluded."))
            return
        }
        submit(PendingOperation(OperationType.FREEZE, null, null, normalized, callback))
    }

    fun unfreezeUserApps(packageNames: List<String>, callback: (PrivilegedOperationResult) -> Unit) {
        val normalized = packageNames.distinct()
        if (!FreezeCommandPolicy.isValidBatch(normalized)) {
            callbackOnMain(callback, PrivilegedOperationResult(false, "The saved restore list is empty, too large, or contains a protected package."))
            return
        }
        submit(PendingOperation(OperationType.UNFREEZE, null, null, normalized, callback))
    }

    private fun submit(operation: PendingOperation) {
        mainHandler.post {
            if (closed) {
                operation.callback(PrivilegedOperationResult(false, "Brex Booster is shutting down."))
                return@post
            }
            if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
                refreshStatus()
                operation.callback(PrivilegedOperationResult(false, "Start Shizuku before using this feature."))
                return@post
            }
            if (!runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)) {
                refreshStatus()
                operation.callback(PrivilegedOperationResult(false, "Grant Brex Booster permission in Shizuku first."))
                return@post
            }
            if (operationInFlight || pendingOperation != null) {
                operation.callback(PrivilegedOperationResult(false, "Another privileged operation is already running."))
                return@post
            }

            val connected = remoteService
            if (connected != null) {
                executeWithRemoteService(operation)
            } else {
                pendingOperation = operation
                if (!binding) {
                    binding = true
                    try {
                        Shizuku.bindUserService(serviceArgs, serviceConnection)
                        mainHandler.postDelayed(bindingTimeout, BIND_TIMEOUT_MS)
                    } catch (error: Exception) {
                        mainHandler.removeCallbacks(bindingTimeout)
                        binding = false
                        pendingOperation = null
                        operation.callback(
                            PrivilegedOperationResult(
                                false,
                                "Could not start the Shizuku command service: ${error.message ?: error.javaClass.simpleName}"
                            )
                        )
                    }
                }
            }
        }
    }

    private fun executeWithRemoteService(operation: PendingOperation) {
        val service = remoteService
        if (service == null) {
            operation.callback(PrivilegedOperationResult(false, "Privileged service is unavailable."))
            return
        }
        if (operationInFlight) {
            operation.callback(PrivilegedOperationResult(false, "Another privileged operation is already running."))
            return
        }
        operationInFlight = true
        commandExecutor.execute {
            val result = try {
                val response = when (operation.type) {
                    OperationType.GAME_MODE -> service.setGameMode(
                        requireNotNull(operation.packageName), requireNotNull(operation.mode)
                    )
                    OperationType.FREEZE -> service.freezeUserApps(operation.packageNames.toTypedArray())
                    OperationType.UNFREEZE -> service.unfreezeUserApps(operation.packageNames.toTypedArray())
                }
                val succeeded = response.startsWith("ACCEPTED|") ||
                    response.startsWith("FROZEN|") || response.startsWith("UNFROZEN|")
                PrivilegedOperationResult(succeeded, response.substringAfter('|', response))
            } catch (error: Exception) {
                PrivilegedOperationResult(
                    false,
                    "Privileged operation failed: ${error.message ?: error.javaClass.simpleName}"
                )
            }
            mainHandler.post {
                operationInFlight = false
                refreshStatus()
                if (!closed) operation.callback(result)
            }
        }
    }

    private fun callbackOnMain(callback: (PrivilegedOperationResult) -> Unit, result: PrivilegedOperationResult) {
        mainHandler.post { if (!closed) callback(result) }
    }

    private fun failPending(message: String) {
        pendingOperation?.let { pending ->
            pendingOperation = null
            pending.callback(PrivilegedOperationResult(false, message))
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        mainHandler.removeCallbacks(bindingTimeout)
        if (started) {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        pendingOperation?.let { pending ->
            pending.callback(PrivilegedOperationResult(false, "Brex Booster closed before the operation started."))
            pendingOperation = null
        }
        if (runCatching { Shizuku.pingBinder() }.getOrDefault(false) && (binding || remoteService != null)) {
            runCatching { Shizuku.unbindUserService(serviceArgs, serviceConnection, true) }
        }
        remoteService = null
        commandExecutor.shutdownNow()
    }

    private enum class OperationType { GAME_MODE, FREEZE, UNFREEZE }

    private data class PendingOperation(
        val type: OperationType,
        val packageName: String?,
        val mode: String?,
        val packageNames: List<String>,
        val callback: (PrivilegedOperationResult) -> Unit
    )

    private companion object {
        const val PERMISSION_REQUEST_CODE = 0xBEE
        const val USER_SERVICE_VERSION = 2
        const val USER_SERVICE_TAG = "brex-booster-privileged-v2"
        const val BIND_TIMEOUT_MS = 10_000L
    }
}
