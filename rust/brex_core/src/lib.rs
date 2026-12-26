pub mod adaptive;
pub mod benchmark;
pub mod device;
pub mod errors;
pub mod memory;
pub mod optimization;
pub mod performance;
pub mod thermal;

#[cfg(feature = "jni-bridge")]
pub mod jni_bridge;

/// Increment whenever a breaking change is made to the Kotlin-Rust JSON bridge contract.
pub const NATIVE_BRIDGE_VERSION: u32 = 1;

#[cfg(test)]
mod tests {
    use super::adaptive::{AdaptiveEngine, AdaptiveMode};
    use super::benchmark::{BenchmarkAnalyzer, BenchmarkSample};
    use super::device::{DeviceAnalyzer, DeviceSnapshot, HardwareTier, SocVendor};
    use super::memory::{MemoryIntelligence, MemoryPressure, MemorySnapshot};
    use super::optimization::{ActionSupportStatus, OptimizationPlanner, OptimizationValidator};
    use super::thermal::{ThermalGuard, ThermalReading, ThermalState};

    fn galaxy_tab_a8_snapshot() -> DeviceSnapshot {
        DeviceSnapshot {
            manufacturer: "samsung".to_string(),
            model: "SM-X200".to_string(),
            api_level: 33,
            primary_abi: "arm64-v8a".to_string(),
            cpu_cores: 8,
            total_ram_mb: 3900,
            available_ram_mb: 1400,
            low_ram_flag: false,
            soc_model: Some("Unisoc T618".to_string()),
            gpu_renderer: Some("Mali-G52".to_string()),
            max_refresh_rate_hz: 60.0,
            current_refresh_rate_hz: 60.0,
            has_thermal_api: true,
            has_game_mode_api: true,
            has_performance_hint_api: true,
            shizuku_available: false,
            shizuku_granted: false,
            battery_percent: Some(72),
            battery_temp_celsius: Some(33.5),
        }
    }

    fn honor_x6c_snapshot() -> DeviceSnapshot {
        DeviceSnapshot {
            manufacturer: "HONOR".to_string(),
            model: "X6c".to_string(),
            api_level: 35,
            primary_abi: "arm64-v8a".to_string(),
            cpu_cores: 8,
            total_ram_mb: 7800,
            available_ram_mb: 4200,
            low_ram_flag: false,
            soc_model: Some("MediaTek Helio G81 Ultra".to_string()),
            gpu_renderer: Some("Mali-G52 MC2".to_string()),
            max_refresh_rate_hz: 120.0,
            current_refresh_rate_hz: 90.0,
            has_thermal_api: true,
            has_game_mode_api: true,
            has_performance_hint_api: true,
            shizuku_available: true,
            shizuku_granted: true,
            battery_percent: Some(85),
            battery_temp_celsius: Some(31.0),
        }
    }

    #[test]
    fn analyzes_galaxy_tab_a8_as_low_end_unisoc() {
        let analysis = DeviceAnalyzer::analyze(&galaxy_tab_a8_snapshot()).unwrap();
        assert_eq!(analysis.tier, HardwareTier::LowEnd);
        assert_eq!(analysis.soc_vendor, SocVendor::Unisoc);
        assert!(!analysis.allow_background_monitor);
        assert_eq!(AdaptiveEngine::build_policy(&analysis).mode, AdaptiveMode::Conservative);
    }

    #[test]
    fn analyzes_honor_x6c_as_mid_range_mediatek() {
        let analysis = DeviceAnalyzer::analyze(&honor_x6c_snapshot()).unwrap();
        assert_eq!(analysis.tier, HardwareTier::MidRange);
        assert_eq!(analysis.soc_vendor, SocVendor::MediaTek);
        assert!(analysis.capabilities.high_refresh_rate_supported);
        assert!(analysis.capabilities.privileged_shell_available);
    }

    #[test]
    fn thermal_guard_blocks_optional_ops_at_severe() {
        let assessment = ThermalGuard::evaluate(&ThermalReading {
            android_thermal_status: Some(3),
            thermal_headroom: Some(0.95),
            battery_temp_celsius: Some(43.0),
        });
        assert_eq!(assessment.state, ThermalState::Severe);
        assert!(!assessment.allow_optional_optimizations);

        let analysis = DeviceAnalyzer::analyze(&honor_x6c_snapshot()).unwrap();
        let plan = OptimizationPlanner::build_plan(&analysis, &assessment);
        assert!(plan.blocked_by_thermal);
        assert!(plan
            .actions
            .iter()
            .any(|a| a.id == "android_game_mode" && a.status == ActionSupportStatus::BlockedThermal));
    }

    #[test]
    fn memory_intelligence_flags_high_pressure_honestly() {
        let res = MemoryIntelligence::evaluate(&MemorySnapshot {
            total_ram_mb: 3900,
            available_ram_mb: 550,
            system_low_memory: false,
            app_pss_mb: Some(44.2),
        })
        .unwrap();
        assert_eq!(res.pressure, MemoryPressure::High);
        assert_eq!(res.within_app_budget, Some(true));
    }

    #[test]
    fn validator_rejects_arbitrary_action_ids() {
        assert!(OptimizationValidator::validate_action_id("android_game_mode").is_ok());
        assert!(OptimizationValidator::validate_action_id("rm -rf /").is_err());
    }

    #[test]
    fn benchmark_comparison_checks_comparability() {
        let baseline = BenchmarkSample {
            label: "before".to_string(),
            duration_seconds: 60,
            available_ram_mb: 1200,
            app_pss_mb: Some(48.0),
            thermal_state: ThermalState::Normal,
            battery_percent: Some(70),
            network_latency_ms: Some(42.0),
        };
        let after = BenchmarkSample {
            label: "after".to_string(),
            duration_seconds: 60,
            available_ram_mb: 1350,
            app_pss_mb: Some(42.5),
            thermal_state: ThermalState::Normal,
            battery_percent: Some(69),
            network_latency_ms: Some(38.0),
        };
        let cmp = BenchmarkAnalyzer::compare(&baseline, &after).unwrap();
        assert!(cmp.comparable_conditions);
        assert_eq!(cmp.available_ram_delta_mb, 150);
    }
}
