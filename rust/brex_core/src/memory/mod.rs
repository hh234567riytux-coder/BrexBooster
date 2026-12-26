use serde::{Deserialize, Serialize};

use crate::errors::BrexError;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum MemoryPressure {
    Low,
    Moderate,
    High,
    Critical,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct MemorySnapshot {
    pub total_ram_mb: u64,
    pub available_ram_mb: u64,
    pub system_low_memory: bool,
    pub app_pss_mb: Option<f32>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct MemoryAssessment {
    pub used_ram_mb: u64,
    pub used_percent: f32,
    pub pressure: MemoryPressure,
    pub within_app_budget: Option<bool>,
    pub explanation: String,
}

pub struct MemoryIntelligence;

impl MemoryIntelligence {
    pub const TARGET_IDLE_APP_RAM_MB: f32 = 60.0;

    /// Evaluates RAM pressure honestly without claiming to kill processes or bypass Android LMK.
    pub fn evaluate(snapshot: &MemorySnapshot) -> Result<MemoryAssessment, BrexError> {
        if snapshot.total_ram_mb == 0 {
            return Err(BrexError::invalid_input("total_ram_mb must be greater than 0"));
        }
        if snapshot.available_ram_mb > snapshot.total_ram_mb {
            return Err(BrexError::invalid_input(
                "available_ram_mb cannot exceed total_ram_mb",
            ));
        }

        let used_ram_mb = snapshot.total_ram_mb.saturating_sub(snapshot.available_ram_mb);
        let used_percent = ((used_ram_mb as f64 / snapshot.total_ram_mb as f64) * 100.0) as f32;

        let pressure = if snapshot.system_low_memory || used_percent >= 92.0 || snapshot.available_ram_mb < 350 {
            MemoryPressure::Critical
        } else if used_percent >= 82.0 || snapshot.available_ram_mb < 700 {
            MemoryPressure::High
        } else if used_percent >= 68.0 {
            MemoryPressure::Moderate
        } else {
            MemoryPressure::Low
        };

        let within_app_budget = snapshot.app_pss_mb.map(|pss| pss <= Self::TARGET_IDLE_APP_RAM_MB);

        let explanation = match pressure {
            MemoryPressure::Low => {
                "Memory headroom is healthy. Android's Low Memory Killer (LMK) requires no manual intervention."
            }
            MemoryPressure::Moderate => {
                "Moderate memory usage. Keep Brex Booster monitoring lightweight; Android manages cached processes automatically."
            }
            MemoryPressure::High => {
                "High memory pressure. Consider closing heavy user-opened apps manually before launching a game. Brex Booster will not indiscriminately force-stop apps."
            }
            MemoryPressure::Critical => {
                "Critical memory pressure reported. Avoid extra background monitoring; let Android LMK reclaim cached memory safely."
            }
        }
        .to_string();

        Ok(MemoryAssessment {
            used_ram_mb,
            used_percent,
            pressure,
            within_app_budget,
            explanation,
        })
    }
}
