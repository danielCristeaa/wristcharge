#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PHONE_DIR="$SCRIPT_DIR/phone"
WEAR_DIR="$SCRIPT_DIR/wear"

usage() {
  cat <<'EOF'
Usage:
  ./store-assets/capture-screenshots.sh phone <name> [adb-serial]
  ./store-assets/capture-screenshots.sh wear  <name> [adb-serial]
  ./store-assets/capture-screenshots.sh checklist

Examples:
  ./store-assets/capture-screenshots.sh phone 01-status
  ./store-assets/capture-screenshots.sh phone 02-thresholds R5CX123456A
  ./store-assets/capture-screenshots.sh wear  01-watch-home 192.168.1.50:41234

Notes:
  - Phone screenshots are saved to store-assets/phone/<name>.png.
  - Wear OS screenshots are saved to store-assets/wear/<name>.png and
    automatically center-cropped to 1:1 square with alpha stripped (solid
    24-bit RGB PNG) to satisfy Google Play's strict Wear OS rules.
EOF
}

print_checklist() {
  cat <<'EOF'
Recommended Google Play Screenshots
===================================

Phone (store-assets/phone/ — upload 2 to 8 PNGs, 9:16 portrait):
  1. 01-status        Main phone screen (status + Permissions Health card)
  2. 02-thresholds    Custom low-battery thresholds + 80% high-charge toggle
  3. 03-notification  Expanded notification shade showing Low Battery alert + Snooze 30m / 1h
  4. 04-light-theme   Optional Light theme view

Wear OS (store-assets/wear/ — upload 1 to 8 PNGs; strict 1:1 square, >= 384x384, NO frames/text/alpha):
  1. 01-watch-home    Watch main screen showing battery status & active thresholds
  2. 02-watch-test    Watch scrolled view showing "Send Test Alert" button / high-charge toggle

Connected ADB devices right now:
EOF
  adb devices -l || true
}

if [[ $# -lt 1 ]]; then
  usage
  exit 1
fi

MODE="$1"

if [[ "$MODE" == "checklist" || "$MODE" == "-h" || "$MODE" == "--help" ]]; then
  print_checklist
  exit 0
fi

if [[ "$MODE" != "phone" && "$MODE" != "wear" ]]; then
  echo "Error: first argument must be 'phone', 'wear', or 'checklist'." >&2
  usage
  exit 1
fi

if [[ $# -lt 2 ]]; then
  echo "Error: missing <name> argument." >&2
  usage
  exit 1
fi

NAME="${2%.png}"
SERIAL="${3:-}"

if ! command -v adb >/dev/null 2>&1; then
  echo "Error: 'adb' not found in PATH." >&2
  exit 1
fi

ADB_ARGS=()
if [[ -n "$SERIAL" ]]; then
  ADB_ARGS=(-s "$SERIAL")
else
  # Fail cleanly if zero or multiple devices are connected without an explicit serial
  DEVICE_COUNT="$(adb devices | awk 'NR>1 && $2=="device" {count++} END {print count+0}')"
  if [[ "$DEVICE_COUNT" -eq 0 ]]; then
    echo "Error: no connected ADB devices found. Connect your phone/watch and try again." >&2
    adb devices -l >&2 || true
    exit 1
  elif [[ "$DEVICE_COUNT" -gt 1 ]]; then
    echo "Error: multiple ADB devices connected. Pass [adb-serial] as the 3rd argument:" >&2
    adb devices -l >&2
    exit 1
  fi
fi

mkdir -p "$PHONE_DIR" "$WEAR_DIR"

if [[ "$MODE" == "phone" ]]; then
  OUT_FILE="$PHONE_DIR/${NAME}.png"
  adb ${ADB_ARGS[@]+"${ADB_ARGS[@]}"} exec-out screencap -p > "$OUT_FILE"
  WIDTH="$(sips -g pixelWidth "$OUT_FILE" | awk '/pixelWidth/ {print $2}')"
  HEIGHT="$(sips -g pixelHeight "$OUT_FILE" | awk '/pixelHeight/ {print $2}')"
  echo "Saved phone screenshot: $OUT_FILE (${WIDTH}x${HEIGHT})"
  exit 0
fi

# Wear OS: capture raw, center-crop 1:1 if needed, strip alpha to 24-bit RGB PNG, validate >= 384x384
RAW_TMP="$(mktemp /tmp/wristcharge-wear-raw-XXXXXX.png)"
trap 'rm -f "$RAW_TMP"' EXIT

adb ${ADB_ARGS[@]+"${ADB_ARGS[@]}"} exec-out screencap -p > "$RAW_TMP"

WIDTH="$(sips -g pixelWidth "$RAW_TMP" | awk '/pixelWidth/ {print $2}')"
HEIGHT="$(sips -g pixelHeight "$RAW_TMP" | awk '/pixelHeight/ {print $2}')"

if [[ -z "$WIDTH" || -z "$HEIGHT" ]]; then
  echo "Error: failed to read captured screenshot dimensions." >&2
  exit 1
fi

MIN_SIDE="$WIDTH"
if [[ "$HEIGHT" -lt "$MIN_SIDE" ]]; then
  MIN_SIDE="$HEIGHT"
fi

if [[ "$MIN_SIDE" -lt 384 ]]; then
  echo "Error: Wear OS screenshot is ${WIDTH}x${HEIGHT}, below Google Play's 384x384 minimum." >&2
  exit 1
fi

OUT_FILE="$WEAR_DIR/${NAME}.png"

if command -v ffmpeg >/dev/null 2>&1; then
  # Center-crop to MIN_SIDE x MIN_SIDE and strip alpha channel (solid rgb24)
  ffmpeg -y -loglevel error -i "$RAW_TMP" \
    -vf "crop=${MIN_SIDE}:${MIN_SIDE}:(iw-${MIN_SIDE})/2:(ih-${MIN_SIDE})/2" \
    -pix_fmt rgb24 -update 1 "$OUT_FILE"
else
  # Fallback using macOS sips
  cp "$RAW_TMP" "$OUT_FILE"
  if [[ "$WIDTH" -ne "$HEIGHT" ]]; then
    sips -c "$MIN_SIDE" "$MIN_SIDE" "$OUT_FILE" >/dev/null
  fi
fi

FINAL_W="$(sips -g pixelWidth "$OUT_FILE" | awk '/pixelWidth/ {print $2}')"
FINAL_H="$(sips -g pixelHeight "$OUT_FILE" | awk '/pixelHeight/ {print $2}')"
HAS_ALPHA="$(sips -g hasAlpha "$OUT_FILE" | awk '/hasAlpha/ {print $2}')"

echo "Saved Play-compliant Wear OS screenshot: $OUT_FILE (${FINAL_W}x${FINAL_H}, hasAlpha=${HAS_ALPHA})"
echo "Reminder: Do not add watch frames, marketing text, or overlays to Wear OS screenshots."
