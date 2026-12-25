# Architecture (`ARCHITECTURE.md`)

## 1. Design Principles
- **Single-module Android app** (`:app`) with clean package boundaries, MVVM + Repository pattern, and `StateFlow` state management.
- **Offline-first**: Core OBD-II connectivity, live gauges, DTC lookup, rule-based diagnostics, black-box recording, and vehicle garage work 100% offline.
- **Read-only by default**: No automatic DTC clearing, no ECU flashing, no arbitrary raw command injection in production.
- **Explicit data quality**: Every sensor reading carries `DataQuality` (`VALID`, `UNSUPPORTED`, `UNAVAILABLE`, `STALE`, `INVALID`) — never silently coerce missing data to `0`.

## 2. Package Structure (`com.morrot.ai`)
```text
com.morrot.ai/
├── connection/     # ObdTransport, BluetoothClassicTransport, BleGattTransport, DemoTransport,
│                   # WifiTcpTransport, Esp32GatewayTransport, Elm327ConnectionManager, ConnectionState
├── obd/            # PidDefinition, PidRegistry, PidDecoder, SupportedPidBitmap, DtcDecoder,
│                   # ObdProtocolEngine, AdaptivePoller, UnitConverter, ObdModels
├── diagnostics/    # DtcRepository, OfflineDtcCatalog (TH/EN), DiagnosticRuleEngine, DiagnosticModels
├── vehicle/        # VehicleGarageRepository, MaintenanceModels, BatteryMonitor
├── database/       # AppDatabase (Room), Entities, DAOs, AppPreferences (DataStore)
├── recording/      # RollingEventBuffer (30s pre/post DTC), TripRecorder, ReportExporter (CSV/JSON)
├── ai/             # AiMechanicProvider, OfflineAiMechanicProvider, MockAiMechanicProvider, AiModels
├── esp32/          # Esp32GatewayManager, Esp32Protocol (framed request/response)
├── ui/             # Theme (Dark Navy + Cyan), Navigation, ViewModel, Screens & Reusable Gauges
└── settings/       # Language (TH/EN), Units (Metric/Imperial), Polling & Retention Settings
```

## 3. Connection & Protocol Pipeline
1. `ObdTransport` provides a byte/line stream (`connect()`, `sendAndReceive(command, timeoutMs)`, `disconnect()`).
2. `Elm327ConnectionManager` owns a single-threaded/mutex-guarded **serialized command queue** (`Mutex`) so ELM327 requests never overlap.
3. Initialization sequence: `ATZ` -> `ATE0` -> `ATL0` -> `ATS0` -> `ATH1` (headers on for multi-ECU) -> `ATSP0` (or manual protocol) -> `0100` capability probe -> `ATRV` adapter voltage.
4. `SupportedPidBitmap` queries `0100`, `0120`, `0140`, `0160`, `0180`, `01A0`, `01C0` sequentially before polling, ensuring unsupported PIDs are never polled repeatedly.
5. `AdaptivePoller` schedules `HIGH` priority PIDs (RPM, Speed, Throttle, Load) more frequently than `NORMAL` (Coolant, IAT, MAF, MAP, STFT/LTFT, O2) and `LOW` (Fuel level, Ambient temp, Battery/ECU voltage).

## 4. Safety Guardrails
- `Mode 04` (`04`) Clear DTCs is gated by `ClearDtcGuard`:
  1. Exports/saves a pre-clear `DiagnosticReport` snapshot.
  2. Verifies vehicle speed == `0 km/h` (when available) and warns about ignition-on / engine-off state and emissions readiness monitor reset.
  3. Requires explicit user confirmation in UI.
  4. Never bypasses Mode `0A` permanent DTCs.
