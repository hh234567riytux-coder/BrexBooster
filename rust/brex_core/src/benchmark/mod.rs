use serde::{Deserialize, Serialize};

use crate::errors::BrexError;
use crate::thermal::ThermalState;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BenchmarkSample {
    pub label: String,
    pub duration_seconds: u32,
    pub available_ram_mb: u64,
    pub app_pss_mb: Option<f32>,
    pub thermal_state: ThermalState,
    pub battery_percent: Option<u8>,
    pub network_latency_ms: Option<f32>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BenchmarkComparison {
    pub available_ram_delta_mb: i64,
    pub app_pss_delta_mb: Option<f32>,
    pub network_latency_delta_ms: Option<f32>,
    pub comparable_conditions: bool,
    pub confidence_note: String,
}

pub struct BenchmarkAnalyzer;

impl BenchmarkAnalyzer {
    pub fn compare(
        baseline: &BenchmarkSample,
        after: &BenchmarkSample,
    ) -> Result<BenchmarkComparison, BrexError> {
        if baseline.duration_seconds == 0 || after.duration_seconds == 0 {
            return Err(BrexError::invalid_input(
                "Benchmark duration_seconds must be greater than 0",
            ));
        }

        let duration_diff = baseline.duration_seconds.abs_diff(after.duration_seconds);
        let comparable_conditions =
            duration_diff <= 10 && baseline.thermal_state == after.thermal_state;

        let available_ram_delta_mb = after.available_ram_mb as i64 - baseline.available_ram_mb as i64;
        let app_pss_delta_mb = match (baseline.app_pss_mb, after.app_pss_mb) {
            (Some(b), Some(a)) => Some(a - b),
            _ => None,
        };
        let network_latency_delta_ms = match (baseline.network_latency_ms, after.network_latency_ms) {
            (Some(b), Some(a)) => Some(a - b),
            _ => None,
        };

        let confidence_note = if comparable_conditions {
            "Comparable measurement duration and thermal state."
        } else {
            "Low comparability: test duration or thermal state differed between baseline and after samples."
        }
        .to_string();

        Ok(BenchmarkComparison {
            available_ram_delta_mb,
            app_pss_delta_mb,
            network_latency_delta_ms,
            comparable_conditions,
            confidence_note,
        })
    }
}
