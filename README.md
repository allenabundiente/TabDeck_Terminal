# Omarchy-Tab

Landscape-first Android tablet cyberdeck terminal. 100% local: Jetpack Compose UI, bundled BusyBox shell, local PTY terminal, local Git (JGit), file browser with SAF import/export, system telemetry, Wi-Fi diagnostics, JSON theme packs, and a secret vault of terminal minigames. No Termux packages, no Linux container, no SSH host.

## Build

Requirements: JDK 21, Android SDK Platform 37.1, Build Tools 36.0.0, Gradle 9.6.0 (wrapper included), Android NDK r28c only if you rebuild native code.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/omatab-debug.apk
```

`local.properties` must point to your Android SDK (`sdk.dir=...`). It is not committed.

Toolchain: AGP 9.5.3 (built-in Kotlin), Kotlin 2.5.0, Compose BOM 2026.12.00, compileSdk 37.1, targetSdk 36, minSdk 26, arm64-v8a only.

If the Gradle build is killed for memory, keep `gradle.properties` as shipped (`-Xmx1152m`, `org.gradle.workers.max=1`) and run `./gradlew --no-daemon assembleDebug`.

## Features

- **Deck view** (`Ctrl+1`): CPU/RAM/storage/battery telemetry, Wi-Fi SSID/RSSI/link/IP/gateway/DNS, ICMP→TCP ping with rolling graphs, live PTY terminal, file preview. Missing data shows `N/A`, never a fake value.
- **Focus shell** (`Ctrl+2`): full-width PTY running BusyBox `ash` in the app-private workspace, with a slim touch key bar (ESC, TAB, Ctrl+C/D/L/Z, arrows, symbols) for tablets without a keyboard.
- **Inspector** (`Ctrl+3`): workspace file browser (create, rename, delete, SAF import/export, text/image preview) and Git panel (init, status, stage/unstage, commit, diff, log, HTTPS push/pull; token encrypted with Android Keystore).
- **Subroutines** (`Ctrl+4`): vault with four secret games (SSH Trainer, ICE-Breaker, Orbital Vector, Block Stack).
- **Command hub** (`Ctrl+Space`): filterable actions for views, themes, diagnostics, Git, folders, scripts, and raw PTY injection. Enter runs the first entry.
- **Shortcuts** (`KEYS` button or hub → Rebind keyboard shortcuts): rebind any command to a new key chord, with conflict swapping and reset to defaults. Defaults: `Ctrl+T` legibility, `Ctrl+Shift+T` cycle theme, `Esc` close/exit.
- **Themes**: Cyan, Amber, Crimson presets plus JSON packs in `/data/data/com.tabdeck.omarchy/files/.deck/themes/*.json`. Scanlines, vignette, crop marks, cut-corner chrome, phosphor-tinted previews. Legibility mode disables FX and raises contrast.

## Local data

Everything lives in the app-private files directory `/data/data/com.tabdeck.omarchy/files`.

| Path | Purpose |
|---|---|
| `/data/data/com.tabdeck.omarchy/files/workspace/` | Shell cwd and Git repository (SAF handles external import/export) |
| `/data/data/com.tabdeck.omarchy/files/.deck/scripts/*.sh` | User scripts shown in the hub; run as `sh script.sh` with the bundled BusyBox |
| `/data/data/com.tabdeck.omarchy/files/.deck/themes/*.json` | Theme packs; export any theme from the hub, edit, then "Reload theme packs" |
| `/data/data/com.tabdeck.omarchy/files/.deck/vault.json` | Unlock flags (`unlocked`), exercise progress (SSH chapter, best WPM, high score, best lines) |
| `/data/data/com.tabdeck.omarchy/files/.deck/hashes.json` | `subroutine id → [sha256 hex]` unlock phrase hashes only (no plaintext) |

The shell does not set `HOME`, so files reachable from the PTY are under
`/data/data/com.tabdeck.omarchy/files/workspace`. The `.deck` folder is a sibling
of `workspace`, not inside it. Use the full paths above in scripts and documents.

### BusyBox binary

`app/src/main/jniLibs/arm64-v8a/libbusybox.so` is BusyBox 1.36.1 built as a PIE executable from source with NDK r28c by `scripts/build-busybox.sh` (config in `scripts/busybox-android.config`). The app never executes binaries from writable storage: it copies or links applets inside its private files dir and falls back to `/system/bin/sh` if the binary is missing. BusyBox SUID support is disabled on purpose: it is never installed setuid here, and its privilege-drop path calls `setuid()`/`setgid()` at startup for `sh`, which Android's app seccomp filter kills with `SIGSYS` (exit 159). Applets that need `setuid()`/`setgid()` (for example `su`, `login`, `ping`) are not usable inside the app sandbox. To rebuild:

```sh
# needs ANDROID_NDK_HOME pointing to NDK r28c and busybox-1.36.1 source in .tools/
scripts/build-busybox.sh
```

`libpty.so` is built by `scripts/build-pty.sh` from `app/src/main/cpp/pty.c`.

### Unlocking subroutines

Phrases are never shipped. Open the Subroutine view, use the **HASH TOOL**: pick a subroutine, type a secret phrase, press **GENERATE + SAVE HASH**. The SHA-256 hash is saved to `/data/data/com.tabdeck.omarchy/files/.deck/hashes.json`. Then open the Command Hub, type the same phrase and press Enter: the hub checks hashes before injecting into the terminal, shows an **ACCESS GRANTED** overlay and launches the game. Unlocked games also appear under `VAULT` in the hub.

## Structure

```
app/src/main/java/com/tabdeck/omarchy/
  MainActivity.kt          Activity + global hardware key dispatch
  OmarchyApp.kt            Application entry
  theme/DeckTheme.kt       Palette / typography / chrome / FX tokens + presets
  model/DeckModels.kt      State models (files, git, telemetry, Wi-Fi, hub, vault)
  domain/Repositories.kt   Data contracts (StateFlow)
  data/                    Repositories: telemetry, Wi-Fi, files, PTY, Git, themes, vault
  game/GameEngines.kt      Pure game state machines (SSH Trainer, ICE-Breaker, Orbital Vector, Block Stack)
  input/Keymap.kt          Rebindable KeyCommand / KeyChord / default keymap
  viewmodel/               DeckViewModel + one ViewModel per domain
  ui/                      Compose screens, overlays, HUD components, terminal pane
  terminal/NativePty.kt    JNI PTY bridge
app/src/main/cpp/pty.c     PTY fork/exec bridge
app/src/main/jniLibs/      arm64-v8a native libraries (libbusybox.so, libpty.so)
scripts/                   BusyBox and PTY build scripts + BusyBox config
```

UI colors come only from `DeckTheme` tokens (via `LocalDeckColors`); business logic and game engines do not reference colors.

## Test on tablet

1. Launch: landscape orientation, status strip shows theme, mode, Git, battery, cwd.
2. Deck: telemetry appears (CPU may be `N/A`), grant location for Wi-Fi or verify graceful `N/A`, run ping, see graphs.
3. Focus: type in terminal, run `ls`, `uname -a`; use the touch key bar (ESC/TAB/Ctrl combos/arrows).
4. Inspector: create/rename/delete files, import/export via SAF, stage/commit in Git.
5. Hub (`Ctrl+Space` or HUB): filter actions, run `deck-info.sh`, inject `echo hi`.
6. Subroutines: create hashes in the HASH TOOL, type the phrase in the hub, confirm ACCESS GRANTED and each game. Background the app mid-game and confirm it pauses on return.
7. Themes: `Ctrl+Shift+T`, `Ctrl+T` legibility, export a theme JSON, edit it, reload packs.
8. Shortcuts: KEYS → REBIND, press a new chord, confirm old chord stops working and the new one works; RESET DEFAULTS.

## Known limits

- UI and games have been compiled, not run on a physical tablet or emulator in this build environment.
- arm64-v8a devices with API 26+ only; JGit on API 26 relies on core library desugaring.
- Git SSH remotes are not supported yet (HTTPS + token only).
- CPU percentage comes from `/proc/stat` when readable, otherwise `N/A`.
- Subroutine phrases need a hardware keyboard to type in the hub (or an on-screen keyboard if your IME supports hardware-less input to the hub field).

Full list of app commands and bundled BusyBox applets: see `COMMANDS.md`.

Third-party components and licenses: see `THIRD_PARTY_NOTICES.md`.
