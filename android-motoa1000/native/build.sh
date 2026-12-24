#!/usr/bin/env bash
set -euo pipefail

# Build stub/template for libqemu-motoa1000.so (arm64-v8a) using Android NDK.
# Requires:
#   - Android NDK r28c+ (ANDROID_NDK_HOME or ~/Android/Sdk/ndk/<ver>)
#   - Cloned Florin9doi/qembian fork (QEMBIAN_DIR, defaults to ../../qembian_ref)

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
APP_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
QEMBIAN_DIR="${QEMBIAN_DIR:-$APP_DIR/../qembian_ref}"
NDK="${ANDROID_NDK_HOME:-}"

if [[ -z "$NDK" && -d "$HOME/Android/Sdk/ndk" ]]; then
  NDK="$(find "$HOME/Android/Sdk/ndk" -maxdepth 1 -mindepth 1 -type d | sort -V | tail -n 1)"
fi

if [[ -z "$NDK" || ! -d "$NDK" ]]; then
  echo "error: Android NDK not found. Set ANDROID_NDK_HOME to your NDK path." >&2
  exit 1
fi

if [[ ! -d "$QEMBIAN_DIR" ]]; then
  echo "error: qembian repository not found at $QEMBIAN_DIR." >&2
  exit 1
fi

echo "Using NDK: $NDK"
echo "Using qembian: $QEMBIAN_DIR"
echo "Target board: motoa1000 (OMAP1510 / moto_paragon.c / moto_paragon_bp.c)"
echo
echo "Follow $QEMBIAN_DIR/android/native/build.sh to cross-compile QEMU for arm64-v8a"
echo "with the motoa1000 target enabled, then copy the resulting shared library to:"
echo "  $APP_DIR/app/src/main/jniLibs/arm64-v8a/libqemu-motoa1000.so"
