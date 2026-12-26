use serde::Serialize;

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct DeviceInput {
    pub total_ram_mb: u32,
    pub available_ram_mb: u32,
    pub api_level: u32,
    pub cpu_cores: u32,
    /// Android PowerManager thermal status: 0..=6; -1 means unavailable.
    pub thermal_status: i32,
    pub refresh_rate_hz: f32,
    /// Android 10-second thermal-headroom forecast; NaN means unavailable.
    pub thermal_headroom: f32,
    pub power_save_mode: bool,
    pub sustained_performance_supported: bool,
}

#[derive(Clone, Debug, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct FeatureCapability {
    pub id: String,
    pub status: String,
    pub detail: String,
}

#[derive(Clone, Debug, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct DeviceAssessment {
    pub device_tier: String,
    pub policy: String,
    pub thermal_state: String,
    pub thermal_action: String,
    pub headline: String,
    pub summary: String,
    pub ram_used_percent: u8,
    pub features: Vec<FeatureCapability>,
    pub recommendations: Vec<String>,
}
