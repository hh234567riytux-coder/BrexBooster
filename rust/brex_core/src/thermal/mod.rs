use serde::{Deserialize, Serialize};

/// Mirrors Android PowerManager thermal severity without inventing fake readings.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ThermalState {
    Normal,
    Moderate,
    Severe,
    Critical,
    Emergency,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ThermalReading {
    /// Android PowerManager thermal status integer (0 = NONE .. 6 = SHUTDOWN).
    pub android_thermal_status: Option<i32>,
    /// Thermal headroom ratio from PowerManager.getThermalHeadroom() when available.
    pub thermal_headroom: Option<f32>,
    /// Battery temperature in Celsius if exposed by ACTION_BATTERY_CHANGED.
    pub battery_temp_celsius: Option<f32>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ThermalAssessment {
    pub state: ThermalState,
    pub allow_optional_monitoring: bool,
    pub allow_optional_optimizations: bool,
    pub source_note: String,
    pub recommendation: String,
}

pub struct ThermalGuard;

impl ThermalGuard {
    /// Evaluates thermal state conservatively using real Android thermal status first,
    /// falling back to battery temperature thresholds only when API 29+ status is absent.
    pub fn evaluate(reading: &ThermalReading) -> ThermalAssessment {
        let (state, source_note) = if let Some(status) = reading.android_thermal_status {
            let mapped = match status {
                i32::MIN..=0 => ThermalState::Normal,
                1 => ThermalState::Normal,
                2 => ThermalState::Moderate,
                3 => ThermalState::Severe,
                4 => ThermalState::Critical,
                _ => ThermalState::Emergency,
            };
            (mapped, format!("Android PowerManager thermal status ({status})"))
        } else if let Some(temp) = reading.battery_temp_celsius {
            let mapped = if temp >= 48.0 {
                ThermalState::Emergency
            } else if temp >= 45.0 {
                ThermalState::Critical
            } else if temp >= 42.0 {
                ThermalState::Severe
            } else if temp >= 38.5 {
                ThermalState::Moderate
            } else {
                ThermalState::Normal
            };
            (
                mapped,
                format!("Battery temperature fallback ({temp:.1}°C); PowerManager thermal API unavailable"),
            )
        } else {
            (
                ThermalState::Normal,
                "No thermal sensor reading available on this device/API level.".to_string(),
            )
        };

        // Escalate conservatively if thermal headroom indicates imminent throttling.
        let final_state = match reading.thermal_headroom {
            Some(hr) if hr >= 1.0 && state < ThermalState::Severe => ThermalState::Severe,
            Some(hr) if hr >= 0.85 && state < ThermalState::Moderate => ThermalState::Moderate,
            _ => state,
        };

        let (allow_optional_monitoring, allow_optional_optimizations, recommendation) =
            match final_state {
                ThermalState::Normal => (
                    true,
                    true,
                    "Thermal state is normal. Standard supported profile operations are allowed.".to_string(),
                ),
                ThermalState::Moderate => (
                    true,
                    true,
                    "Device is warming up. Continue monitoring thermal trends and avoid unnecessary polling.".to_string(),
                ),
                ThermalState::Severe => (
                    false,
                    false,
                    "Severe thermal state detected. Optional monitoring and performance operations paused to respect OEM thermal management.".to_string(),
                ),
                ThermalState::Critical => (
                    false,
                    false,
                    "Critical thermal state. Stop all optional operations immediately and allow the device to cool down.".to_string(),
                ),
                ThermalState::Emergency => (
                    false,
                    false,
                    "Emergency thermal state. No further modifications allowed.".to_string(),
                ),
            };

        ThermalAssessment {
            state: final_state,
            allow_optional_monitoring,
            allow_optional_optimizations,
            source_note,
            recommendation,
        }
    }
}
