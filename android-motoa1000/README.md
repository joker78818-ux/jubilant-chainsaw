# Motorola A1000 Android App (`org.qembian.motoa1000`)

Android frontend for running the **Motorola A1000** (Symbian OS 7.0, UIQ 2.1, EKA1 kernel, TI OMAP 1510) using the `motoa1000` QEMU board from [`Florin9doi/qembian`](https://github.com/Florin9doi/qembian).

> **Note:** No firmware is included. You must supply your own Motorola A1000 `.shx` super file (e.g. `54.08.00`).

## What is included

- `app/` — Android Gradle project (`minSdk 29`, `targetSdk 34`, `arm64-v8a`):
  - Aspect-locked **208×320** `SurfaceView` forwarding pen touch events (`Native.touch`).
  - Full **Motorola A1000** hardware button pad matching `eka1/tools/ngage_phone.py` (`A1000_BUTTONS` / `moto_paragon.c`):
    - Game A (`f1`), Speakerphone (`f5`), Game B (`f2`)
    - Vol + (`pgup`), Vol − (`pgdn`), Camera (`f6`)
    - Send (`f3`), ▲ (`up`), End (`f4`)
    - ◀ (`left`), Select (`ret`), ▶ (`right`)
    - Triangle (3) (`f7`), ▼ (`down`), Power (`f12`)
    - Slide lock toggle switch (`f9`)
  - Android hardware volume button forwarding.
  - JNI bridge (`Native.java`) for `libqemu-motoa1000.so`.
- `tools/make_bundle.py` — converts an A1000 `.shx` firmware file into `ROM.bin`, `flash.img` (64 MB: CS0 + CS1), and `args.txt` using `qembian_ref/eka1/tools/moto_shx.py`.
- `tools/push_bundle.sh` — pushes the bundle to `files/devices/motoa1000/` inside the app via `adb`.
- `native/build.sh` — NDK build helper referencing the cloned `qembian` fork.

## Quick start (on a machine with Android SDK & NDK)

1. **Build `libqemu-motoa1000.so`** (arm64-v8a) from the cloned `qembian` fork and place it in:
   ```
   android-motoa1000/app/src/main/jniLibs/arm64-v8a/libqemu-motoa1000.so
   ```
2. **Build and install the APK:**
   ```bash
   cd android-motoa1000
   gradle assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
3. **Prepare and push your Motorola A1000 firmware bundle:**
   ```bash
   python3 android-motoa1000/tools/make_bundle.py /path/to/A1000.shx
   bash android-motoa1000/tools/push_bundle.sh
   ```
4. Launch **Motorola A1000 (qembian)** on your phone.
