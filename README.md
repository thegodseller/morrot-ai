# หมอรถ AI (MorRot AI) — AI Car Doctor

**MorRot AI** เป็นแอปพลิเคชันวิเคราะห์และตรวจเช็คสภาพรถยนต์ผ่านพอร์ต **OBD-II** บน Android ที่ออกแบบมาเพื่อผู้ใช้ในประเทศไทย (Thai-first UI + English toggle) ทำงานแบบ **Offline-First** โดยไม่ต้องพึ่งอินเทอร์เน็ต โฆษณา หรือการสมัครสมาชิก

## ความสามารถหลัก (Key Features)
- **Hardware Connection Engine**: รองรับ Bluetooth Classic (SPP), Bluetooth Low Energy (BLE GATT หลายโปรไฟล์: `FFF0`, `18F0`, `FFE0`, Nordic UART), Wi-Fi TCP (`192.168.0.10:35000`), และ **Demo Mode (10 สถานการณ์จำลอง)** พร้อมคิวคำสั่งแบบ Serialized (`Mutex`) ป้องกันคำสั่งซ้อนทับ
- **OBD-II Protocol Engine**: ค้นหา Supported PID Bitmap (`0100`/`0120`/`0140`), อ่านค่าสด (Mode 01), Freeze Frame (Mode 02), Stored/Pending/Permanent DTCs (Mode 03/07/0A), VIN (Mode 09), และการล้างโค้ดแบบมีระบบป้องกัน (Mode 04 Guarded)
- **Offline Smart Diagnostic Engine**: วิเคราะห์ข้อมูลต่อเนื่องหลายตัวอย่าง (ป้องกันการสรุปผลจากค่ากระโดดชั่วคราว) พร้อมระบุบริบทการขับขี่ ความมั่นใจ ข้อจำกัด และผล `INSUFFICIENT_DATA` เมื่อข้อมูลไม่ครบ
- **AI Mechanic (ออฟไลน์)**: อธิบายโค้ดปัญหาเป็นภาษาไทยที่เข้าใจง่าย พร้อมแนวทางตรวจเช็คเบื้องต้นอย่างปลอดภัย (ไม่ส่ง VIN/GPS ออกนอกเครื่อง)
- **Data Recorder & Garage**: บันทึกโปรไฟล์รถหลายคัน, ประวัติทริป, Rolling Buffer 30 วินาทีก่อน-หลังเกิด DTC, และส่งออก CSV/JSON ผ่าน Storage Access Framework
- **ESP32 BLE Gateway Simulator (`firmware/esp32/`)**: เฟิร์มแวร์จำลองสำหรับทดสอบบนโต๊ะ (Bench Simulation) ผ่าน Nordic UART Service

## การติดตั้งและทดสอบ (Build & Install)
```bash
./gradlew testDebugUnitTest assembleDebug
```
ไฟล์ APK จะอยู่ที่ `app/build/outputs/apk/debug/app-debug.apk`

## ความปลอดภัย (Safety Notice)
- แอปพลิเคชันนี้เป็นเครื่องมือช่วยวิเคราะห์เบื้องต้น **ไม่สามารถใช้แทนช่างผู้เชี่ยวชาญได้**
- ทำงานแบบ **Read-only เป็นค่าเริ่มต้น** ไม่มีการแฟลชกล่อง ECU หรือสั่งงานอุปกรณ์ความปลอดภัยของรถ
- ดูรายละเอียดเพิ่มเติมใน [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/HARDWARE_SETUP.md](docs/HARDWARE_SETUP.md), และ [docs/ESP32_SETUP.md](docs/ESP32_SETUP.md)
