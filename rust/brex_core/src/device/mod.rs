use serde::{Deserialize, Serialize};
use std::borrow::Cow;

use crate::errors::BrexError;

/// Hardware tier derived from physical RAM and CPU architecture.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum HardwareTier {
    /// <= 2.5 GB physical RAM. Minimal overhead, no persistent monitoring.
    UltraLowEnd,
    /// > 2.5 GB and <= 4.5 GB physical RAM (e.g., Galaxy Tab A8 4 GB).
    LowEnd,
    /// > 4.5 GB and <= 9.0 GB physical RAM (e.g., Honor X6c 8 GB).
    MidRange,
    /// > 9.0 GB physical RAM.
    HighEnd,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum SocVendor {
    Qualcomm,
    MediaTek,
    Unisoc,
    SamsungExynos,
    GoogleTensor,
    Unknown,
}

/// Raw snapshot collected by the Kotlin Android layer.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DeviceSnapshot {
    pub manufacturer: String,
    pub model: String,
    pub api_level: u32,
    pub primary_abi: String,
    pub cpu_cores: u32,
    pub total_ram_mb: u64,
    pub available_ram_mb: u64,
    pub low_ram_flag: bool,
    pub soc_model: Option<String>,
    pub gpu_renderer: Option<String>,
    pub max_refresh_rate_hz: f32,
    pub current_refresh_rate_hz: f32,
    pub has_thermal_api: bool,
    pub has_game_mode_api: bool,
    pub has_performance_hint_api: bool,
    pub shizuku_available: bool,
    pub shizuku_granted: bool,
    pub battery_percent: Option<u8>,
    pub battery_temp_celsius: Option<f32>,
}

/// Evaluated capability flags derived honestly from API level and runtime probes.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CapabilityReport {
    pub thermal_status_supported: bool,
    pub thermal_headroom_supported: bool,
    pub game_mode_supported: bool,
    pub performance_hint_supported: bool,
    pub high_refresh_rate_supported: bool,
    pub privileged_shell_available: bool,
    pub sixty_four_bit: bool,
    pub notes: Vec<Cow<'static, str>>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DeviceAnalysis {
    pub tier: HardwareTier,
    pub soc_vendor: SocVendor,
    pub ram_utilization_percent: f32,
    pub capabilities: CapabilityReport,
    pub recommended_polling_interval_ms: u64,
    pub allow_background_monitor: bool,
}

/// Zero-allocation ASCII case-insensitive substring search for low-end hot paths.
#[inline]
fn contains_ascii_ci(haystack: &str, needle: &[u8]) -> bool {
    let bytes = haystack.as_bytes();
    if needle.is_empty() || needle.len() > bytes.len() {
        return false;
    }
    bytes
        .windows(needle.len())
        .any(|window| window.eq_ignore_ascii_case(needle))
}

#[inline]
fn any_field_contains_ci(fields: &[&str], needles: &[&[u8]]) -> bool {
    fields
        .iter()
        .any(|field| needles.iter().any(|needle| contains_ascii_ci(field, needle)))
}

pub struct DeviceAnalyzer;

impl DeviceAnalyzer {
    pub fn validate(snapshot: &DeviceSnapshot) -> Result<(), BrexError> {
        if snapshot.total_ram_mb == 0 {
            return Err(BrexError::invalid_input("total_ram_mb must be greater than 0"));
        }
        if snapshot.available_ram_mb > snapshot.total_ram_mb {
            return Err(BrexError::invalid_input(
                "available_ram_mb cannot exceed total_ram_mb",
            ));
        }
        if snapshot.cpu_cores == 0 {
            return Err(BrexError::invalid_input("cpu_cores must be greater than 0"));
        }
        if snapshot.api_level < 26 {
            return Err(BrexError::new(
                crate::errors::ErrorCode::UnsupportedApiLevel,
                format!("Android API {} is below minimum supported API 26", snapshot.api_level),
            ));
        }
        if let Some(pct) = snapshot.battery_percent {
            if pct > 100 {
                return Err(BrexError::invalid_input(
                    "battery_percent must be between 0 and 100",
                ));
            }
        }
        Ok(())
    }

