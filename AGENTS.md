# AGENTS.md — MorRot AI (หมอรถ AI)

## Project Identity
- **App Name**: MorRot AI (หมอรถ AI) — AI Car Doctor
- **Repository**: `thegodseller/morrot-ai` (Private)
- **Language**: Thai-first UI (default `th`), optional English (`en`). Source code, identifiers, and commit messages in English; progress & blocker communication with owner in Thai.

## Tech Stack & Constraints
- **Platform**: Android native (Kotlin, Jetpack Compose, Material 3, Coroutines, StateFlow, Room, DataStore)
- **SDK**: `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, JDK 17/21 compatible
- **Architecture**: Single `:app` module, clean MVVM + Repository pattern. No Hilt/Dagger/unnecessary DI frameworks.
- **Safety & Read-Only Default**:
  - Read-only OBD-II operations by default.
  - Mode `04` (Clear DTCs) MUST be explicitly user-initiated, require stationary vehicle + ignition on/engine off warning, save a diagnostic report first, explain emissions readiness reset, and require explicit confirmation.
  - No ECU flashing, no arbitrary raw vehicle commands in production, no immobilizer/actuator/safety-system access.
  - Never treat unsupported/missing PID data as `0` — represent `UNSUPPORTED`, `UNAVAILABLE`, `STALE`, `INVALID` explicitly.
- **Licensing**:
  - Never copy GPL-3.0 (`AndrOBD`, `OpenOBD`), unlicensed (`miskibin/obd2-dashboard`, `mguyco/obd2-dashboard`, `mironalin/carsense-app`, `razour08/OBD-Pro-Android`), or incompatible code.
  - All MorRot AI source code is independently written from public OBD-II / SAE J1979 / ELM327 specifications and clean architectural concepts.
- **Secrets & Privacy**:
  - Never embed API keys in source, resources, logs, or Git.
  - Never send VIN, GPS, or personal data to AI providers without explicit user consent.
  - Initial APK uses offline rule-based explanations and an explicitly labeled mock AI provider.
- **Git Rules**:
  - Never run `git add .`, `git add -A`, `git stash`, `git reset`, `git clean`, or `git push --force`.
  - Stage explicit file paths only.
  - Create backups under `backups/` before modifying critical existing config.
