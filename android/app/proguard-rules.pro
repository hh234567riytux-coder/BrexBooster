# Shizuku creates this UserService reflectively in its privileged process.
-keep class com.brex.booster.permissions.PrivilegedCommandService { *; }
-keep class com.brex.booster.permissions.IPrivilegedCommandService$Stub { *; }
-keep interface com.brex.booster.permissions.IPrivilegedCommandService { *; }

# Rust resolves this Java native entry point by its unmangled JNI class/method name.
-keep class com.brex.booster.core.engine.BrexNative { *; }
