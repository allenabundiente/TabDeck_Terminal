# Omarchy-Tab

Landscape-first Android tablet cyberdeck terminal. 100% local: Jetpack Compose UI, bundled BusyBox shell (Phase 3+), no Termux packages, no Linux container, no SSH host.

Source of truth: `omarchy-tab-build-plan.md` (attached to the build chat).

## Build

Requirements: JDK 17+ (JDK 21 used here), Android SDK Platform 37.1, Build Tools 36.0.0, Gradle 9.6.0 (wrapper included).

```sh
# Android Studio: open the folder and sync.
# Command line:
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` must point to your Android SDK (`sdk.dir=...`). It is not committed.

Toolchain: AGP 9.5.3 (built-in Kotlin), Kotlin 2.5.0, Compose BOM 2026.12.00, compileSdk 37.1, targetSdk 36, minSdk 26, arm64-v8a.

## Structure

```
app/src/main/java/com/tabdeck/omarchy/
  MainActivity.kt          Activity + global hardware key dispatch
  OmarchyApp.kt            Application entry
  theme/DeckTheme.kt       Palette / typography / chrome / FX tokens + 3 presets
  model/DeckModels.kt      FileEntry, GitStatus, SystemTelemetry, WifiDiagnostics, TerminalSessionState, VaultState, DeckMode
  domain/Repositories.kt   Data contracts (StateFlow) + Phase 1 no-op implementations
  viewmodel/               DeckViewModel (shell) + one ViewModel per domain
  input/Keymap.kt          Rebindable KeyCommand / KeyChord / default keymap
  data/DeckSettingsStore.kt Persistent theme, legibility mode, key overrides
  ui/                      Compose presentation (colors only from DeckTheme)
app/src/main/res/font/     JetBrains Mono Nerd Font Mono (Regular, Bold)
app/src/main/jniLibs/      arm64-v8a native libraries (BusyBox libbusybox.so in Phase 3)
```

## Phases

1. Project scaffold and landscape shell (done)
2. Telemetry, Wi-Fi, file manager
3. Local execution environment and terminal emulator
4. Git integration
5. Command hub
6. Swappable theme packs
7. Secret subroutines and minigames
8. Keyboard polish and performance check

Font: JetBrains Mono Nerd Font (OFL 1.1), see `THIRD_PARTY_NOTICES.md`.
