/**
 * MorRot AI (หมอรถ AI) — Phase A ESP32 BLE OBD-II Gateway Simulator
 *
 * Exposes Nordic UART Service (NUS) over BLE:
 *   Service UUID: 6E400001-B5A3-F393-E0A9-E50E24DCCA9E
 *   RX (Write)  : 6E400002-B5A3-F393-E0A9-E50E24DCCA9E
 *   TX (Notify) : 6E400003-B5A3-F393-E0A9-E50E24DCCA9E
 *
 * SAFETY NOTICE:
 * - Phase A is a bench simulator ONLY. No CAN/TWAI transmission is enabled.
 * - Never connect vehicle 12V or CAN-H/CAN-L directly to ESP32 pins.
 */

#include <Arduino.h>
#include <NimBLEDevice.h>

static const char* DEVICE_NAME = "MorRot-ESP32-GW";
static const char* NUS_SERVICE_UUID = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E";
static const char* NUS_RX_UUID      = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E";
static const char* NUS_TX_UUID      = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E";

static NimBLECharacteristic* txChar = nullptr;
static bool clientConnected = false;
static String rxBuffer;
static uint32_t simTick = 0;

static void sendResponse(const String& resp) {
    if (!clientConnected || txChar == nullptr) return;
    String payload = resp + "\r\n>";
    txChar->setValue((uint8_t*)payload.c_str(), payload.length());
    txChar->notify();
}

static String handleAtOrObdCommand(String cmd) {
    cmd.trim();
    cmd.toUpperCase();
    cmd.replace(" ", "");
    simTick++;

    if (cmd == "ATZ")   return "ELM327 v2.3 (MorRot-ESP32-Sim v1.0.0)";
    if (cmd == "ATI")   return "MorRot-ESP32-GW v1.0.0";
    if (cmd == "ATE0" || cmd == "ATL0" || cmd == "ATS0" || cmd == "ATH1" || cmd.startsWith("ATSP")) return "OK";
    if (cmd == "ATRV")  return "13.9V";
    if (cmd == "ATDPN") return "A6";
    if (cmd == "0100")  return "7E8 06 41 00 98 18 00 01"; // 01, 04, 05, 0C, 0D, 20
    if (cmd == "0120")  return "NO DATA";
    if (cmd == "0104")  return "7E8 03 41 04 4A";
    if (cmd == "0105")  return "7E8 03 41 05 80"; // 88C
    if (cmd == "010C") {
        uint16_t rpmRaw = (820 + (simTick % 12) * 35) * 4;
        char buf[32];
        snprintf(buf, sizeof(buf), "7E8 04 41 0C %02X %02X", (rpmRaw >> 8) & 0xFF, rpmRaw & 0xFF);
        return String(buf);
    }
    if (cmd == "010D")  return "7E8 03 41 0D 00"; // 0 km/h
    if (cmd == "03")    return "7E8 02 43 00";
    if (cmd == "07")    return "7E8 02 47 00";
    if (cmd == "0A")    return "7E8 02 4A 00";
    return "NO DATA";
}

class ServerCallbacks : public NimBLEServerCallbacks {
    void onConnect(NimBLEServer* pServer) override {
        clientConnected = true;
    }
    void onDisconnect(NimBLEServer* pServer) override {
        clientConnected = false;
        NimBLEDevice::startAdvertising();
    }
};

class RxCallbacks : public NimBLECharacteristicCallbacks {
    void onWrite(NimBLECharacteristic* pCharacteristic) override {
        std::string val = pCharacteristic->getValue();
        for (char c : val) {
            if (c == '\r' || c == '\n') {
                if (rxBuffer.length() > 0) {
                    String reply = handleAtOrObdCommand(rxBuffer);
                    rxBuffer = "";
                    sendResponse(reply);
                }
            } else {
                rxBuffer += c;
            }
        }
    }
};

void setup() {
    Serial.begin(115200);
    NimBLEDevice::init(DEVICE_NAME);
    NimBLEServer* server = NimBLEDevice::createServer();
    server->setCallbacks(new ServerCallbacks());

    NimBLEService* service = server->createService(NUS_SERVICE_UUID);
    txChar = service->createCharacteristic(NUS_TX_UUID, NIMBLE_PROPERTY::NOTIFY);
    NimBLECharacteristic* rxChar = service->createCharacteristic(NUS_RX_UUID, NIMBLE_PROPERTY::WRITE | NIMBLE_PROPERTY::WRITE_NR);
    rxChar->setCallbacks(new RxCallbacks());

    service->start();
    NimBLEAdvertising* adv = NimBLEDevice::getAdvertising();
    adv->addServiceUUID(NUS_SERVICE_UUID);
    adv->start();
    Serial.println("MorRot ESP32 BLE Gateway Simulator ready.");
}

void loop() {
    delay(50);
}
