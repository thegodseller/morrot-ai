# Changelog

## [1.0.0-alpha] - 2026-12-25
### Added
- Phase 0: Reference research across 10 GitHub OBD-II projects, license audit, feature matrix, architecture, and `AGENTS.md`.
- Phase 1-4 Core Android App (`com.morrot.ai`):
  - Serialized `Elm327ConnectionManager` with bounded retry, backoff, quality tracking, and full ELM327/ECU error parsing.
  - `BluetoothClassicTransport`, `BleGattTransport` (FFF0/18F0/FFE0/NUS), `WifiTcpTransport`, and `DemoTransport` (10 scenarios).
  - `ObdProtocolEngine` supporting Mode 01/02/03/04 (guarded)/07/09/0A, `SupportedPidBitmap`, `PidRegistry`, `UnitConverter`, and `DtcDecoder`.
  - `OfflineDtcCatalog` (Thai/English) and explainable `DiagnosticRuleEngine` with `INSUFFICIENT_DATA` protection.
  - `OfflineAiMechanicProvider` and `MockAiMechanicProvider` behind `AiMechanicProvider`.
  - Room database (`VehicleProfileEntity`, `DtcHistoryEntity`, `MaintenanceItemEntity`, `TripSessionEntity`), DataStore preferences, `RollingEventBuffer` (30s pre/post DTC), `ReportExporter` (CSV/JSON), and `TripRecordingService`.
  - Dark-navy & cyan Material 3 Jetpack Compose UI (5 main tabs + connection, AI, clear-DTC guard, and add-vehicle dialogs).
  - Phase A ESP32 BLE Gateway Simulator firmware (`firmware/esp32/`) and unit test suite.
