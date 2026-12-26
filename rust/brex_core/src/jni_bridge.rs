use std::panic::{catch_unwind, AssertUnwindSafe};

use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use serde::{Deserialize, Serialize};

use crate::adaptive::AdaptiveEngine;
use crate::device::{DeviceAnalyzer, DeviceSnapshot};
use crate::errors::{BrexError, BridgeEnvelope};
use crate::memory::{MemoryIntelligence, MemorySnapshot};
use crate::optimization::OptimizationPlanner;
use crate::thermal::{ThermalGuard, ThermalReading};
use crate::NATIVE_BRIDGE_VERSION;

#[derive(Debug, Clone, Serialize, Deserialize)]
struct PlanRequest {
    device: DeviceSnapshot,
    thermal: ThermalReading,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct BatchedSnapshotRequest {
    device: DeviceSnapshot,
    thermal: ThermalReading,
    memory: MemorySnapshot,
}

fn wrap_json_call<F, T>(mut env: JNIEnv, input: JString, f: F) -> jstring
where
    F: FnOnce(&str) -> Result<T, BrexError>,
    T: Serialize,
{
    let result_json = catch_unwind(AssertUnwindSafe(|| {
        let input_str: String = match env.get_string(&input) {
            Ok(s) => s.into(),
            Err(e) => {
                let env_err = BridgeEnvelope::<()>::failure(
                    NATIVE_BRIDGE_VERSION,
                    BrexError::invalid_input(format!("Failed to read JNI string: {e}")),
                );
                return serde_json::to_string(&env_err).unwrap_or_default();
            }
        };

        match f(&input_str) {
            Ok(data) => serde_json::to_string(&BridgeEnvelope::success(NATIVE_BRIDGE_VERSION, data))
                .unwrap_or_default(),
            Err(err) => {
                serde_json::to_string(&BridgeEnvelope::<()>::failure(NATIVE_BRIDGE_VERSION, err))
                    .unwrap_or_default()
            }
        }
    }))
    .unwrap_or_else(|_| {
        let panic_env = BridgeEnvelope::<()>::failure(
            NATIVE_BRIDGE_VERSION,
            BrexError::internal_panic("Unexpected panic caught at JNI boundary"),
        );
        serde_json::to_string(&panic_env).unwrap_or_default()
    });

    env.new_string(result_json)
        .expect("Failed to allocate JNI return string")
        .into_raw()
}

#[no_mangle]
pub extern "system" fn Java_com_brex_booster_core_bridge_NativeBridge_nativeBridgeVersion(
    _env: JNIEnv,
    _class: JClass,
) -> jni::sys::jint {
    NATIVE_BRIDGE_VERSION as jni::sys::jint
}

/// Batched single-crossing JNI entrypoint returning analysis, policy, thermal, and memory
/// evaluations together to cut JNI overhead and JSON allocations by 3x.
#[no_mangle]
pub extern "system" fn Java_com_brex_booster_core_bridge_NativeBridge_nativeEvaluateSnapshot(
    env: JNIEnv,
    _class: JClass,
    request_json: JString,
) -> jstring {
    wrap_json_call(env, request_json, |raw| {
        let req: BatchedSnapshotRequest =
            serde_json::from_str(raw).map_err(|e| BrexError::invalid_json(e.to_string()))?;
        let analysis = DeviceAnalyzer::analyze(&req.device)?;
        let adaptive_policy = AdaptiveEngine::build_policy(&analysis);
        let thermal = ThermalGuard::evaluate(&req.thermal);
        let memory = MemoryIntelligence::evaluate(&req.memory)?;
        Ok(serde_json::json!({
            "analysis": analysis,
            "adaptive_policy": adaptive_policy,
            "thermal": thermal,
            "memory": memory
        }))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_brex_booster_core_bridge_NativeBridge_nativeAnalyzeDevice(
    env: JNIEnv,
    _class: JClass,
    snapshot_json: JString,
) -> jstring {
    wrap_json_call(env, snapshot_json, |raw| {
        let snapshot: DeviceSnapshot =
            serde_json::from_str(raw).map_err(|e| BrexError::invalid_json(e.to_string()))?;
        let analysis = DeviceAnalyzer::analyze(&snapshot)?;
        let adaptive_policy = AdaptiveEngine::build_policy(&analysis);
        Ok(serde_json::json!({
            "analysis": analysis,
            "adaptive_policy": adaptive_policy
        }))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_brex_booster_core_bridge_NativeBridge_nativeEvaluateThermal(
    env: JNIEnv,
    _class: JClass,
    reading_json: JString,
) -> jstring {
    wrap_json_call(env, reading_json, |raw| {
        let reading: ThermalReading =
            serde_json::from_str(raw).map_err(|e| BrexError::invalid_json(e.to_string()))?;
        Ok(ThermalGuard::evaluate(&reading))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_brex_booster_core_bridge_NativeBridge_nativeEvaluateMemory(
    env: JNIEnv,
    _class: JClass,
    snapshot_json: JString,
) -> jstring {
    wrap_json_call(env, snapshot_json, |raw| {
        let snapshot: MemorySnapshot =
            serde_json::from_str(raw).map_err(|e| BrexError::invalid_json(e.to_string()))?;
        MemoryIntelligence::evaluate(&snapshot)
    })
}

#[no_mangle]
pub extern "system" fn Java_com_brex_booster_core_bridge_NativeBridge_nativePlanOptimizations(
    env: JNIEnv,
    _class: JClass,
    request_json: JString,
) -> jstring {
    wrap_json_call(env, request_json, |raw| {
        let req: PlanRequest =
            serde_json::from_str(raw).map_err(|e| BrexError::invalid_json(e.to_string()))?;
        let analysis = DeviceAnalyzer::analyze(&req.device)?;
        let thermal = ThermalGuard::evaluate(&req.thermal);
        Ok(OptimizationPlanner::build_plan(&analysis, &thermal))
    })
}
