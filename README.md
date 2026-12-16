# ZMK Flasher (Android)

Minimal Android app to pull locally built ZMK `.uf2` firmware from a rolling GitHub Release and flash a split `nice!nano` keyboard over USB-C directly from an Android phone.

## Workflow

1. Edit and build firmware locally on your Mac (`SPC o k` -> `P` in Doom Emacs, or `./scripts/zmk-build.sh both --publish` in `zmk-config`).
2. Open **ZMK Flasher** on your phone. It fetches `manifest.json`, downloads `sofle_left.uf2` and `sofle_right.uf2`, and verifies SHA-256 + UF2 block magic headers.
3. Plug a keyboard half into your phone via USB-C and double-tap reset.
4. Tap **Flash USB** (streams UF2 blocks directly via USB Host SCSI `WRITE(10)` after verifying the UF2 bootloader identity) or **Drive (SAF)** (copies into the mounted `NICENANO` drive via Android's Storage Access Framework).

## Build APK locally

```sh
./scripts/build-apk.sh
```

Output: `dist/zmk-flasher.apk`.
