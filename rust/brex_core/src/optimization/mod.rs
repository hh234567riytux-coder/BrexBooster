use serde::{Deserialize, Serialize};

use crate::device::DeviceAnalysis;
use crate::errors::BrexError;
use crate::thermal::{ThermalAssessment, ThermalState};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ActionSupportStatus {
    Supported,
    RequiresShizuku,
    UnsupportedApi,
    BlockedThermal,
    InformationalOnly,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct OptimizationAction {
    pub id: String,
    pub title: String,
    pub description: String,
    pub status: ActionSupportStatus,
    pub reversible: bool,
    pub rollback_description: String,
    pub expected_effect: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct OptimizationPlan {
    pub actions: Vec<OptimizationAction>,
    pub blocked_by_thermal: bool,
    pub summary: String,
}

pub struct OptimizationPlanner;

impl OptimizationPlanner {
    /// Generates a verifiable, rollback-safe optimization plan based on real capabilities
    /// and current thermal state. Never proposes fake RAM boosts or unsafe system tweaks.
    pub fn build_plan(
        analysis: &DeviceAnalysis,
        thermal: &ThermalAssessment,
    ) -> OptimizationPlan {
        let blocked_by_thermal = thermal.state >= ThermalState::Severe;
        let mut actions = Vec::new();

        // 1. Android Game Mode (API 31+)
        actions.push(OptimizationAction {
            id: "android_game_mode".to_string(),
            title: "Android Game Mode Integration".to_string(),
            description: "Queries or requests platform Game Mode state for supported games on Android 12+.".to_string(),
            status: if blocked_by_thermal {
                ActionSupportStatus::BlockedThermal
            } else if !analysis.capabilities.game_mode_supported {
                ActionSupportStatus::UnsupportedApi
            } else if analysis.capabilities.privileged_shell_available {
                ActionSupportStatus::Supported
            } else {
                ActionSupportStatus::RequiresShizuku
            },
            reversible: true,
            rollback_description: "Reset game mode state to system default via allowlisted Game Mode command.".to_string(),
            expected_effect: "Allows Android platform to apply OEM-supported game pacing hints when available.".to_string(),
        });

        // 2. Performance Hint Manager (API 31+)
        actions.push(OptimizationAction {
            id: "performance_hint_session".to_string(),
            title: "Performance Hint Session".to_string(),
            description: "Submits target work duration hints via Android PerformanceHintManager where supported.".to_string(),
            status: if blocked_by_thermal {
                ActionSupportStatus::BlockedThermal
            } else if analysis.capabilities.performance_hint_supported {
                ActionSupportStatus::Supported
            } else {
                ActionSupportStatus::UnsupportedApi
            },
            reversible: true,
            rollback_description: "Close active PerformanceHintManager session cleanly.".to_string(),
            expected_effect: "Submits a hint to the OS scheduler; does not guarantee higher FPS.".to_string(),
        });

        // 3. Lightweight Monitoring Mode
        actions.push(OptimizationAction {
            id: "lightweight_monitoring".to_string(),
            title: "Reduced Monitoring Overhead".to_string(),
            description: "Switches Brex Booster to minimal event-driven updates before launching a game.".to_string(),
            status: ActionSupportStatus::Supported,
            reversible: true,
            rollback_description: "Restore normal foreground refresh cadence when returning to dashboard.".to_string(),
            expected_effect: "Reduces Brex Booster CPU and memory footprint during gameplay.".to_string(),
        });

        // 4. Thermal Guard (Informational / Safety Policy)
        actions.push(OptimizationAction {
            id: "thermal_guard_monitor".to_string(),
            title: "Thermal Guard Safety Policy".to_string(),
            description: "Monitors Android thermal status and pauses optional operations at SEVERE or higher.".to_string(),
            status: ActionSupportStatus::InformationalOnly,
            reversible: false,
            rollback_description: "Safety guardrail stays active and cannot be disabled.".to_string(),
            expected_effect: "Prevents Brex Booster from adding load when the device is hot.".to_string(),
        });

        let summary = if blocked_by_thermal {
            "Thermal guard paused optional performance actions due to elevated device temperature."
                .to_string()
        } else {
            format!(
                "Generated {} transparent action(s) tailored to {:?} hardware.",
                actions.len(),
                analysis.tier
            )
        };

        OptimizationPlan {
            actions,
            blocked_by_thermal,
            summary,
        }
    }
}

pub struct OptimizationValidator;

impl OptimizationValidator {
    /// Strict allowlist check so no arbitrary shell action IDs can be executed.
    const ALLOWED_ACTION_IDS: &'static [&'static str] = &[
        "android_game_mode",
        "performance_hint_session",
        "lightweight_monitoring",
    ];

    pub fn validate_action_id(action_id: &str) -> Result<(), BrexError> {
        if Self::ALLOWED_ACTION_IDS.contains(&action_id) {
            Ok(())
        } else {
            Err(BrexError::invalid_input(format!(
                "Action '{action_id}' is not on the explicit Brex Booster allowlist"
            )))
        }
    }
}
