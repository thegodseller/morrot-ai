# Hardware Setup (`HARDWARE_SETUP.md`)

## Supported OBD-II Adapters
- **Bluetooth Classic (SPP)**: Standard ELM327 v1.4/v1.5/v2.x adapters using RFCOMM SPP (`00001101-0000-1000-8000-00805F9B34FB`).
- **Bluetooth Low Energy (BLE GATT)**: Adapters using standard profiles (`FFF0`, `18F0`, `FFE0`, or Nordic UART `6E400001-...`).
- **Wi-Fi TCP**: Standard ELM327 Wi-Fi adapters (default `192.168.0.10:35000`).

## Pairing & Connecting
1. Plug the OBD-II adapter into the vehicle DLC (Data Link Connector, usually under the driver-side dashboard).
2. Turn the ignition key to **ON** (or start the engine if safe and parked).
3. For **Bluetooth Classic**: Pair the adapter in Android Bluetooth Settings first (common PINs: `1234` or `0000`).
4. Open **หมอรถ AI (MorRot AI)** -> Tap **เชื่อมต่อ (Connect)** -> Grant Bluetooth permissions -> Select your adapter.
5. Wait for the ELM327 initialization and PID discovery (`0100`/`0120`/`0140`) to complete.

## Safety Notes
- Always keep the vehicle parked with the handbrake engaged while inspecting codes or clearing DTCs.
- Do not operate the app while driving.
- Low-cost clone adapters may not support all protocols (especially J1850 PWM/VPW or older ISO 9141-2). MorRot AI will report `UNSUPPORTED` or `UNAVAILABLE` rather than faking data.
