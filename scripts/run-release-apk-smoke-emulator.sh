#!/usr/bin/env bash
set -euo pipefail

api="35"
declare -a apks=()
unsigned_apk=""
await_run=false
# Only the isolated run-local artifact reader needs a token. Do not pass it to Android tools.
export -n GH_TOKEN 2>/dev/null || true
while (($# > 0)); do
  case "$1" in
    --api) api="${2:?missing API level}"; shift 2 ;;
    --apk) apks+=("${2:?missing APK path}"); shift 2 ;;
    --await-run-candidate) await_run=true; shift ;;
    --unsigned-apk) unsigned_apk="${2:?missing unsigned APK path}"; shift 2 ;;
    -h|--help) echo "Usage: $0 --api API (--apk APK [--apk APK ...] | --unsigned-apk APK)"; exit 0 ;;
    *) echo "Unknown argument: $1" >&2; exit 2 ;;
  esac
done
if [[ "$await_run" == true ]]; then
  [[ -z "$unsigned_apk" && ${#apks[@]} == 0 && "${GITHUB_ACTIONS:-}" == true && -n "${GH_TOKEN:-}" ]] || exit 2
elif [[ -n "$unsigned_apk" ]]; then
  (( ${#apks[@]} == 0 )) && [[ -s "$unsigned_apk" ]] || { echo "supply one unsigned candidate only" >&2; exit 2; }
else
  (( ${#apks[@]} > 0 )) || { echo "at least one APK is required" >&2; exit 2; }
fi

# Linux Actions runners provide GNU timeout; allow the same manual smoke on macOS.
bounded() {
  local seconds="$1"
  shift
  if command -v timeout >/dev/null 2>&1; then
    timeout -k 1 "$seconds" "$@"
  else
    python3 -c 'import subprocess, sys
try:
    sys.exit(subprocess.run(sys.argv[2:], timeout=float(sys.argv[1])).returncode)
except subprocess.TimeoutExpired:
    sys.exit(124)' "$seconds" "$@"
  fi
}

sdk_root="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[[ -n "$sdk_root" ]] || { echo "ANDROID_HOME or ANDROID_SDK_ROOT is required" >&2; exit 2; }
avdmanager_bin="$sdk_root/cmdline-tools/latest/bin/avdmanager"
emulator_bin="$sdk_root/emulator/emulator"
adb_bin="${ADB:-$sdk_root/platform-tools/adb}"
[[ -x "$avdmanager_bin" && -x "$emulator_bin" && -x "$adb_bin" ]] || { echo "Android tools are incomplete" >&2; exit 2; }
case "$(uname -m)" in
  arm64|aarch64) abi="arm64-v8a" ;;
  x86_64|amd64) abi="x86_64" ;;
  *) echo "unsupported host architecture: $(uname -m)" >&2; exit 2 ;;
esac
image="system-images;android-${api};google_apis;${abi}"
"$sdk_root/cmdline-tools/latest/bin/sdkmanager" --list_installed 2>/dev/null | grep -Fq "$image" || { echo "missing system image: $image" >&2; exit 2; }

smoke_root="$(mktemp -d "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/gkd-release-smoke.XXXXXX")"
avd_name="gkd_release_smoke_${api}_$$"
avd_path="$smoke_root/avd"
port=5560
cleanup() {
  local exit_status=$?
  set +e
  if [[ -n "${serial:-}" && -x "${adb_bin:-}" ]]; then
    bounded 10 "$adb_bin" -s "$serial" emu kill >/dev/null 2>&1 || true
  fi
  if [[ -n "${emulator_pid:-}" ]]; then
    kill "$emulator_pid" >/dev/null 2>&1 || true
    for _ in {1..10}; do
      kill -0 "$emulator_pid" >/dev/null 2>&1 || break
      sleep 1
    done
    kill -KILL "$emulator_pid" >/dev/null 2>&1 || true
    wait "$emulator_pid" >/dev/null 2>&1 || true
  fi
  for _ in {1..10}; do
    [[ ! -e "$smoke_root" ]] && break
    rm -rf -- "$smoke_root" >/dev/null 2>&1 || true
    [[ ! -e "$smoke_root" ]] && break
    sleep 1
  done
  if [[ -e "$smoke_root" ]]; then
    echo "warning: unable to remove temporary smoke directory: $smoke_root" >&2
  fi
  return "$exit_status"
}
trap cleanup EXIT
avd_start=$SECONDS
mkdir -p "$avd_path"
printf 'no\n' | ANDROID_AVD_HOME="$smoke_root" "$avdmanager_bin" create avd --force --name "$avd_name" --package "$image" --device "pixel_6" --path "$avd_path" >/dev/null
SWIPEGAP_EMULATOR_GPU="${SWIPEGAP_EMULATOR_GPU:-swiftshader_indirect}"
declare -a emulator_gpu_args=(-gpu "$SWIPEGAP_EMULATOR_GPU")
if [[ "$SWIPEGAP_EMULATOR_GPU" == "swangle" ]]; then
  emulator_gpu_args+=(-feature -Vulkan)
fi
ANDROID_AVD_HOME="$smoke_root" "$emulator_bin" -avd "$avd_name" -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data "${emulator_gpu_args[@]}" -port "$port" >"$smoke_root/emulator.log" 2>&1 &
emulator_pid=$!
serial="emulator-$port"
echo "smoke-stage avd-create elapsed_s=$((SECONDS - avd_start))"
boot_start=$SECONDS
sign_test_copy() {
  local sign_start=$SECONDS
  # The emulator boots asynchronously on this runner while preparing its disposable APK.
  # Never sign or install a production APK; this is a disposable test copy.
  key="$smoke_root/smoke.jks"
  keytool -genkeypair -keystore "$key" -alias smoke -keyalg RSA -validity 2 \
    -dname CN=Smoke -storepass android -keypass android
  signer="$(find "$sdk_root/build-tools" -name apksigner | sort -V | tail -1)"
  "$signer" sign --ks "$key" --ks-pass pass:android --out "$smoke_root/smoke.apk" "$unsigned_apk"
  "$signer" verify "$smoke_root/smoke.apk"
  rm -f -- "$key"
  apks+=("$smoke_root/smoke.apk")
  echo "smoke-stage sign-test-copy elapsed_s=$((SECONDS - sign_start))"
}
if [[ -n "$unsigned_apk" ]]; then sign_test_copy; fi
ready_failure() {
  echo "smoke-stage $1 failed elapsed_since_launch_s=$((SECONDS - boot_start))" >&2
  bounded 16 python3 "$(dirname "$0")/smoke-diagnostics.py" "$adb_bin" "$serial" io.github.wskeei.swipegap >&2 || true
  # Output only emulator error categories; no unbounded guest logs or raw intents.
  grep -Eio 'PANIC|out of memory|failed to initialize KVM|could not access KVM|segmentation fault' \
    "$smoke_root/emulator.log" | sort | uniq -c | head -8 >&2 || true
  exit 1
}
device_deadline=$((boot_start + 90))
while ! bounded 3 "$adb_bin" -s "$serial" get-state >/dev/null 2>&1; do
  kill -0 "$emulator_pid" 2>/dev/null && (( SECONDS < device_deadline )) || ready_failure adb-ready
  sleep 1
done
echo "smoke-stage adb-ready elapsed_since_launch_s=$((SECONDS - boot_start))"
boot_deadline=$((SECONDS + 180))
until [[ "$(bounded 3 "$adb_bin" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == "1" ]]; do
  kill -0 "$emulator_pid" 2>/dev/null && (( SECONDS < boot_deadline )) || ready_failure boot-completed
  sleep 2
done
echo "smoke-stage boot-completed elapsed_since_launch_s=$((SECONDS - boot_start))"
if [[ "$await_run" == true ]]; then
  # Cold boot and SDK preparation ran on this dedicated runner during R8.
  # Keep the original (clean) emulator and validate only an immutable artifact
  # from this run's successful candidate job. The final gate also checks its ID.
  bounded 5 "$adb_bin" -s "$serial" shell svc power stayon true
  rendezvous_start=$SECONDS
  GH_TOKEN="$GH_TOKEN" python3 "$(dirname "$0")/ci_candidate.py" receive-smoke
  unset GH_TOKEN
  echo "smoke-stage producer-rendezvous elapsed_s=$((SECONDS - rendezvous_start))"
  unsigned_apk=candidate.apk
  sign_test_copy
fi
for apk in "${apks[@]}"; do
  bash "$(dirname "$0")/smoke-test-release-apk.sh" --apk "$apk" --serial "$serial"
  if [[ "${SWIPEGAP_BILINGUAL_SMOKE:-0}" == "1" ]]; then
    python3 "$(dirname "$0")/smoke-test-bilingual.py" --adb "$adb_bin" --serial "$serial"
  fi
done