    /// Zero-allocation SoC vendor detection across model, GPU, and manufacturer fields.
    pub fn detect_soc_vendor(snapshot: &DeviceSnapshot) -> SocVendor {
        let fields = [
            snapshot.soc_model.as_deref().unwrap_or(""),
            snapshot.gpu_renderer.as_deref().unwrap_or(""),
            snapshot.manufacturer.as_str(),
        ];

        if any_field_contains_ci(&fields, &[b"unisoc", b"spreadtrum", b"t618", b"ums"]) {
            SocVendor::Unisoc
        } else if any_field_contains_ci(&fields, &[b"mediatek", b"helio", b"dimensity", b"mt6", b"mt8"]) {
            SocVendor::MediaTek
        } else if any_field_contains_ci(&fields, &[b"qualcomm", b"snapdragon", b"adreno", b"sm"]) {
            SocVendor::Qualcomm
        } else if any_field_contains_ci(&fields, &[b"exynos", b"s5e"]) {
            SocVendor::SamsungExynos
        } else if any_field_contains_ci(&fields, &[b"tensor"]) {
            SocVendor::GoogleTensor
        } else {
            SocVendor::Unknown
        }
    }

    #[inline]
    pub fn classify_tier(total_ram_mb: u64, low_ram_flag: bool) -> HardwareTier {
        if low_ram_flag || total_ram_mb <= 2560 {
            HardwareTier::UltraLowEnd
        } else if total_ram_mb <= 4608 {
            HardwareTier::LowEnd
        } else if total_ram_mb <= 9216 {
            HardwareTier::MidRange
        } else {
            HardwareTier::HighEnd
        }
    }

    pub fn analyze(snapshot: &DeviceSnapshot) -> Result<DeviceAnalysis, BrexError> {
        Self::validate(snapshot)?;

        let tier = Self::classify_tier(snapshot.total_ram_mb, snapshot.low_ram_flag);
        let soc_vendor = Self::detect_soc_vendor(snapshot);
        let used_ram = snapshot.total_ram_mb.saturating_sub(snapshot.available_ram_mb);
        let ram_utilization_percent = ((used_ram as f64 / snapshot.total_ram_mb as f64) * 100.0) as f32;

        let mut notes = Vec::with_capacity(4);
        let thermal_status_supported = snapshot.api_level >= 29 && snapshot.has_thermal_api;
        let thermal_headroom_supported = snapshot.api_level >= 30 && snapshot.has_thermal_api;
        let game_mode_supported = snapshot.api_level >= 31 && snapshot.has_game_mode_api;
        let performance_hint_supported =
            snapshot.api_level >= 31 && snapshot.has_performance_hint_api;

        if !thermal_status_supported {
            notes.push(Cow::Borrowed(
                "PowerManager thermal status requires Android 10 (API 29)+; falling back to battery temperature only.",
            ));
        }
        if !game_mode_supported {
            notes.push(Cow::Borrowed(
                "Android Game Mode API requires Android 12 (API 31)+.",
            ));
        }
        if !performance_hint_supported {
            notes.push(Cow::Borrowed(
                "PerformanceHintManager requires Android 12 (API 31)+.",
            ));
        }
        if !snapshot.shizuku_granted {
            notes.push(Cow::Borrowed(
                "Shizuku permission not granted; privileged allowlisted commands remain disabled.",
            ));
        }

        let (recommended_polling_interval_ms, allow_background_monitor) = match tier {
            HardwareTier::UltraLowEnd => (0, false),
            HardwareTier::LowEnd => (5_000, false),
            HardwareTier::MidRange => (3_000, true),
            HardwareTier::HighEnd => (2_000, true),
        };

        Ok(DeviceAnalysis {
            tier,
            soc_vendor,
            ram_utilization_percent,
            capabilities: CapabilityReport {
                thermal_status_supported,
                thermal_headroom_supported,
                game_mode_supported,
                performance_hint_supported,
                high_refresh_rate_supported: snapshot.max_refresh_rate_hz >= 89.0,
                privileged_shell_available: snapshot.shizuku_available && snapshot.shizuku_granted,
                sixty_four_bit: contains_ascii_ci(&snapshot.primary_abi, b"64"),
                notes,
            },
            recommended_polling_interval_ms,
            allow_background_monitor,
        })
    }
}
