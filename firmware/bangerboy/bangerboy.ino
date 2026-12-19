// Bangerboy: ESP32-C3 + 1-channel relay, driven over Bluetooth LE by the web app.
//
// The app sends one FIRE command per trigger pull (how long the relay stays on, the time
// between shots, and the number of shots). The relay timing then runs here, on the chip, so
// Bluetooth jitter never makes the shots uneven.
//
// Wiring: relay VCC -> 5V, GND -> GND, IN -> GPIO4
// Board:  "ESP32C3 Dev Module", USB CDC On Boot: Enabled
//         OLED (optional): VCC -> 3V3, GND -> GND, SDA -> GPIO5, SCL -> GPIO6
// Libraries: NimBLE-Arduino 2.x, Adafruit SSD1306 (with Adafruit GFX)

#include <NimBLEDevice.h>
#include <driver/gpio.h>
#include <esp_timer.h>

#include "screen.h"

// ---------- Change these to match your board ----------
constexpr gpio_num_t RELAY_PIN = GPIO_NUM_4;
constexpr bool RELAY_ACTIVE_LOW = true;  // If the relay is ON while idle, set this to false.
constexpr gpio_num_t LED_PIN = GPIO_NUM_8;  // On-board LED of the C3 SuperMini (active low).
// ------------------------------------------------------

// The name phones show. The app uses the same one (app/src/kit.js).
constexpr char DEVICE_NAME[] = "Banger kit v2";
constexpr char SERVICE_UUID[] = "b4a60001-7c1e-4f0b-9d52-3e8c1a47b0e1";
constexpr char COMMAND_UUID[] = "b4a60002-7c1e-4f0b-9d52-3e8c1a47b0e1";
constexpr char STATUS_UUID[] = "b4a60003-7c1e-4f0b-9d52-3e8c1a47b0e1";

// App -> ESP32 (all numbers are little-endian uint16)
constexpr uint8_t OP_FIRE = 0x01;   // delayMs, onMs, periodMs, count
constexpr uint8_t OP_STOP = 0x02;   // count: finish after this many shots. 0 = relay off now.
constexpr uint8_t OP_ALIVE = 0x03;  // sent while firing, so a lost link turns the relay off
constexpr uint8_t OP_PING = 0x04;   // token (uint8)
// ESP32 -> app
constexpr uint8_t EV_RELAY = 0x01;  // on (uint8), shots fired (uint16)
constexpr uint8_t EV_PONG = 0x02;   // token (uint8)

// A mechanical relay needs about 10 ms to pull in and 5 ms to let go.
constexpr uint16_t MIN_ON_MS = 18;
constexpr uint16_t MIN_OFF_MS = 18;
constexpr uint16_t MAX_ON_MS = 1000;
constexpr uint16_t MAX_SHOTS = 200;
constexpr uint32_t LINK_TIMEOUT_MS = 1500;

struct Command {
  uint8_t op;
  uint16_t a, b, c, d;
};

struct Burst {
  bool active = false;
  int64_t startUs = 0;
  int64_t onUs = 0;
  int64_t periodUs = 0;
  uint16_t count = 0;
  uint16_t fired = 0;
};

QueueHandle_t commands;
NimBLECharacteristic* statusChr = nullptr;
Burst burst;
bool relayOn = false;
uint32_t lastHeardMs = 0;

void writeRelayPin(bool on) {
  gpio_set_level(RELAY_PIN, on != RELAY_ACTIVE_LOW ? 1 : 0);
  gpio_set_level(LED_PIN, on ? 0 : 1);
}

void setRelay(bool on) {
  if (on == relayOn) return;
  relayOn = on;
  writeRelayPin(on);
  screenFlash = on;
  screenShot = burst.fired;
  uint8_t event[] = {EV_RELAY, uint8_t(on), uint8_t(burst.fired & 0xFF), uint8_t(burst.fired >> 8)};
  statusChr->setValue(event, sizeof(event));
  statusChr->notify();
}

void stopNow() {
  burst.active = false;
  screenFiring = false;
  setRelay(false);
}

void startBurst(const Command& cmd) {
  const bool wasOn = relayOn;
  stopNow();

  const uint16_t onMs = constrain(cmd.b, MIN_ON_MS, MAX_ON_MS);
  const uint16_t periodMs = max<uint16_t>(cmd.c, onMs + MIN_OFF_MS);
  const uint16_t delayMs = wasOn ? max<uint16_t>(cmd.a, MIN_OFF_MS) : cmd.a;

  burst.startUs = esp_timer_get_time() + int64_t(delayMs) * 1000;
  burst.onUs = int64_t(onMs) * 1000;
  burst.periodUs = int64_t(periodMs) * 1000;
  burst.count = constrain(cmd.d, 1, MAX_SHOTS);
  burst.fired = 0;
  burst.active = true;
  screenShots = burst.count;
}

