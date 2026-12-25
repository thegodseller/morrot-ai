# Release Status (`RELEASE_STATUS.md`)

## Artifact Summary
- **Project**: MorRot AI (หมอรถ AI) — `com.morrot.ai`
- **Version**: `1.0.0-alpha` (`versionCode = 1`)
- **Debug APK Path**: `app/build/outputs/apk/debug/app-debug.apk` (18 MB)
- **Target Repository**: `https://github.com/thegodseller/morrot-ai` (Private)

## Phase & Verification Status

| Component | Status | Notes |
|---|---|---|
| Phase 0: Reference Research, License Audit & Docs | **IMPLEMENTED** | 10 repos audited; zero GPL/unlicensed code copied |
| Phase 1: Android MVP (Connection, OBD-II, Demo, Room, UI) | **BUILT** | `./gradlew assembleDebug` succeeded |
| Phase 2: Smart Rule Engine, Rolling Buffer, CSV/JSON Export | **BUILT** | Covered by 14/14 passing unit tests |
| Phase 3: Offline & Mock AI Mechanic | **BUILT** | Thai explanations offline; no embedded API keys |
| Phase 4: ESP32 BLE Gateway Simulator Firmware | **IMPLEMENTED** | `firmware/esp32/src/main.cpp` (bench simulator) |
| Device Installation & Live Hardware Verification | **PLANNED / BLOCKED** | Awaiting physical Android phone, OBD-II adapter, and car |

## Installation Instructions (Android Device)
1. Enable **USB Debugging** on your Android phone/tablet (Android 8.0 / API 26+), or transfer `app/build/outputs/apk/debug/app-debug.apk` to the device.
2. Install via ADB:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
3. Launch **หมอรถ AI** and tap **ทดลองโหมดจำลอง (Demo)** to verify all screens offline, or **เชื่อมต่อ OBD** to pair/connect a physical ELM327 Bluetooth Classic / BLE / Wi-Fi adapter.
