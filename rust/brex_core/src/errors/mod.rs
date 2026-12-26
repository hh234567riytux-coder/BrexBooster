use serde::{Deserialize, Serialize};
use std::fmt;

/// Structured error codes returned across the versioned JNI boundary.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ErrorCode {
    InvalidInput,
    InvalidJson,
    UnsupportedApiLevel,
    UnsupportedCapability,
    ThermalSafetyBlocked,
    PrivilegeRequired,
    InternalPanic,
}

/// Structured error payload safe for serialization over JNI.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct BrexError {
    pub code: ErrorCode,
    pub message: String,
}

impl BrexError {
    pub fn new(code: ErrorCode, message: impl Into<String>) -> Self {
        Self {
            code,
            message: message.into(),
        }
    }

    pub fn invalid_input(message: impl Into<String>) -> Self {
        Self::new(ErrorCode::InvalidInput, message)
    }

    pub fn invalid_json(message: impl Into<String>) -> Self {
        Self::new(ErrorCode::InvalidJson, message)
    }

    pub fn internal_panic(message: impl Into<String>) -> Self {
        Self::new(ErrorCode::InternalPanic, message)
    }
}

impl fmt::Display for BrexError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "[{:?}] {}", self.code, self.message)
    }
}

impl std::error::Error for BrexError {}

/// Standard versioned envelope returned by every JNI entrypoint.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BridgeEnvelope<T> {
    pub bridge_version: u32,
    pub ok: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub data: Option<T>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub error: Option<BrexError>,
}

impl<T> BridgeEnvelope<T> {
    pub fn success(bridge_version: u32, data: T) -> Self {
        Self {
            bridge_version,
            ok: true,
            data: Some(data),
            error: None,
        }
    }

    pub fn failure(bridge_version: u32, error: BrexError) -> Self {
        Self {
            bridge_version,
            ok: false,
            data: None,
            error: Some(error),
        }
    }
}
