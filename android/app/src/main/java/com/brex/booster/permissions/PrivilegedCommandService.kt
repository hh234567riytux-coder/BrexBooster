package com.brex.booster.permissions

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.Telephony
import android.view.accessibility.AccessibilityManager
import androidx.annotation.Keep
import com.brex.booster.games.GameCatalog
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs inside Shizuku's shell/privileged UserService process.
 * This service exposes only typed, allowlisted operations; it has no generic shell API.
 */
class PrivilegedCommandService : IPrivilegedCommandService.Stub {
    private var serviceContext: Context? = null

    constructor() : super()

    @Keep
    constructor(context: Context) : this() {
        serviceContext = context.applicationContext
    }

    override fun setGameMode(packageName: String, mode: String): String {
        if (packageName.isBlank() || mode.isBlank()) {
            return "REJECTED|Missing package or mode."
        }
        val arguments = GameModeCommandPolicy.buildArguments(packageName, mode)
            ?: return "REJECTED|Unsupported package or game mode."
        val result = runCommand(arguments, COMMAND_TIMEOUT_SECONDS)
        return when {
            result.timedOut -> "TIMEOUT|Android Game Mode command exceeded ${COMMAND_TIMEOUT_SECONDS}s."
            result.exitCode == 0 -> "ACCEPTED|Android accepted the '$mode' request. OEM behavior and actual FPS changes are not guaranteed.${formatOutput(result.output)}"
            else -> "FAILED|Command exited with ${result.exitCode}.${formatOutput(result.output)}"
        }
    }

    /** Suspends only explicitly selected third-party apps, then force-stops their processes. */
    override fun freezeUserApps(packageNames: Array<out String>): String {
        val packages = packageNames.toList()
        val protectedPackages = currentCriticalRolePackages()
        if (!FreezeCommandPolicy.isValidBatch(packages, protectedPackages)) {
            return "REJECTED|Select 1-${FreezeCommandPolicy.MAX_BATCH_SIZE} distinct, eligible third-party apps. System apps, games, current dialer/SMS apps, accessibility services, and device administrators are excluded."
        }

        val installedThirdParty = installedThirdPartyPackages()
            ?: return "FAILED|Android could not verify the installed third-party package list. Nothing was changed."
        val missing = packages.filterNot(installedThirdParty::contains)
        if (missing.isNotEmpty()) {
            return "REJECTED|One or more selected apps are no longer installed or are not third-party apps. Nothing was changed."
        }

        val suspended = mutableListOf<String>()
        for (packageName in packages) {
            val args = FreezeCommandPolicy.suspendArguments(packageName)
                ?: return rollbackSuspensions(suspended, "Package policy rejected $packageName.")
            val result = runCommand(args, COMMAND_TIMEOUT_SECONDS)
            if (result.timedOut || result.exitCode != 0 || looksLikeCommandFailure(result.output)) {
                return rollbackSuspensions(
                    suspended,
                    "Android could not suspend $packageName.${formatOutput(result.output)}"
                )
            }
            suspended += packageName
        }

        for (packageName in packages) {
            val args = FreezeCommandPolicy.forceStopArguments(packageName)
                ?: return rollbackSuspensions(suspended, "Package policy rejected $packageName.")
            val result = runCommand(args, COMMAND_TIMEOUT_SECONDS)
            if (result.timedOut || result.exitCode != 0 || looksLikeCommandFailure(result.output)) {
                return rollbackSuspensions(
                    suspended,
                    "Android suspended the selected apps but could not stop $packageName.${formatOutput(result.output)}"
                )
            }
        }

        return "FROZEN|${packages.joinToString(",")}|Suspended and force-stopped ${packages.size} selected app(s). Notifications and background sync may pause until you unfreeze them."
    }

    /** Removes only suspensions that Brex Booster has recorded for user-selected apps. */
    override fun unfreezeUserApps(packageNames: Array<out String>): String {
        val packages = packageNames.toList()
        if (!FreezeCommandPolicy.isValidBatch(packages)) {
            return "REJECTED|The restore list is empty, too large, duplicated, or contains a protected package."
        }
        val installedPackages = installedPackages(thirdPartyOnly = false)
            ?: return "FAILED|Android could not verify installed packages. No restore command was run."
        // A saved app may have been uninstalled or updated into a system app since freezing.
        // Missing packages cannot remain suspended, so drop those stale restore entries safely.
        val installedTargets = packages.filter(installedPackages::contains)
        val missingTargets = packages.size - installedTargets.size
        val restored = mutableListOf<String>()
        val failures = mutableListOf<String>()
        for (packageName in installedTargets) {
            val args = FreezeCommandPolicy.unsuspendArguments(packageName)
            if (args == null) {
                failures += packageName
                continue
            }
            val result = runCommand(args, COMMAND_TIMEOUT_SECONDS)
            if (!result.timedOut && result.exitCode == 0 && !looksLikeCommandFailure(result.output)) {
                restored += packageName
            } else {
                failures += packageName
            }
        }

        return if (failures.isEmpty()) {
            val skipped = if (missingTargets == 0) "" else " Removed $missingTargets stale restore entr(y/ies) for apps that are no longer installed."
            "UNFROZEN|${restored.joinToString(",")}|Restored ${restored.size} app(s).$skipped Open restored apps normally to resume their activities."
        } else {
            "PARTIAL|${restored.joinToString(",")}|Could not restore: ${failures.joinToString(", ")}. Check Shizuku and retry."
        }
    }

