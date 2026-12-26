# Keep JNI bridge entrypoints intact for release builds with R8
-keep class com.brex.booster.core.bridge.NativeBridge {
    native <methods>;
}
