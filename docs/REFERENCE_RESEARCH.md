# Reference Projects Research (`REFERENCE_RESEARCH.md`)

Focused review of 10 public GitHub OBD-II / automotive diagnostic repositories conducted during Phase 0. All MorRot AI code is implemented independently; no source code is copied from GPL or unlicensed repositories.

---

## 1. `fr3ts0n/AndrOBD`
- **URL**: https://github.com/fr3ts0n/AndrOBD
- **License**: `GPL-3.0` (GNU General Public License v3.0)
- **Pinned Commit SHA**: `8f2a7c955cb8e7038a73a64cc61dc220a4eadf06` (`master`)
- **Language / Stack**: Java, Android Views, Service-based architecture
- **Implemented Features**: Bluetooth Classic SPP, BLE, USB serial, Wi-Fi TCP, ELM327 protocol handling, Mode 01/02/03/04/09, CSV logging, plugin architecture, HUD mode.
- **Architecture**: Legacy Android Activities + background `CommService` (`BtCommService`, `BleCommService`) + `EcuDataPv` process variable map.
- **Hardware Support**: ELM327 BT Classic, BLE, USB FTDI/PL2303/CP210x, Wi-Fi TCP.
- **Strengths**: Battle-tested ELM327 protocol state handling, multi-transport support, wide PID coverage.
- **Weaknesses**: GPL-3.0 copyleft, legacy Java/XML Views UI, complex plugin IPC.
- **Suitable for Independent Implementation**: Transport abstraction pattern, ELM327 initialization sequence (`ATZ`, `ATE0`, `ATL0`, `ATS0`, `ATH0`/`ATH1`, `ATSP0`), HUD mirror mode concept.
- **Code Reuse Restrictions**: **DO NOT COPY** — GPL-3.0 requires derivative works to be GPL-3.0.

## 2. `Joost-vanAndel/OBDvis`
- **URL**: https://github.com/Joost-vanAndel/OBDvis
- **License**: `Apache-2.0`
- **Pinned Commit SHA**: `17d80d60996a556021d1f2dc9ae7a7b056e05b0d` (`main`)
- **Language / Stack**: Kotlin, Jetpack Compose, Android Auto (`CarAppService`)
- **Implemented Features**: Real-time OBD-II monitoring, charts, DTC reading & cleared code history, explainable rule-based vehicle diagnostics, drive recorder, foreground `DriveService`.
- **Architecture**: Clean Kotlin package structure (`data/bluetooth`, `data/history`, `auto`, `ui`).
- **Hardware Support**: ELM327 Bluetooth Classic SPP.
- **Strengths**: Explainable rule-based diagnostic engine (signal requirements, context, confidence, evidence), drive history & cleared-code audit trail.
- **Weaknesses**: No BLE GATT transport, English-only, no ESP32 or AI abstraction.
- **Suitable for Independent Implementation**: Explainable diagnostic rule structure (required signals, driving context, duration, confidence, verification steps), cleared-code history preservation.
- **Code Reuse Restrictions**: Apache-2.0 permits reuse with attribution/NOTICE, but MorRot AI implements its own Thai-first rule engine independently.

## 3. `3badguys/Free_OBD`
- **URL**: https://github.com/3badguys/Free_OBD
- **License**: `Apache-2.0`
- **Pinned Commit SHA**: `2dfc931eb4ee9bafed17304d2480d0224482dc50` (`main`)
- **Language / Stack**: Kotlin, Jetpack Compose, Room
- **Implemented Features**: Room-backed `DtcEntity`, `PidMetadataEntity`, `VehicleProfileEntity`, `BleTransport`, `DemoModeState` / `MockOBDRepository`.
- **Architecture**: MVVM + Repository + Room (`AppDatabase`, DAOs, Seeders).
- **Hardware Support**: BLE GATT + Mock/Demo.
- **Strengths**: Clean Room schema for DTCs, PID metadata, and vehicle profiles; demo mode separation.
- **Weaknesses**: Limited protocol edge-case handling, no multi-ECU parsing.
- **Suitable for Independent Implementation**: Room entity design for vehicle profiles, seeded offline DTCs, and demo state separation.
- **Code Reuse Restrictions**: Apache-2.0 (independent implementation preferred).

