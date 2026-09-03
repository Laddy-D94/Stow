#!/usr/bin/env bash
# Idempotent Cloud Agent bootstrap for the Stow Android app.
# Prepares JDK 17 + Android SDK 35, points Gradle at the SDK, and warms the
# debug build. Safe to run repeatedly and against a snapshot that already
# contains the toolchains.
set -euo pipefail

ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
CMDLINE_TOOLS_VERSION="11076708"
PLATFORM="platforms;android-35"
BUILD_TOOLS="build-tools;35.0.0"

echo "==> Ensuring JDK 17 is installed"
JDK17_HOME="/usr/lib/jvm/java-17-openjdk-amd64"
if [ ! -x "$JDK17_HOME/bin/javac" ]; then
  sudo apt-get update -qq
  sudo DEBIAN_FRONTEND=noninteractive apt-get install -y -qq openjdk-17-jdk-headless
fi
# Make JDK 17 the default toolchain Gradle picks up via `java` on PATH.
sudo update-alternatives --set java "$JDK17_HOME/bin/java" >/dev/null 2>&1 || true
sudo update-alternatives --set javac "$JDK17_HOME/bin/javac" >/dev/null 2>&1 || true
export JAVA_HOME="$JDK17_HOME"

echo "==> Ensuring Android SDK at $ANDROID_HOME"
sudo mkdir -p "$ANDROID_HOME"
sudo chown -R "$(id -u):$(id -g)" "$ANDROID_HOME"

SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
if [ ! -x "$SDKMANAGER" ]; then
  echo "==> Installing Android command-line tools"
  tmp_zip="$(mktemp --suffix=.zip)"
  curl -fsSL -o "$tmp_zip" \
    "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest" /tmp/cmdline-tools
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  unzip -q "$tmp_zip" -d /tmp
  mv /tmp/cmdline-tools "$ANDROID_HOME/cmdline-tools/latest"
  rm -f "$tmp_zip"
fi

echo "==> Accepting SDK licenses and installing platform packages"
yes | "$SDKMANAGER" --licenses >/dev/null 2>&1 || true
"$SDKMANAGER" "platform-tools" "$PLATFORM" "$BUILD_TOOLS" >/dev/null

echo "==> Pointing Gradle at the SDK via local.properties"
cat > local.properties <<EOF
sdk.dir=$ANDROID_HOME
EOF

echo "==> Exporting toolchain vars for interactive shells"
sudo tee /etc/profile.d/stow-android.sh >/dev/null <<EOF
export JAVA_HOME="$JDK17_HOME"
export ANDROID_HOME="$ANDROID_HOME"
export PATH="\$JAVA_HOME/bin:\$ANDROID_HOME/platform-tools:\$ANDROID_HOME/cmdline-tools/latest/bin:\$PATH"
EOF

echo "==> Warming the debug build (dependency + compile caches)"
JAVA_HOME="$JDK17_HOME" ANDROID_HOME="$ANDROID_HOME" ./gradlew :app:assembleDebug --no-daemon

echo "==> Install complete"
