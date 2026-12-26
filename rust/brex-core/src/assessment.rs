use crate::model::{DeviceAssessment, DeviceInput, FeatureCapability};

const THERMAL_SEVERE: i32 = 3;
const THERMAL_CRITICAL: i32 = 4;
const THERMAL_EMERGENCY: i32 = 5;
const THERMAL_SHUTDOWN: i32 = 6;

pub fn assess_device(input: DeviceInput) -> DeviceAssessment {
    let total_ram = input.total_ram_mb;
    let available_ram = input.available_ram_mb.min(total_ram);
    let ram_used_percent = if total_ram == 0 {
        0
    } else {
        (((total_ram - available_ram) as u64 * 100) / total_ram as u64).min(100) as u8
    };

    let device_tier = match total_ram {
        0 => "unknown",
        1..=3072 => "ultra_low_end",
        3073..=4608 => "low_end",
        4609..=8192 => "mid_range",
        _ => "high_end",
    };

    let thermal_state = thermal_label(input.thermal_status);
    let thermal_action = thermal_action(input.thermal_status);
    let severe_thermal = (THERMAL_SEVERE..=THERMAL_SHUTDOWN).contains(&input.thermal_status);
    let policy = if severe_thermal {
        "cooldown"
    } else if matches!(device_tier, "ultra_low_end" | "low_end") {
        "lightweight"
    } else {
        "balanced"
    };

    let mut recommendations = Vec::with_capacity(4);
    if matches!(device_tier, "ultra_low_end" | "low_end") {
        recommendations.push(
            "Use a lightweight profile and avoid indiscriminate background-process killing.".to_owned(),
        );
    } else {
        recommendations.push(
            "Keep monitoring lightweight; collecting more metrics does not create more FPS.".to_owned(),
        );
    }

    if severe_thermal {
        recommendations.push(
            "Android reports a severe or higher thermal state. Stop optional performance work and allow the device to cool.".to_owned(),
        );
    }
    if input.power_save_mode {
        recommendations.push(
            "Android Battery Saver is active. The system may prioritize power efficiency over sustained performance.".to_owned(),
        );
    }
    if input.sustained_performance_supported {
        recommendations.push(
            "This device reports sustained-performance-mode support; Brex Booster has not activated or changed that mode.".to_owned(),
        );
    }
    if input.api_level < 29 {
        recommendations.push(
            "This Android version does not expose the modern public thermal-status API.".to_owned(),
        );
    }
    recommendations.push(
        "This milestone performs capability assessment only; no system settings have been changed.".to_owned(),
    );

    let features = vec![
        FeatureCapability {
            id: "thermal_status".to_owned(),
            status: if input.api_level >= 29 { "supported".to_owned() } else { "unavailable".to_owned() },
            detail: if input.api_level >= 29 {
                "Read-only Android thermal status is available.".to_owned()
            } else {
                "Requires Android 10 / API 29 or newer.".to_owned()
            },
        },
        FeatureCapability {
            id: "performance_hints".to_owned(),
            status: if input.api_level >= 31 { "conditional".to_owned() } else { "unavailable".to_owned() },
            detail: if input.api_level >= 31 {
                "Framework API exists; benefit is device- and workload-dependent. Not activated in this milestone.".to_owned()
            } else {
                "Requires Android 12 / API 31 or newer.".to_owned()
            },
        },
        FeatureCapability {
            id: "game_mode".to_owned(),
            status: if input.api_level >= 31 { "conditional".to_owned() } else { "unavailable".to_owned() },
            detail: "Game Mode behavior depends on device, game, and OEM support; not activated yet.".to_owned(),
        },
        FeatureCapability {
            id: "thermal_headroom".to_owned(),
            status: if input.api_level < 30 {
                "unavailable".to_owned()
            } else if input.thermal_headroom.is_finite() && input.thermal_headroom >= 0.0 {
                "supported".to_owned()
            } else {
                "conditional".to_owned()
            },
            detail: if input.api_level >= 30 {
                "Android accepts a 10-second thermal-headroom forecast request on supported devices; the first samples may be current headroom, and readings may be unavailable.".to_owned()
            } else {
                "Requires Android 11 / API 30 or newer.".to_owned()
            },
        },
        FeatureCapability {
            id: "sustained_performance_mode".to_owned(),
            status: if input.sustained_performance_supported { "supported".to_owned() } else { "not_reported".to_owned() },
            detail: "A positive result means Android reports support. A negative result is not treated as proof that another performance mode is available; Brex Booster does not enable it.".to_owned(),
        },
        FeatureCapability {
            id: "battery_saver".to_owned(),
            status: if input.power_save_mode { "active".to_owned() } else { "inactive".to_owned() },
            detail: "Reports Android's current Battery Saver state; Brex Booster does not change it.".to_owned(),
        },
    ];

    let headline = if severe_thermal {
        "Thermal caution detected"
    } else {
        "Device analysis ready"
    };

    let refresh_detail = if input.refresh_rate_hz.is_finite() && input.refresh_rate_hz > 0.0 {
        format!(" Reported display refresh: {:.1} Hz.", input.refresh_rate_hz)
    } else {
        String::new()
    };

    DeviceAssessment {
        device_tier: device_tier.to_owned(),
        policy: policy.to_owned(),
        thermal_state: thermal_state.to_owned(),
        thermal_action: thermal_action.to_owned(),
        headline: headline.to_owned(),
        summary: format!(
            "Capability assessment only. No system settings or game processes were changed. CPU logical processors detected: {}.{}",
            input.cpu_cores.max(1), refresh_detail
        ),
        ram_used_percent,
        features,
        recommendations,
    }
}

