#!/usr/bin/env bash
set -euo pipefail

BUNDLE_DIR="${1:-$(cd "$(dirname "$0")/.." && pwd)/build/bundle/motoa1000}"
PKG="org.qembian.motoa1000"
REMOTE_DIR="files/devices/motoa1000"

if [[ ! -f "$BUNDLE_DIR/flash.img" ]]; then
  echo "error: $BUNDLE_DIR/flash.img not found. Run make_bundle.py first." >&2
  exit 1
fi

echo "Creating $REMOTE_DIR inside $PKG..."
adb shell run-as "$PKG" mkdir -p "$REMOTE_DIR"

for f in flash.img ROM.bin args.txt; do
  if [[ -f "$BUNDLE_DIR/$f" ]]; then
    echo "Pushing $f..."
    adb push "$BUNDLE_DIR/$f" "/data/local/tmp/motoa1000_$f"
    adb shell "run-as $PKG cp /data/local/tmp/motoa1000_$f $REMOTE_DIR/$f"
    adb shell rm -f "/data/local/tmp/motoa1000_$f"
  fi
done

echo "Done. Launch Motorola A1000 (qembian) on your Android device."