## 4. `JaKuBisz/OBD2AI`
- **URL**: https://github.com/JaKuBisz/OBD2AI
- **License**: `Apache-2.0`
- **Pinned Commit SHA**: `59aeb8c88cd8e6771290247ca0ae00bd0eef356b` (`main`)
- **Language / Stack**: Kotlin, Jetpack Compose, Room, OpenAI API
- **Implemented Features**: Bluetooth Classic SPP, `TroubleCodeParser`, `DtcRecordEntity`, `TripSessionEntity`, `AiRepository` (`OpenAIService`).
- **Architecture**: MVVM + Hilt (`AppModule`) + Room.
- **Hardware Support**: Bluetooth Classic ELM327.
- **Strengths**: Clean pairing of trip sessions + DTC records + AI explanation repository.
- **Weaknesses**: Direct client-side OpenAI call pattern (unsuitable for commercial app without backend proxy), no BLE, no rule engine.
- **Suitable for Independent Implementation**: Structured AI diagnostic context assembly (DTC + vehicle profile + sensor summary) behind a provider interface.
- **Code Reuse Restrictions**: Apache-2.0 (independent implementation used).

## 5. `catsmoker/OBD2AI`
- **URL**: https://github.com/catsmoker/OBD2AI
- **License**: `Apache-2.0`
- **Pinned Commit SHA**: `083953249b5feb5887c2a229938cf68c6fc67ff7` (`main`)
- **Language / Stack**: Kotlin
- **Implemented Features**: Custom instrument gauges (`RpmGaugeView`, `CoolantGaugeView`, `FuelGaugeView`, `VoltageGaugeView`), `DtcStore`, `AiProviders` / `AiSwitchRules`, `SpeechQueue`, AdMob billing.
- **Architecture**: Custom Views + AI provider switching.
- **Hardware Support**: Bluetooth ELM327.
- **Strengths**: AI provider fallback/switch rules, rich gauge visuals.
- **Weaknesses**: Contains ads/billing SDKs (explicitly excluded from MorRot AI), Android Views instead of Compose.
- **Suitable for Independent Implementation**: AI provider fallback concept and automotive gauge visual clarity.
- **Code Reuse Restrictions**: Apache-2.0 (independent implementation; no ad SDKs).

## 6. `mironalin/carsense-app`
- **URL**: https://github.com/mironalin/carsense-app
- **License**: **NONE** (No license file / unlicensed)
- **Pinned Commit SHA**: `d7e3b89be831725ff3631a1b354f87026c396d87` (`master`)
- **Language / Stack**: Kotlin, Jetpack Compose
- **Implemented Features**: Auth flow, network API integration (`carsense-platform`, `carsense-ml-service`), OBD2 constants, DI modules.
- **Architecture**: Multi-layer Clean Architecture + cloud backend dependency.
- **Hardware Support**: Bluetooth OBD2.
- **Strengths**: Structured constants & state/intent base classes.
- **Weaknesses**: Unlicensed, requires cloud backend & auth.
- **Suitable for Independent Implementation**: Concept of clean state modeling only.
- **Code Reuse Restrictions**: **DO NOT COPY** — Unlicensed (all rights reserved by default).

## 7. `miskibin/obd2-dashboard`
- **URL**: https://github.com/miskibin/obd2-dashboard
- **License**: **NONE** (No license file / unlicensed)
- **Pinned Commit SHA**: `1c9326f0e33949312b4240f793578f143e9dc602` (`main`)
- **Language / Stack**: Kotlin, Jetpack Compose, Android Auto (`DashboardCarAppService`)
- **Implemented Features**: `BleElmTransport`, `SppElmTransport`, `GattProfiles`, `AdapterHeuristics`, `ConnectionManager`, `CsvFormat`, `DtcDescriptions`, `Alerts`.
- **Architecture**: `ObdHolder` singleton + `ble/` + `data/` + `car/`.
- **Hardware Support**: Dual SPP + BLE GATT with multiple GATT UUID profiles.
- **Strengths**: Recognizes real-world BLE OBD adapters use different vendor GATT service/characteristic UUIDs (FFF0, FFE0, 18F0, Nordic UART, etc.).
- **Weaknesses**: Unlicensed.
- **Suitable for Independent Implementation**: Publicly documented BLE ELM327 adapter GATT UUIDs (standard vendor profiles from adapter datasheets) and dual SPP+BLE connection manager concept.
- **Code Reuse Restrictions**: **DO NOT COPY** — Unlicensed.

