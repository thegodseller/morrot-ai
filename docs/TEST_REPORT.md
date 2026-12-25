# Test Report (`TEST_REPORT.md`)

## Summary
- **Command**: `./gradlew testDebugUnitTest assembleDebug --no-daemon`
- **Date**: 2026-12-25
- **Result**: **14 / 14 PASSED** (`0` failures, `0` errors, `0` skipped)

## Test Suites

| Test Suite | Tests | Failures | Errors | Time |
|---|---:|---:|---:|---:|
| `Elm327ParserAndConnectionTest` | 5 | 0 | 0 | 0.056s |
| `ObdProtocolAndDecodingTest` | 4 | 0 | 0 | 0.024s |
| `DiagnosticsAiAndRecordingTest` | 5 | 0 | 0 | 0.224s |

## Covered Scenarios
- ELM327 error tokens (`NO DATA`, `STOPPED`, `SEARCHING`, `UNABLE TO CONNECT`, `CAN ERROR`, `BUFFER FULL`, `?`)
- Negative ECU responses (`7F <SID> <NRC>`) and malformed responses
- Multi-ECU CAN frames (`7E8`, `7E9`) and single-byte Mode `04` positive response (`7E8 01 44`)
- Serialized `Mutex` command queue concurrency (max concurrent in-flight == 1)
- Bounded retry with exponential backoff on transient timeout
- Unexpected adapter disconnect state transition (`ConnectionState.Error`)
- Supported PID bitmap decoding (`0100`/`0120`/`0140`), PID decoding, Metric/Imperial conversions
- Explicit `DataQuality.UNSUPPORTED` for unsupported PIDs (never coerced to `0`)
- DTC decoding (`Mode 03/07/0A`), `0000` padding skip, VIN reading (`Mode 0902`), Freeze Frame (`Mode 02`)
- Guarded DTC clear (`Mode 04`) blocking when moving or unconfirmed
- Explainable `DiagnosticRuleEngine` (`INSUFFICIENT_DATA` guard, overheat, lean trim)
- `OfflineDtcCatalog` unknown-code non-fabrication check
- `OfflineAiMechanicProvider` Thai explanation & `AiResponseValidator`
- `RollingEventBuffer` 30s pre/post DTC capture & CSV/JSON export

## Hardware Verification Status
- **Physical OBD-II Adapter / Vehicle ECU**: **NOT YET RUNTIME_VERIFIED** (requires physical Android device + OBD-II adapter + vehicle).
- **ESP32 Hardware**: **NOT YET FLASHED / BENCH VERIFIED** (PlatformIO simulator source ready in `firmware/esp32/`).
