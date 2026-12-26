package com.brex.booster.permissions

data class ShizukuStatus(
    val binderAlive: Boolean = false,
    val permissionGranted: Boolean = false,
    val serverIdentity: String? = null,
    val message: String = "Shizuku has not been checked yet."
) {
    val authorized: Boolean get() = binderAlive && permissionGranted
}

data class PrivilegedOperationResult(
    val successful: Boolean,
    val message: String
)