## 8. `Foadsf/OpenOBD`
- **URL**: https://github.com/Foadsf/OpenOBD
- **License**: `GPL-3.0`
- **Pinned Commit SHA**: `a269071ea1eb799d273208692657b11927446999` (`main`)
- **Language / Stack**: Kotlin, Jetpack Compose
- **Implemented Features**: `Transport` interface, `DemoTransport`, `BluetoothTransports`, `Elm327` serialized link, `AdapterCheck`, `Pids`, `Monitors`, `Dtc`, `Maintenance`, `TerminalScreen`, unit tests (`DemoCarTest`, `ElmLinkTest`).
- **Architecture**: Minimalist, zero-network-permission Compose app.
- **Hardware Support**: Veepeak OBDCheck BLE/BLE+ & SPP.
- **Strengths**: Clean `Transport` + `DemoTransport` abstraction, adapter capability check, offline-first ethos, unit tests for ELM327 link & demo car.
- **Weaknesses**: GPL-3.0 license, minimal UI/persistence.
- **Suitable for Independent Implementation**: Architectural concept of `Transport` abstraction with `DemoTransport` for deterministic unit testing and offline-first operation.
- **Code Reuse Restrictions**: **DO NOT COPY** — GPL-3.0.

## 9. `mguyco/obd2-dashboard`
- **URL**: https://github.com/mguyco/obd2-dashboard
- **License**: **NONE** (No license file / unlicensed)
- **Pinned Commit SHA**: `c6412568c8779ab91b1a41c76b9017cab7ef3d55` (`main`)
- **Language / Stack**: Kotlin, Jetpack Compose
- **Implemented Features**: `BluetoothConnectionManager`, `Elm327Protocol`, `ObdParser`, `VehicleSimulator`, `CircularGauge`, `LinearGauge`, `LiveChartScreen`, `TerminalScreen`.
- **Architecture**: Simple MVVM (`MainViewModel` + `data/` + `ui/`).
- **Hardware Support**: Bluetooth Classic SPP + `VehicleSimulator`.
- **Strengths**: Clean Compose gauges (`CircularGauge`, `LinearGauge`) and live chart screen.
- **Weaknesses**: Unlicensed, basic parser.
- **Suitable for Independent Implementation**: Gauge & chart UI layout concepts.
- **Code Reuse Restrictions**: **DO NOT COPY** — Unlicensed.

## 10. `razour08/OBD-Pro-Android`
- **URL**: https://github.com/razour08/OBD-Pro-Android
- **License**: **NONE** (No license file / unlicensed)
- **Pinned Commit SHA**: `c16d3fbaebc9ded3c22dbcd692cfabf3d194d553` (`main`)
- **Language / Stack**: Kotlin, Jetpack Compose
- **Implemented Features**: `ObdBluetoothManager`, `KwpParser`, `ObdCommander`, `EcuSimulator`, `ObdService`, `ExplorerScreen`, `ConsoleScreen`.
- **Architecture**: MVVM + foreground `ObdService`.
- **Hardware Support**: Bluetooth ELM327, tuned for KWP2000.
- **Strengths**: Explicit KWP2000 protocol handling & ECU simulator.
- **Weaknesses**: Unlicensed, vehicle-specific tuning (Jiangnan TT).
- **Suitable for Independent Implementation**: Support for manual protocol selection (e.g., ISO 14230 KWP2000, ISO 9141-2, ISO 15765 CAN) in ELM327.
- **Code Reuse Restrictions**: **DO NOT COPY** — Unlicensed.
