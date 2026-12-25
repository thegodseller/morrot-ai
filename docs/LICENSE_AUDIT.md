# License Audit (`LICENSE_AUDIT.md`)

## 1. Reference Repositories License Matrix

| # | Repository | Commit SHA | Detected License | Commercial Reuse Status | Action in MorRot AI |
|---|---|---|---|---|---|
| 1 | `fr3ts0n/AndrOBD` | `8f2a7c955cb8e7038a73a64cc61dc220a4eadf06` | `GPL-3.0` | **Incompatible** (Strong Copyleft) | Concept study only; **zero code copied** |
| 2 | `Joost-vanAndel/OBDvis` | `17d80d60996a556021d1f2dc9ae7a7b056e05b0d` | `Apache-2.0` | Permissive (with attribution) | Independent implementation of rule-based diagnostics |
| 3 | `3badguys/Free_OBD` | `2dfc931eb4ee9bafed17304d2480d0224482dc50` | `Apache-2.0` | Permissive (with attribution) | Independent implementation of Room entities |
| 4 | `JaKuBisz/OBD2AI` | `59aeb8c88cd8e6771290247ca0ae00bd0eef356b` | `Apache-2.0` | Permissive (with attribution) | Independent implementation of AI context interface |
| 5 | `catsmoker/OBD2AI` | `083953249b5feb5887c2a229938cf68c6fc67ff7` | `Apache-2.0` | Permissive (with attribution) | Independent implementation; ad SDKs excluded |
| 6 | `mironalin/carsense-app` | `d7e3b89be831725ff3631a1b354f87026c396d87` | **Unlicensed** (`null`) | **Incompatible** (All Rights Reserved) | **Zero code copied** |
| 7 | `miskibin/obd2-dashboard` | `1c9326f0e33949312b4240f793578f143e9dc602` | **Unlicensed** (`null`) | **Incompatible** (All Rights Reserved) | **Zero code copied**; standard public GATT UUIDs only |
| 8 | `Foadsf/OpenOBD` | `a269071ea1eb799d273208692657b11927446999` | `GPL-3.0` | **Incompatible** (Strong Copyleft) | Concept study only; **zero code copied** |
| 9 | `mguyco/obd2-dashboard` | `c6412568c8779ab91b1a41c76b9017cab7ef3d55` | **Unlicensed** (`null`) | **Incompatible** (All Rights Reserved) | **Zero code copied** |
| 10 | `razour08/OBD-Pro-Android` | `c16d3fbaebc9ded3c22dbcd692cfabf3d194d553` | **Unlicensed** (`null`) | **Incompatible** (All Rights Reserved) | **Zero code copied** |

## 2. MorRot AI Dependency & Dataset Licensing

All Android dependencies used in MorRot AI are standard, commercially permissive libraries:
- **AndroidX / Jetpack Compose / Material 3 / Room / DataStore / Navigation**: `Apache-2.0`
- **Kotlin Standard Library & Coroutines**: `Apache-2.0`
- **JUnit 4 / Kotlinx Coroutines Test**: `EPL-1.0` / `Apache-2.0`

### Offline DTC Dataset
- Standard SAE J2012 generic OBD-II DTC definitions (`P0xxx`, `P2xxx`, `U0xxx`, `C0xxx`, `B0xxx`) are curated and authored directly for MorRot AI in Thai and English based on public SAE J2012 / ISO 15031-6 standard fault code definitions, with no proprietary OEM database scraping or GPL dataset inclusion.
- Unknown codes are explicitly reported as **รหัสเฉพาะผู้ผลิต / ยังไม่มีคำอธิบายในฐานข้อมูลออฟไลน์** (Manufacturer-specific / Not in offline database) rather than fabricated.