    private fun rollbackSuspensions(packages: List<String>, reason: String): String {
        packages.forEach { packageName ->
            FreezeCommandPolicy.unsuspendArguments(packageName)?.let { runCommand(it, COMMAND_TIMEOUT_SECONDS) }
        }
        return "FAILED|$reason Previous suspensions were rolled back where Android allowed it. Apps already force-stopped may need to be opened manually."
    }


    /** Rechecks critical device roles inside the privileged process; UI filtering is not trusted. */
    private fun currentCriticalRolePackages(): Set<String> {
        val context = serviceContext ?: return emptySet()
        return buildSet {
            runCatching {
                Telephony.Sms.getDefaultSmsPackage(context)?.takeIf(String::isNotBlank)?.let(::add)
            }
            runCatching {
                val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                telecom?.defaultDialerPackage?.takeIf(String::isNotBlank)?.let(::add)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val roleManager = context.getSystemService(RoleManager::class.java)
                    if (roleManager != null) {
                        listOf(RoleManager.ROLE_DIALER, RoleManager.ROLE_SMS, RoleManager.ROLE_CALL_SCREENING)
                            .filter(roleManager::isRoleAvailable)
                            .flatMapTo(this) { roleManager.getRoleHolders(it) }
                    }
                }
            }
            runCatching {
                val accessibility = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                accessibility?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                    .orEmpty()
                    .mapNotNullTo(this) { it.resolveInfo?.serviceInfo?.packageName }
            }
            runCatching {
                val policy = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                policy?.activeAdmins.orEmpty().mapTo(this) { it.packageName }
            }
            runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                    ?.substringBefore('/')?.takeIf(String::isNotBlank)?.let(::add)
            }
        }
    }

    private fun installedThirdPartyPackages(): Set<String>? = installedPackages(thirdPartyOnly = true)

    private fun installedPackages(thirdPartyOnly: Boolean): Set<String>? {
        val arguments = buildList {
            add("/system/bin/pm")
            add("list")
            add("packages")
            if (thirdPartyOnly) add("-3")
            add("--user")
            add("0")
        }
        val result = runCommand(arguments, PACKAGE_LIST_TIMEOUT_SECONDS, MAX_PACKAGE_LIST_CHARS)
        if (result.timedOut || result.outputTruncated || result.exitCode != 0) return null
        return result.output.lineSequence()
            .map(String::trim)
            .filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim() }
            .filter(String::isNotBlank)
            .toSet()
    }

    private fun runCommand(
        arguments: List<String>,
        timeoutSeconds: Long,
        maxOutputChars: Int = MAX_OUTPUT_CHARS
    ): CommandResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder(arguments).redirectErrorStream(true).start()
            val running = process
            val output = StringBuilder()
            val outputTruncated = AtomicBoolean(false)
            val reader = Thread({
                running.inputStream.bufferedReader().use { stream ->
                    val buffer = CharArray(1024)
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        synchronized(output) {
                            val remaining = maxOutputChars - output.length
                            val accepted = minOf(count, remaining.coerceAtLeast(0))
                            if (accepted > 0) output.append(buffer, 0, accepted)
                            if (accepted < count) outputTruncated.set(true)
                        }
                    }
                }
            }, "Brex-Command-Output").apply { isDaemon = true }
            reader.start()
            val completed = running.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!completed) {
                running.destroyForcibly()
                runCatching { running.waitFor(1, TimeUnit.SECONDS) }
                runCatching { reader.join(1_000) }
                CommandResult(
                    -1,
                    synchronized(output) { output.toString() },
                    timedOut = true,
                    outputTruncated = outputTruncated.get() || reader.isAlive
                )
            } else {
                runCatching { reader.join(1_000) }
                CommandResult(
                    running.exitValue(),
                    synchronized(output) { output.toString() },
                    timedOut = false,
                    outputTruncated = outputTruncated.get() || reader.isAlive
                )
            }
        } catch (security: SecurityException) {
            CommandResult(-1, "Permission denied: ${security.message ?: "security restriction"}", timedOut = false)
        } catch (error: Exception) {
            CommandResult(-1, "${error.javaClass.simpleName}: ${error.message ?: "command failed"}", timedOut = false)
        } finally {
            process?.let { if (it.isAlive) it.destroyForcibly() }
        }
    }

    private fun looksLikeCommandFailure(output: String): Boolean {
        val lower = output.lowercase()
        return "error:" in lower || "exception" in lower || "not allowed" in lower || "failed" in lower
    }

    /** Reserved callback required by Shizuku when its UserService is removed. */
    override fun destroy() {
        System.exit(0)
    }

    private fun formatOutput(output: String): String =
        if (output.isBlank()) "" else " Output: ${output.replace('\n', ' ').take(MAX_OUTPUT_CHARS)}"

    private data class CommandResult(
        val exitCode: Int,
        val output: String,
        val timedOut: Boolean,
        val outputTruncated: Boolean = false
    )

    private companion object {
        const val COMMAND_TIMEOUT_SECONDS = 6L
        const val PACKAGE_LIST_TIMEOUT_SECONDS = 8L
        const val MAX_OUTPUT_CHARS = 512
        const val MAX_PACKAGE_LIST_CHARS = 262_144
    }
}
