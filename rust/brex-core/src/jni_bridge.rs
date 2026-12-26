use crate::{assess_device, DeviceInput};
use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jfloat, jint};
use jni::{errors::ThrowRuntimeExAndDefault, EnvUnowned};

/// JNI entry point for `BrexNative.analyzeDeviceV3`.
///
/// The JNI environment is upgraded before any JNI API is used. The jni-rs
/// `with_env` boundary catches Rust panics so they cannot unwind into ART.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_brex_booster_core_engine_BrexNative_analyzeDeviceV3<'caller>(
    unowned_env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
    total_ram_mb: jint,
    available_ram_mb: jint,
    api_level: jint,
    cpu_cores: jint,
    thermal_status: jint,
    refresh_rate_hz: jfloat,
    thermal_headroom: jfloat,
    power_save_mode: jboolean,
    sustained_performance_supported: jboolean,
) -> JString<'caller> {
    let outcome = unowned_env.with_env(|env| {
        let input = DeviceInput {
            total_ram_mb: total_ram_mb.max(0) as u32,
            available_ram_mb: available_ram_mb.max(0) as u32,
            api_level: api_level.max(0) as u32,
            cpu_cores: cpu_cores.max(1) as u32,
            thermal_status,
            refresh_rate_hz,
            thermal_headroom,
            power_save_mode: power_save_mode != 0,
            sustained_performance_supported: sustained_performance_supported != 0,
        };
        let assessment = assess_device(input);
        // Serialization of these fixed data structures should not fail. Retain a
        // valid JSON fallback so the Kotlin boundary can fail closed if it does.
        let json = serde_json::to_string(&assessment)
            .unwrap_or_else(|_| "{}".to_owned());
        JString::from_str(env, json)
    });

    outcome.resolve::<ThrowRuntimeExAndDefault>()
}
