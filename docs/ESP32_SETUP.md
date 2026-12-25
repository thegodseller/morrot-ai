# ESP32 Gateway Setup (`ESP32_SETUP.md`)

## Phase A: Bench BLE Gateway Simulator (Current)
The firmware in `firmware/esp32/` implements a safe **BLE Nordic UART Service (NUS)** OBD-II simulator for bench testing with the Android app without connecting to a vehicle.

### Supported Targets
- `esp32dev` (Classic ESP32)
- `esp32-s3-devkitc-1` (ESP32-S3 — BLE only, no Bluetooth Classic)
- `esp32-c3-devkitm-1` (ESP32-C3 — BLE only, no Bluetooth Classic)

### Build & Flash (PlatformIO)
```bash
cd firmware/esp32
pio run -e esp32dev
# Connect board via USB and flash only when ready:
pio run -e esp32dev -t upload
```

## Critical Automotive Hardware Safety Warnings (Phase C)
> [!CAUTION]
> **NEVER** connect vehicle 12V directly to ESP32 power pins (`5V` or `3V3`).
> **NEVER** connect vehicle `CAN-H` or `CAN-L` directly to ESP32 GPIO pins.

Before any real vehicle CAN/TWAI integration:
1. Use an automotive-rated DC-DC buck converter (12V–24V to 5V/3.3V) with **reverse-polarity protection**, **TVS transient suppression** (load-dump protection), and fuse.
2. Use a dedicated **3.3V CAN transceiver** (e.g., `SN65HVD230` or `TJA1051T/3`) between the ESP32 TWAI pins and OBD-II pins `6 (CAN-H)` / `14 (CAN-L)`.
3. Default to **listen-only** CAN mode during initial bench/vehicle verification, and restrict active requests to standard read-only OBD-II diagnostic PIDs.
