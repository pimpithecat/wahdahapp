#!/usr/bin/env bash
# Runs WahdahApp's debug build in the Android emulator on this PC — the quickest way to try a
# change without a phone and without a Play release.
#
#   scripts/try-on-pc.sh              build, boot the emulator, install and open
#   scripts/try-on-pc.sh --no-build   install the APK that is already built
#   scripts/try-on-pc.sh --headless   no window (for a screenshot or a smoke run)
#   scripts/try-on-pc.sh --stop       shut the emulator down
#
# The first run creates an AVD named "wahdahapp" from the first x86_64 system image installed in
# the SDK, so nothing else has to be downloaded if Android Studio already has one. Override with
# WAHDAH_AVD=<name>, WAHDAH_IMAGE=<sdk package>, or WAHDAH_GPU=<mode, default host>.
set -euo pipefail
cd "$(dirname "$0")/.."

SDK=${ANDROID_HOME:-$HOME/Android/Sdk}
ADB=$SDK/platform-tools/adb
EMULATOR=$SDK/emulator/emulator
AVDMANAGER=$SDK/cmdline-tools/latest/bin/avdmanager
AVD=${WAHDAH_AVD:-wahdahapp}
APP_ID=com.wahdahapp.id
ACTIVITY=world.taqwa.app.MainActivity
APK=androidApp/build/outputs/apk/debug/androidApp-debug.apk
LOG=${TMPDIR:-/tmp}/wahdahapp-emulator.log

[ -x "$ADB" ] || { echo "adb not found at $ADB (set ANDROID_HOME)" >&2; exit 1; }
[ -x "$EMULATOR" ] || { echo "emulator not found at $EMULATOR (set ANDROID_HOME)" >&2; exit 1; }

build=1
headless=0
for arg in "$@"; do
    case $arg in
        --no-build) build=0 ;;
        --headless) headless=1 ;;
        --stop)
            "$ADB" -s emulator-5554 emu kill >/dev/null 2>&1 || pkill -f "qemu-system.*$AVD" || true
            echo "emulator stopped"
            exit 0
            ;;
        *) echo "unknown option: $arg" >&2; exit 2 ;;
    esac
done

# 1. Which AVD: WAHDAH_AVD if named, else this script's own "wahdahapp", else any AVD already in
#    the SDK — Android Studio usually has one, and reusing it keeps its snapshot and its boot in
#    seconds. Two directories are in play on this machine: avdmanager writes to XDG's
#    ~/.config/.android/avd, while the emulator honours ANDROID_AVD_HOME; the AVD is used from
#    whichever directory holds it, and the emulator is pointed at that directory.
avd_dirs=("${ANDROID_AVD_HOME:-}" "$HOME/.config/.android/avd" "$HOME/.android/avd")
find_avd() {
    avd_dir=""
    for d in "${avd_dirs[@]}"; do
        if [ -n "$d" ] && [ -f "$d/$1.ini" ]; then avd_dir=$d; return 0; fi
    done
    return 1
}

if [ -n "${WAHDAH_AVD:-}" ]; then
    AVD=$WAHDAH_AVD
    find_avd "$AVD" || { echo "AVD '$AVD' (WAHDAH_AVD) was not found." >&2; exit 1; }
elif find_avd wahdahapp; then
    AVD=wahdahapp
else
    AVD=""
    for d in "${avd_dirs[@]}"; do
        [ -n "$d" ] || continue
        for ini in "$d"/*.ini; do
            [ -f "$ini" ] || continue
            AVD=$(basename "$ini" .ini); avd_dir=$d; break 2
        done
    done
fi

if [ -z "$AVD" ]; then
    AVD=wahdahapp
    image=${WAHDAH_IMAGE:-$(find "$SDK/system-images" -type d -name x86_64 2>/dev/null | head -1 \
        | sed "s|$SDK/system-images/||; s|/|;|g")}
    [ -n "$image" ] || {
        echo "No x86_64 system image in $SDK/system-images." >&2
        echo "Install one in Android Studio (Device Manager › Add device) or with sdkmanager." >&2
        exit 1
    }
    echo "Creating AVD '$AVD' from $image"
    echo no | "$AVDMANAGER" create avd -n "$AVD" -k "$image" -d pixel_7 --force
    for d in "$HOME/.config/.android/avd" "$HOME/.android/avd" "${ANDROID_AVD_HOME:-}"; do
        if [ -n "$d" ] && [ -f "$d/$AVD.ini" ]; then avd_dir=$d; break; fi
    done
    [ -n "$avd_dir" ] || { echo "The AVD was created but its .ini was not found." >&2; exit 1; }
fi

# 2. Boot it, and wait for the launcher to be up rather than for the process to exist. A device
#    that is still "offline" is booting, not ready, so wait-for-device is not enough: it returns
#    on the wrong state and the guest can take ten minutes under a software GPU.
if ! "$ADB" devices | grep -q "^emulator-5554[[:space:]].*device"; then
    args=(-avd "$AVD" -no-snapshot -no-boot-anim -no-audio -gpu "${WAHDAH_GPU:-host}")
    [ "$headless" = 1 ] && args+=(-no-window)
    echo "Booting $AVD (first boot takes a minute or two, software graphics longer)…"
    ANDROID_AVD_HOME="$avd_dir" nohup "$EMULATOR" "${args[@]}" >"$LOG" 2>&1 &
    ready=0
    for _ in $(seq 1 300); do
        if [ "$("$ADB" -s emulator-5554 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
            ready=1
            break
        fi
        sleep 2
    done
    [ "$ready" = 1 ] || {
        echo "The emulator did not finish booting in ten minutes; see $LOG" >&2
        echo "Stop it with: scripts/try-on-pc.sh --stop" >&2
        exit 1
    }
fi

# 3. The debug build, unless the caller says it is already there.
if [ "$build" = 1 ]; then
    ./gradlew :androidApp:assembleDebug
fi
[ -f "$APK" ] || { echo "$APK is missing; run without --no-build" >&2; exit 1; }

# 4. Install and open. -r keeps the app's data, so a second run lands on the same state.
"$ADB" install -r "$APK"
"$ADB" shell am start -W -n "$APP_ID/$ACTIVITY" >/dev/null
echo "WahdahApp is open in the emulator."
