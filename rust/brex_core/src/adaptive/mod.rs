use serde::{Deserialize, Serialize};

use crate::device::{DeviceAnalysis, HardwareTier};

/// Adaptive operating mode chosen by the engine for the current device and thermal state.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum AdaptiveMode {
    MinimalOverhead,
    Conservative,
    Balanced,
    EnhancedHints,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AdaptivePolicy {
    pub mode: AdaptiveMode,
    pub max_concurrent_workers: usize,
    pub enable_trend_history: bool,
    pub history_capacity: usize,
    pub summary: String,
}

pub struct AdaptiveEngine;

impl AdaptiveEngine {
    pub fn build_policy(analysis: &DeviceAnalysis) -> AdaptivePolicy {
        match analysis.tier {
            HardwareTier::UltraLowEnd => AdaptivePolicy {
                mode: AdaptiveMode::MinimalOverhead,
                max_concurrent_workers: 1,
                enable_trend_history: false,
                history_capacity: 0,
                summary: "Ultra low-end profile: minimal overhead, no persistent background monitoring, conservative optimization only.".to_string(),
            },
            HardwareTier::LowEnd => AdaptivePolicy {
                mode: AdaptiveMode::Conservative,
                max_concurrent_workers: 1,
                enable_trend_history: true,
                history_capacity: 12,
                summary: "Low-end profile: lightweight event-driven monitoring, thermal awareness, and minimal memory footprint.".to_string(),
            },
            HardwareTier::MidRange => AdaptivePolicy {
                mode: AdaptiveMode::Balanced,
                max_concurrent_workers: 2,
                enable_trend_history: true,
                history_capacity: 30,
                summary: "Mid-range profile: balanced monitoring and adaptive supported hints.".to_string(),
            },
            HardwareTier::HighEnd => AdaptivePolicy {
                mode: AdaptiveMode::EnhancedHints,
                max_concurrent_workers: 2,
                enable_trend_history: true,
                history_capacity: 60,
                summary: "High-end profile: expanded monitoring, supported performance hints, and full benchmark comparison.".to_string(),
            },
        }
    }
}