void handleCommand(const Command& cmd) {
  lastHeardMs = millis();
  switch (cmd.op) {
    case OP_FIRE:
      startBurst(cmd);
      break;
    case OP_STOP:
      if (cmd.a == 0) {
        stopNow();
      } else if (burst.active) {
        burst.count = min(burst.count, max(cmd.a, burst.fired));
      }
      break;
    case OP_PING: {
      uint8_t event[] = {EV_PONG, uint8_t(cmd.a)};
      statusChr->setValue(event, sizeof(event));
      statusChr->notify();
      break;
    }
  }
}

void runBurst() {
  if (!burst.active) return;
  if (millis() - lastHeardMs > LINK_TIMEOUT_MS) {
    stopNow();
    return;
  }

  const int64_t t = esp_timer_get_time() - burst.startUs;
  if (relayOn) {
    if (t >= int64_t(burst.fired - 1) * burst.periodUs + burst.onUs) setRelay(false);
  } else if (burst.fired >= burst.count) {
    burst.active = false;
    screenFiring = false;
  } else if (t >= int64_t(burst.fired) * burst.periodUs) {
    burst.fired++;
    setRelay(true);
    screenFiring = true;
  }
}

class CommandCallbacks : public NimBLECharacteristicCallbacks {
  void onWrite(NimBLECharacteristic* chr, NimBLEConnInfo&) override {
    const NimBLEAttValue value = chr->getValue();
    const uint8_t* p = value.data();
    const size_t n = value.size();
    if (n == 0) return;

    auto u16 = [&](size_t i) -> uint16_t { return i + 1 < n ? p[i] | (p[i + 1] << 8) : 0; };
    Command cmd = {p[0], 0, 0, 0, 0};
    switch (p[0]) {
      case OP_FIRE:
        if (n < 9) return;
        cmd.a = u16(1), cmd.b = u16(3), cmd.c = u16(5), cmd.d = u16(7);
        break;
      case OP_STOP:
        if (n < 3) return;
        cmd.a = u16(1);
        break;
      case OP_PING:
        if (n < 2) return;
        cmd.a = p[1];
        break;
      case OP_ALIVE:
        break;
      default:
        return;
    }
    xQueueSend(commands, &cmd, 0);
  }
};

class ServerCallbacks : public NimBLEServerCallbacks {
  void onConnect(NimBLEServer* server, NimBLEConnInfo& info) override {
    // 7.5-15 ms connection interval, for the lowest trigger delay the phone allows.
    server->updateConnParams(info.getConnHandle(), 6, 12, 0, 200);
    screenLinked = true;
    Serial.println("App connected");
  }
  void onDisconnect(NimBLEServer*, NimBLEConnInfo&, int) override {
    screenLinked = false;
    Command off = {OP_STOP, 0, 0, 0, 0};
    xQueueReset(commands);
    xQueueSend(commands, &off, 0);
    Serial.println("App disconnected, output off");
  }
};

void setup() {
  // Set the idle level before the pin becomes an output, so the relay does not click at boot.
  writeRelayPin(false);
  pinMode(RELAY_PIN, OUTPUT);
  pinMode(LED_PIN, OUTPUT);
  writeRelayPin(false);

  Serial.begin(115200);
  commands = xQueueCreate(16, sizeof(Command));
  screen::begin();

  NimBLEDevice::init(DEVICE_NAME);
  NimBLEDevice::setPower(9);

  NimBLEServer* server = NimBLEDevice::createServer();
  server->setCallbacks(new ServerCallbacks());
  server->advertiseOnDisconnect(true);

  NimBLEService* service = server->createService(SERVICE_UUID);
  statusChr = service->createCharacteristic(STATUS_UUID, NIMBLE_PROPERTY::READ | NIMBLE_PROPERTY::NOTIFY);
  NimBLECharacteristic* commandChr = service->createCharacteristic(
      COMMAND_UUID, NIMBLE_PROPERTY::WRITE | NIMBLE_PROPERTY::WRITE_NR);
  commandChr->setCallbacks(new CommandCallbacks());
  server->start();

  NimBLEAdvertising* advertising = NimBLEDevice::getAdvertising();
  advertising->addServiceUUID(SERVICE_UUID);
  advertising->enableScanResponse(true);
  advertising->setName(DEVICE_NAME);
  advertising->start();

  Serial.printf("%s ready\n", DEVICE_NAME);
}

void loop() {
  Command cmd;
  while (xQueueReceive(commands, &cmd, 0) == pdTRUE) handleCommand(cmd);
  runBurst();
  vTaskDelay(1);
}
