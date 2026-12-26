package com.brex.booster.core.engine

data class FeatureCapability(
    val id: String,
    val status: String,
    val detail: String
)

data class DeviceAssessment(
    val deviceTier: String,
    val policy: String,
    val thermalState: String,
    val thermalAction: String,
    val headline: String,
    val summary: String,
    val ramUsedPercent: Int,
    val features: List<FeatureCapability>,
    val recommendations: List<String>,
    val engineSource: String
)
