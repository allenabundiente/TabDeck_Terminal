#!/usr/bin/env bash
# Rebuilds the vendored kmp-terminal-emulator 1.2.4 AARs that are committed in
# app/libs/ (terminal-core-1.2.4.aar, terminal-ui-1.2.4.aar) from the upstream
# source at tag v1.2.4.
#
# Why vendored: Maven Central only publishes up to 1.2.1. Version 1.2.2+ fixes
# Android soft keyboard input (composing text / Backspace).
#
# Changes against upstream tag v1.2.4 (only to trim the build):
# 1. settings.gradle.kts includes only :terminal-core and :terminal-ui (the
#    demos and :terminal-tui are not built).
# 2. compileSdk minorApiLevel is lowered from 2 to 1 so the build uses the
#    installed Android SDK Platform 37.1.
#
# Needs: JDK 21, Android SDK Platform 37.1, git, curl, and network access.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WORK="${WORK:-/tmp/omarchy-terminal-aars}"
TAG="v1.2.4"
REPO="https://github.com/JohNan/kmp-terminal-emulator.git"
VERSION="1.2.4"

if [ -d "$ROOT/.tools/jdk-21.0.13.1+2" ] && [ -z "${JAVA_HOME:-}" ]; then
  export JAVA_HOME="$ROOT/.tools/jdk-21.0.13.1+2"
fi
if [ -d "$ROOT/.tools/sdk" ] && [ -z "${ANDROID_HOME:-}" ]; then
  export ANDROID_HOME="$ROOT/.tools/sdk"
fi
if [ -n "${JAVA_HOME:-}" ]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi

rm -rf "$WORK"
mkdir -p "$WORK"
git clone --depth 1 --branch "$TAG" "$REPO" "$WORK/kmp-terminal-emulator"
cd "$WORK/kmp-terminal-emulator"

# 1. Build only the two library modules.
sed -i '/^include(":terminal-tui")$/d; /^include(":demo-web")$/d; /^include(":demo-jvm")$/d; /^include(":demo-mobile")$/d' settings.gradle.kts

# 2. Use the installed SDK Platform 37.1 (upstream asks for 37.2).
for f in terminal-core/build.gradle.kts terminal-ui/build.gradle.kts; do
  sed -i 's/^            minorApiLevel = 2$/            minorApiLevel = 1/' "$f"
done

./gradlew --no-daemon :terminal-core:bundleReleaseAar :terminal-ui:bundleReleaseAar

OUT="$ROOT/app/libs"
mkdir -p "$OUT"
cp terminal-core/build/outputs/aar/terminal-core-release.aar "$OUT/terminal-core-$VERSION.aar"
cp terminal-ui/build/outputs/aar/terminal-ui-release.aar "$OUT/terminal-ui-$VERSION.aar"
echo "Built $OUT/terminal-core-$VERSION.aar"
echo "Built $OUT/terminal-ui-$VERSION.aar"
