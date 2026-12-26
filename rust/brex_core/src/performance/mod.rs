use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum GameProfileId {
    Codm,
    Mlbb,
    MinecraftBedrock,
    Generic,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PerformanceProfile {
    pub id: GameProfileId,
    pub display_name: String,
    pub priorities: Vec<String>,
    pub prefer_thermal_stability: bool,
    pub prefer_frame_pacing: bool,
    pub notes: String,
}

pub struct PerformanceProfileEngine;

impl PerformanceProfileEngine {
    pub fn profile_for(id: GameProfileId) -> PerformanceProfile {
        match id {
            GameProfileId::Codm => PerformanceProfile {
                id,
                display_name: "Call of Duty: Mobile".to_string(),
                priorities: vec![
                    "Frame pacing".to_string(),
                    "Thermal stability".to_string(),
                    "Battery monitoring".to_string(),
                    "Background workload awareness".to_string(),
                    "Supported Android Game Mode".to_string(),
                ],
                prefer_thermal_stability: true,
                prefer_frame_pacing: true,
                notes: "Does not modify game files or anti-cheat behavior.".to_string(),
            },
            GameProfileId::Mlbb => PerformanceProfile {
                id,
                display_name: "Mobile Legends: Bang Bang".to_string(),
                priorities: vec![
                    "Consistent frame delivery".to_string(),
                    "Thermal monitoring".to_string(),
                    "Network latency diagnostics".to_string(),
                    "Background workload awareness".to_string(),
                ],
                prefer_thermal_stability: true,
                prefer_frame_pacing: true,
                notes: "Latency diagnostics are informational and cannot alter server distance.".to_string(),
            },
            GameProfileId::MinecraftBedrock => PerformanceProfile {
                id,
                display_name: "Minecraft Bedrock".to_string(),
                priorities: vec![
                    "Memory pressure awareness".to_string(),
                    "Thermal stability".to_string(),
                    "Display refresh-rate awareness".to_string(),
                    "Rendering stability".to_string(),
                ],
                prefer_thermal_stability: true,
                prefer_frame_pacing: true,
                notes: "Memory pressure guidance leaves Android LMK intact.".to_string(),
            },
            GameProfileId::Generic => PerformanceProfile {
                id,
                display_name: "Balanced Gaming".to_string(),
                priorities: vec![
                    "Thermal stability".to_string(),
                    "Memory awareness".to_string(),
                    "Battery monitoring".to_string(),
                ],
                prefer_thermal_stability: true,
                prefer_frame_pacing: false,
                notes: "Conservative defaults applied across unsupported or unlisted games.".to_string(),
            },
        }
    }
}
