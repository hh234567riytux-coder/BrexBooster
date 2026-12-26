package com.brex.booster.core.engine;

/** Static JNI declaration. Kept in Java so the exported JNI class/method signature is explicit. */
public final class BrexNative {
    private BrexNative() {
    }

    public static native String analyzeDeviceV3(
            int totalRamMb,
            int availableRamMb,
            int apiLevel,
            int cpuCores,
            int thermalStatus,
            float refreshRateHz,
            float thermalHeadroom,
            boolean powerSaveMode,
            boolean sustainedPerformanceSupported
    );
}
