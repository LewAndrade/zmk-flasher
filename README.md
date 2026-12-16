# ZMK Flasher

Android app to download ZMK `.uf2` firmware builds from GitHub Releases and flash a split `nice!nano` (or compatible Adafruit nRF52 UF2 bootloader) keyboard over USB-C directly from an Android phone.

## Features

- **GitHub Releases sync and verification:** Fetches `manifest.json` and `.uf2` firmware binaries from a configurable GitHub repository (defaults to [LewAndrade/zmk-config](https://github.com/LewAndrade/zmk-config), with optional GitHub token support for private repositories). Verifies every download with SHA-256 checksums and 512-byte UF2 block magic headers before caching.
- **Two USB-C flashing modes:**
  - **Direct USB Host (SCSI BOT):** Streams 512-byte UF2 blocks via USB Mass Storage SCSI `WRITE(10)` after checking SCSI `INQUIRY` and FAT sector 0 (`BPB`) to confirm the connected device is a UF2 bootloader (`UF2`, `NICENANO`, `ADAFRUIT`, `NRF`, `BOOT`, `FEATHER`, `XIAO`, or `SEEED`).
  - **Drive fallback (Storage Access Framework):** Copies the `.uf2` file to the OS-mounted `NICENANO` drive after verifying `INFO_UF2.TXT` is present. Use this mode on phones (such as Samsung One UI devices) where Android claims exclusive access to the USB drive.
- **Build history and rollback:** Lists published `build-*` releases with semantic keymap changes from `manifest.json`, and caches builds locally so you can flash an older release offline.
- **Per-half flash tracking:** Records the last flashed SHA-256 for `left`, `right`, and `reset` artifacts so you can see which half needs an update.
- **Self-update checks:** Checks the latest release in [LewAndrade/zmk-flasher](https://github.com/LewAndrade/zmk-flasher/releases) for newer APK versions.
- **Everforest themes:** Supports Auto (system), Light, and Dark modes.

## Requirements

- Android 9 (API 28) or newer with USB Host (OTG) support
- USB-C data cable connecting your phone to the keyboard controller

## Install the app

1. Open [GitHub Releases](https://github.com/LewAndrade/zmk-flasher/releases) on your Android phone.
2. Download the `.apk` asset from the latest release.
3. Open the downloaded file and allow installing unknown apps when Android prompts you.

## Flash your keyboard

1. Open **ZMK Flasher** and wait for it to sync the latest build, or tap **Sync builds** (refresh icon) in the top bar.
2. Connect one keyboard half to your phone with a USB-C data cable and double-tap its reset button to enter the UF2 bootloader.
3. On the card for the matching half (`left`, `right`, or `reset`), tap **Flash USB**. If Android holds exclusive access to the USB drive, tap **Via Drive** and pick the mounted `NICENANO` drive instead.
4. Wait for the progress bar to finish and the board to reboot.
5. Repeat steps 2 through 4 for the other half.

## Use with your own ZMK repository

You can point ZMK Flasher at any GitHub repository that publishes `manifest.json` alongside `.uf2` files on GitHub Releases.

1. Open the app and tap **Settings** (gear icon) in the top bar.
2. Set **Firmware repo** to your `OWNER/REPO` slug (default: `LewAndrade/zmk-config`).
3. Set **Fallback release tag** to your rolling release tag (default: `latest-build`). The app also discovers versioned `build-*` releases automatically for history and rollback.
4. Optional: Enter a token in **GitHub token (optional)** if your firmware repository is private or if you hit unauthenticated API rate limits.

### Expected manifest format

The reference publisher is `scripts/zmk-build.sh` in [LewAndrade/zmk-config](https://github.com/LewAndrade/zmk-config). Each GitHub Release must include a `manifest.json` asset plus every `.uf2` file listed under `artifacts`:

```json
{
  "version": 2,
  "build_id": "build-20261216-192945",
  "note": "Adjust scroll speed",
  "built_at": "2026-12-16T19:29:45Z",
  "board": "nice_nano//zmk",
  "layers": ["default", "lower", "raise", "adjust"],
  "changes": [
    "default · Right Encoder: PG_UP PG_DN → Scroll UP DOWN"
  ],
  "git": {
    "sha": "33635c5",
    "branch": "master",
    "dirty": false,
    "message": "Update scroll encoder"
  },
  "artifacts": {
    "left": {
      "file": "sofle_left.uf2",
      "sha256": "<sha256-hex>",
      "size": 474112,
      "built_at": "2026-12-16T19:29:45Z"
    },
    "right": {
      "file": "sofle_right.uf2",
      "sha256": "<sha256-hex>",
      "size": 383488,
      "built_at": "2026-12-16T19:29:45Z"
    }
  }
}
```

## Build from source

### Prerequisites

- JDK 21 (`scripts/build-apk.sh` automatically prefers `~/.sdkman/candidates/java/21-zulu` when present)
- Android SDK API 34 (`platforms;android-34` and `build-tools;34.0.0`)
- Gradle 8.11.1

### Build on macOS

Run the helper script, which installs missing Android API 34 command-line tools (macOS distribution) and Gradle 8.11.1, runs unit tests, and copies the debug APK to `dist/zmk-flasher.apk`:

```sh
./scripts/build-apk.sh
```

### Build on Linux or with an existing SDK

With `ANDROID_HOME` configured and Gradle 8.11.1 on your `PATH`, run unit tests and assemble the debug APK:

```sh
gradle --no-daemon testDebugUnitTest assembleDebug
```

The built APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions (`.github/workflows/build.yml`) runs `gradle --no-daemon testDebugUnitTest assembleDebug` on pushes and pull requests targeting `main` and uploads `app-debug.apk` as a workflow artifact.

## Contribute

1. Fork this repository and create a branch from `main`.
2. Make your changes and run the unit test suite (`gradle --no-daemon testDebugUnitTest`).
3. Open a pull request against `main`.
