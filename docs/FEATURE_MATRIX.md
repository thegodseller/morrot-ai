# Feature Matrix (`FEATURE_MATRIX.md`)

Comparison of reference projects vs **MorRot AI (หมอรถ AI)** target capabilities.

| Feature | AndrOBD | OBDvis | Free_OBD | OBD2AI (JaKuBisz) | OpenOBD | MorRot AI (Target) |
|---|---|---|---|---|---|---|
| Bluetooth Classic SPP | Yes | Yes | No | Yes | Yes | **Yes (Phase 1)** |
| BLE GATT (Multi-profile) | Yes | No | Yes | No | Yes | **Yes (Phase 1)** |
| Wi-Fi TCP / ESP32 Gateway | Wi-Fi | No | No | No | No | **Interface + ESP32 BLE (Phase 1/4)** |
| Demo / Simulator Transport | Partial | No | Yes | No | Yes | **Yes (10 scenarios, Phase 1)** |
| Serialized ELM327 Queue | Yes | Yes | Basic | Basic | Yes | **Yes (Phase 1)** |
| Supported PID Bitmap Discovery | Yes | Yes | Partial | No | Yes | **Yes (Phase 1)** |
| Mode 01/02/03/04/06/07/09/0A | Partial | 01/03/04 | 01/03 | 01/03/04 | 01/03/04/07/09 | **01/02/03/04/06/07/09/0A** |
| Thai-first UI & DTC Descriptions | No | No | No | No | No | **Yes (Thai default + EN)** |
| Explainable Rule-Based Diagnostics | No | Yes | No | No | No | **Yes (Phase 2)** |
| AI Mechanic Abstraction | No | No | No | Direct OpenAI | No | **Yes (Offline + Mock + Provider API)** |
| 30s Pre/Post DTC Black Box | No | Drive log | No | No | No | **Yes (Phase 2)** |
| Vehicle Garage & Maintenance | No | No | Profile only | No | Maintenance | **Yes (Phase 1/2)** |
| ESP32 Companion Firmware | No | No | No | No | No | **Yes (Phase 4)** |
| Commercial-Safe Licensing | GPL-3.0 | Apache-2.0 | Apache-2.0 | Apache-2.0 | GPL-3.0 | **Clean Independent Code** |
