use std::fs;
use std::time::Instant;

use brex_core::adaptive::AdaptiveEngine;
use brex_core::device::{DeviceAnalyzer, DeviceSnapshot};
use brex_core::memory::{MemoryIntelligence, MemorySnapshot};
use brex_core::optimization::OptimizationPlanner;
use brex_core::thermal::{ThermalGuard, ThermalReading};

fn read_meminfo() -> (u64, u64) {
    let content = fs::read_to_string("/proc/meminfo").unwrap_or_default();
    let mut total_kb = 0u64;
    let mut avail_kb = 0u64;
    for line in content.lines() {
        if let Some(rest) = line.strip_prefix("MemTotal:") {
            total_kb = rest.split_whitespace().next().and_then(|s| s.parse().ok()).unwrap_or(0);
        } else if let Some(rest) = line.strip_prefix("MemAvailable:") {
            avail_kb = rest.split_whitespace().next().and_then(|s| s.parse().ok()).unwrap_or(0);
        }
    }
    ((total_kb / 1024).max(1), (avail_kb / 1024).min((total_kb / 1024).max(1)))
}

fn read_cpu_cores() -> u32 {
    std::thread::available_parallelism()
        .map(|n| n.get() as u32)
        .unwrap_or(1)
}

fn main() {
    let (total_ram_mb, available_ram_mb) = read_meminfo();
    let cpu_cores = read_cpu_cores();
    let abi = std::env::consts::ARCH.to_string();

    let snapshot = DeviceSnapshot {
        manufacturer: "TermuxHost".to_string(),
        model: std::env::consts::OS.to_string(),
        api_level: 33,
        primary_abi: abi.clone(),
        cpu_cores,
        total_ram_mb,
        available_ram_mb,
        low_ram_flag: total_ram_mb <= 2560,
        soc_model: None,
        gpu_renderer: None,
        max_refresh_rate_hz: 60.0,
        current_refresh_rate_hz: 60.0,
        has_thermal_api: true,
        has_game_mode_api: true,
        has_performance_hint_api: true,
        shizuku_available: false,
        shizuku_granted: false,
        battery_percent: None,
        battery_temp_celsius: None,
    };

    let thermal_reading = ThermalReading {
        android_thermal_status: None,
        thermal_headroom: None,
        battery_temp_celsius: None,
    };

    let memory_snapshot = MemorySnapshot {
        total_ram_mb,
        available_ram_mb,
        system_low_memory: false,
        app_pss_mb: None,
    };

    let analysis = DeviceAnalyzer::analyze(&snapshot).expect("Device analysis failed");
    let policy = AdaptiveEngine::build_policy(&analysis);
    let thermal = ThermalGuard::evaluate(&thermal_reading);
    let memory = MemoryIntelligence::evaluate(&memory_snapshot).expect("Memory evaluation failed");
    let plan = OptimizationPlanner::build_plan(&analysis, &thermal);

    // Measure actual engine latency over 1,000 iterations on this device.
    let iterations = 1_000u32;
    let start = Instant::now();
    for _ in 0..iterations {
        let a = DeviceAnalyzer::analyze(&snapshot).unwrap();
        let _p = AdaptiveEngine::build_policy(&a);
        let t = ThermalGuard::evaluate(&thermal_reading);
        let _m = MemoryIntelligence::evaluate(&memory_snapshot).unwrap();
        let _opt = OptimizationPlanner::build_plan(&a, &t);
    }
    let elapsed_us = start.elapsed().as_micros();
    let avg_us = elapsed_us as f64 / iterations as f64;

    println!("=== BREX BOOSTER LIVE PROBE (Termux / Host) ===");
    println!("Arch / Cores : {} / {} cores", abi, cpu_cores);
    println!(
        "RAM          : {} MB total / {} MB available ({:.1}% used)",
        total_ram_mb, available_ram_mb, memory.used_percent
    );
    println!("Hardware Tier: {:?}", analysis.tier);
    println!("Adaptive Mode: {:?}", policy.mode);
    println!("Mem Pressure : {:?} — {}", memory.pressure, memory.explanation);
    println!("Thermal State: {:?} ({})", thermal.state, thermal.source_note);
    println!("Engine Speed : {:.2} us/pass avg ({} passes in {} us)", avg_us, iterations, elapsed_us);
    println!("Plan Actions :");
    for action in &plan.actions {
        println!("  - [{}] {:?}: {}", action.id, action.status, action.title);
    }
}