fn thermal_action(status: i32) -> &'static str {
    match status {
        0 => "normal_monitoring",
        1 => "watch_trend",
        2 => "avoid_extra_work",
        3 => "pause_optional_work",
        4..=6 => "cool_down",
        _ => "unavailable",
    }
}

fn thermal_label(status: i32) -> &'static str {
    match status {
        0 => "normal",
        1 => "light",
        2 => "moderate",
        THERMAL_SEVERE => "severe",
        THERMAL_CRITICAL => "critical",
        THERMAL_EMERGENCY => "emergency",
        THERMAL_SHUTDOWN => "shutdown",
        _ => "unknown",
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample(total_ram_mb: u32, available_ram_mb: u32, thermal_status: i32) -> DeviceInput {
        DeviceInput {
            total_ram_mb,
            available_ram_mb,
            api_level: 35,
            cpu_cores: 8,
            thermal_status,
            refresh_rate_hz: 60.0,
            thermal_headroom: 0.55,
            power_save_mode: false,
            sustained_performance_supported: false,
        }
    }

    #[test]
    fn classifies_four_gigabyte_device_as_low_end() {
        let result = assess_device(sample(4096, 2048, 0));
        assert_eq!(result.device_tier, "low_end");
        assert_eq!(result.policy, "lightweight");
        assert_eq!(result.ram_used_percent, 50);
    }

    #[test]
    fn classifies_eight_gigabyte_device_as_mid_range() {
        let result = assess_device(sample(8192, 4096, 0));
        assert_eq!(result.device_tier, "mid_range");
        assert_eq!(result.policy, "balanced");
    }

    #[test]
    fn severe_thermal_state_overrides_performance_policy() {
        let result = assess_device(sample(8192, 4096, 3));
        assert_eq!(result.policy, "cooldown");
        assert_eq!(result.thermal_state, "severe");
        assert!(result.recommendations.iter().any(|item| item.contains("cool")));
    }

    #[test]
    fn impossible_available_memory_is_clamped() {
        let result = assess_device(sample(2048, 4096, 0));
        assert_eq!(result.ram_used_percent, 0);
    }

    #[test]
    fn unknown_memory_does_not_divide_by_zero() {
        let result = assess_device(sample(0, 0, -1));
        assert_eq!(result.device_tier, "unknown");
        assert_eq!(result.ram_used_percent, 0);
        assert_eq!(result.thermal_state, "unknown");
    }
    #[test]
    fn maps_each_supported_thermal_level_to_a_conservative_action() {
        assert_eq!(assess_device(sample(4096, 2048, 0)).thermal_action, "normal_monitoring");
        assert_eq!(assess_device(sample(4096, 2048, 1)).thermal_action, "watch_trend");
        assert_eq!(assess_device(sample(4096, 2048, 2)).thermal_action, "avoid_extra_work");
        assert_eq!(assess_device(sample(4096, 2048, 3)).thermal_action, "pause_optional_work");
        assert_eq!(assess_device(sample(4096, 2048, 4)).thermal_action, "cool_down");
        assert_eq!(assess_device(sample(4096, 2048, 5)).thermal_action, "cool_down");
        assert_eq!(assess_device(sample(4096, 2048, 6)).thermal_action, "cool_down");
    }

    #[test]
    fn unknown_thermal_status_never_triggers_false_cooldown() {
        let result = assess_device(sample(4096, 2048, -1));
        assert_eq!(result.thermal_action, "unavailable");
        assert_eq!(result.policy, "lightweight");
        let future_status = assess_device(sample(4096, 2048, 7));
        assert_eq!(future_status.thermal_action, "unavailable");
        assert_eq!(future_status.policy, "lightweight");
    }

    #[test]
    fn reports_power_and_sustained_performance_capabilities_without_enabling_them() {
        let mut input = sample(8192, 4096, 0);
        input.power_save_mode = true;
        input.sustained_performance_supported = true;
        let result = assess_device(input);
        assert!(result.recommendations.iter().any(|item| item.contains("Battery Saver")));
        assert!(result.recommendations.iter().any(|item| item.contains("has not activated")));
    }

    #[test]
    fn thermal_headroom_capability_requires_a_valid_reading() {
        let supported = assess_device(sample(4096, 2048, 0));
        let supported_feature = supported.features.iter().find(|feature| feature.id == "thermal_headroom").unwrap();
        assert_eq!(supported_feature.status, "supported");

        let mut unavailable_input = sample(4096, 2048, 0);
        unavailable_input.thermal_headroom = f32::NAN;
        let unavailable = assess_device(unavailable_input);
        let unavailable_feature = unavailable.features.iter().find(|feature| feature.id == "thermal_headroom").unwrap();
        assert_eq!(unavailable_feature.status, "conditional");

        let mut old_api_input = sample(4096, 2048, 0);
        old_api_input.api_level = 29;
        let old_api = assess_device(old_api_input);
        let old_api_feature = old_api.features.iter().find(|feature| feature.id == "thermal_headroom").unwrap();
        assert_eq!(old_api_feature.status, "unavailable");
    }

}
