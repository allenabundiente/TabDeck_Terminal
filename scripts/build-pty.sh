#!/usr/bin/env bash
# Builds app/src/main/jniLibs/arm64-v8a/libpty.so from app/src/main/cpp/pty.c.
# Needs Android NDK r28c (or any recent NDK with aarch64-linux-android26-clang).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NDK="${ANDROID_NDK_HOME:-$ROOT/.tools/android-ndk-r28c}"
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
CC="$BIN/aarch64-linux-android26-clang"
STRIP="$BIN/llvm-strip"
OUT="$ROOT/app/src/main/jniLibs/arm64-v8a/libpty.so"
mkdir -p "$(dirname "$OUT")"
"$CC" -shared -fPIC -O2 -Wall -Wl,-z,max-page-size=16384 -o "$OUT" "$ROOT/app/src/main/cpp/pty.c"
"$STRIP" "$OUT"
echo "Built $OUT"
