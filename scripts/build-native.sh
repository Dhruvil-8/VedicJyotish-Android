#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/engine"

rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk --locked || true

cargo ndk -P 26 -t arm64-v8a -t armeabi-v7a -t x86_64 build --release -p jyotish-ffi

for abi in arm64-v8a armeabi-v7a x86_64; do
  case "$abi" in
    arm64-v8a) triple="aarch64-linux-android" ;;
    armeabi-v7a) triple="armv7-linux-androideabi" ;;
    x86_64) triple="x86_64-linux-android" ;;
  esac
  mkdir -p "$ROOT/app/src/main/jniLibs/$abi"
  cp "$ROOT/engine/target/$triple/release/libjyotish_ffi.so" "$ROOT/app/src/main/jniLibs/$abi/"
done

if [ "${REGENERATE_BINDINGS:-0}" = "1" ] || [ ! -f "$ROOT/app/src/main/java/uniffi/jyotish_ffi/jyotish_ffi.kt" ]; then
  cargo run -p jyotish-ffi --bin uniffi-bindgen -- generate \
    --library "$ROOT/engine/target/aarch64-linux-android/release/libjyotish_ffi.so" \
    --language kotlin \
    --out-dir "$ROOT/engine/crates/jyotish-ffi/generated" \
    --no-format

  mkdir -p "$ROOT/app/src/main/java/uniffi/jyotish_ffi"
  cp "$ROOT/engine/crates/jyotish-ffi/generated/uniffi/jyotish_ffi/"*.kt \
     "$ROOT/app/src/main/java/uniffi/jyotish_ffi/"
fi
