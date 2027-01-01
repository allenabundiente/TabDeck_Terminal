#!/usr/bin/env bash
# Builds BusyBox 1.36.1 for Android arm64 (PIE, dynamically linked to system
# bionic libc/libm/libdl) and installs it as jniLibs/arm64-v8a/libbusybox.so.
#
# Why not a prebuilt static BusyBox: Android refuses non-PIE executables, and
# the static binaries available online are ET_EXEC. This build is ET_DYN (PIE)
# and only needs libraries that every Android device already has.
#
# Needs: Android NDK r28c, curl, tar, bzip2, make, host gcc.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NDK="${ANDROID_NDK_HOME:-$ROOT/.tools/android-ndk-r28c}"
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
WORK="${WORK:-/tmp/omarchy-busybox}"
VERSION="1.36.1"

mkdir -p "$WORK"
cd "$WORK"
if [ ! -f "busybox-$VERSION.tar.bz2" ]; then
  curl -L -o "busybox-$VERSION.tar.bz2" "https://busybox.net/downloads/busybox-$VERSION.tar.bz2"
fi
rm -rf "busybox-$VERSION"
tar xjf "busybox-$VERSION.tar.bz2"
cd "busybox-$VERSION"

# Start from the checked-in Android config (applets that need glibc-only
# functions are already disabled; ash runs applets in standalone mode).
cp "$ROOT/scripts/busybox-android.config" .config

# Android bionic fixes:
# 1. linux/ipv6.h already defines struct in6_ifreq.
sed -i 's/^# ifndef _LINUX_IN6_H$/# if !defined(_LINUX_IN6_H) \&\& !defined(__ANDROID__)/' networking/interface.c
# 2. The resolver is part of bionic libc; there is no libresolv.
sed -i 's/^LDLIBS += resolv$/LDLIBS += \# resolv is inside Android libc/' Makefile.flags

# NDK driver wrappers (BusyBox expects CROSS_COMPILE-prefixed tools).
WRAP="$WORK/wrap"
mkdir -p "$WRAP"
for t in cc gcc clang; do
  printf '#!/bin/sh\nexec %s/aarch64-linux-android26-clang "$@"\n' "$BIN" > "$WRAP/aarch64-linux-android26-$t"
done
for t in ar nm ranlib strip objcopy; do
  printf '#!/bin/sh\nexec %s/llvm-%s "$@"\n' "$BIN" "$t" > "$WRAP/aarch64-linux-android26-$t"
done
printf '#!/bin/sh\nexec %s/ld.lld "$@"\n' "$BIN" > "$WRAP/aarch64-linux-android26-ld"
chmod +x "$WRAP"/*

make ARCH=arm64 CROSS_COMPILE="$WRAP/aarch64-linux-android26-" HOSTCC=gcc -j2

OUT="$ROOT/app/src/main/jniLibs/arm64-v8a/libbusybox.so"
cp busybox "$OUT"
"$BIN/llvm-strip" "$OUT"
chmod 644 "$OUT"
echo "Built $OUT"
