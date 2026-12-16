#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
DIST_DIR="${REPO_ROOT}/dist"

# Prefer Java 21 (SDKMAN Zulu 21) for AGP 8.7.x compatibility.
if [[ -d "${HOME}/.sdkman/candidates/java/21-zulu" ]]; then
  export JAVA_HOME="${HOME}/.sdkman/candidates/java/21-zulu"
  export PATH="${JAVA_HOME}/bin:${PATH}"
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
mkdir -p "$DIST_DIR"

if [[ ! -x "${SDK_DIR}/cmdline-tools/latest/bin/sdkmanager" ]]; then
  echo "==> Installing Android command-line tools into ${SDK_DIR}..."
  mkdir -p "${SDK_DIR}/cmdline-tools"
  tmp_zip="$(mktemp -t android-cmdline.XXXXXX.zip)"
  tmp_dir="$(mktemp -d -t android-cmdline.XXXXXX)"
  curl -fsSL "https://dl.google.com/android/repository/commandlinetools-mac-11076708_latest.zip" -o "$tmp_zip"
  unzip -q "$tmp_zip" -d "$tmp_dir"
  mv "${tmp_dir}/cmdline-tools" "${SDK_DIR}/cmdline-tools/latest"
  rm -rf "$tmp_zip" "$tmp_dir"
fi

export PATH="${SDK_DIR}/cmdline-tools/latest/bin:${SDK_DIR}/platform-tools:${PATH}"

if [[ ! -d "${SDK_DIR}/platforms/android-34" ]] || [[ ! -d "${SDK_DIR}/build-tools/34.0.0" ]]; then
  echo "==> Installing Android API 34 platform & build-tools..."
  set +o pipefail
  yes | sdkmanager --sdk_root="$SDK_DIR" --licenses >/dev/null 2>&1 || true
  set -o pipefail
  sdkmanager --sdk_root="$SDK_DIR" "platforms;android-34" "build-tools;34.0.0"
fi

cd "$REPO_ROOT"
echo "==> Running unit tests & assembling debug APK..."
if ./gradlew --version >/dev/null 2>&1; then
  ./gradlew --no-daemon testDebugUnitTest assembleDebug
else
  GRADLE_CACHE="${HOME}/.cache/zmk-flasher/gradle-8.11.1"
  if [[ ! -x "${GRADLE_CACHE}/bin/gradle" ]]; then
    echo "==> Downloading Gradle 8.11.1 via curl..."
    mkdir -p "$(dirname "$GRADLE_CACHE")"
    tmp_zip="$(mktemp -t gradle.XXXXXX.zip)"
    curl -fsSL "https://services.gradle.org/distributions/gradle-8.11.1-bin.zip" -o "$tmp_zip"
    unzip -q "$tmp_zip" -d "$(dirname "$GRADLE_CACHE")"
    rm -f "$tmp_zip"
  fi
  "${GRADLE_CACHE}/bin/gradle" --no-daemon testDebugUnitTest assembleDebug
fi

cp "${REPO_ROOT}/app/build/outputs/apk/debug/app-debug.apk" "${DIST_DIR}/zmk-flasher.apk"
echo "==> Built ${DIST_DIR}/zmk-flasher.apk ($(stat -f%z "${DIST_DIR}/zmk-flasher.apk") bytes)"
