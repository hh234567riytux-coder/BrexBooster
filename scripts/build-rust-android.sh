#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUST_DIR="$ROOT_DIR/rust/brex-core"
JNI_LIBS_DIR="$ROOT_DIR/android/app/src/main/jniLibs"

if ! command -v cargo >/dev/null 2>&1; then
  echo "ERROR: Cargo is not installed. Install the stable Rust toolchain first." >&2
  exit 1
fi
if ! cargo ndk --version >/dev/null 2>&1; then
  echo "ERROR: cargo-ndk is missing. Install it with: cargo install cargo-ndk" >&2
  exit 1
fi
if [[ -z "${ANDROID_NDK_HOME:-}" && -z "${ANDROID_NDK_ROOT:-}" ]]; then
  echo "WARNING: ANDROID_NDK_HOME / ANDROID_NDK_ROOT is not set. cargo-ndk may still find the NDK through the Android SDK." >&2
fi

mkdir -p "$JNI_LIBS_DIR"
cd "$RUST_DIR"
cargo ndk \
  -t arm64-v8a \
  -t armeabi-v7a \
  -t x86 \
  -t x86_64 \
  -o "$JNI_LIBS_DIR" \
  build --release

echo "Rust Android libraries generated under: $JNI_LIBS_DIR"
