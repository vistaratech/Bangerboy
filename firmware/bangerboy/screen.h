// The 0.96" OLED on top of the kit (SSD1306, 128 x 64, I2C). The kit also works without one.
//
// Wiring: VCC -> 3V3, GND -> GND, SCL -> GPIO6, SDA -> GPIO5
//
// Sending a picture takes about 25 ms, which is longer than one UZI shot. So the screen has its own task
// with the lowest priority: the shot timing in loop() always goes first.
#pragma once

#include <Adafruit_SSD1306.h>
#include <Wire.h>

constexpr int SCREEN_SDA = 5;
constexpr int SCREEN_SCL = 6;
constexpr uint8_t SCREEN_ADDRESS = 0x3C;
constexpr uint8_t SCREEN_ROTATION = 0;  // 2 if the picture is upside down

// Written by the rest of the program, read by the screen task.
volatile bool screenLinked = false;
volatile bool screenFlash = false;
volatile bool screenFiring = false;
volatile uint16_t screenShot = 0;
volatile uint16_t screenShots = 0;

namespace screen {

Adafruit_SSD1306 oled(128, 64, &Wire, -1);

void centred(const char* text, int y, uint8_t size) {
  oled.setTextSize(size);
  oled.setCursor((128 - int(strlen(text)) * 6 * size + size) / 2, y);
  oled.print(text);
}

/** The keycap with the B, as on the app. */
void drawLogo() {
  oled.drawRoundRect(40, 0, 48, 48, 11, SSD1306_WHITE);
  oled.drawRoundRect(41, 1, 46, 46, 10, SSD1306_WHITE);
  oled.fillRoundRect(48, 4, 32, 33, 7, SSD1306_WHITE);
  oled.setTextColor(SSD1306_BLACK);
  oled.setTextSize(4);
  oled.setCursor(54, 7);
  oled.print('B');
  oled.setTextColor(SSD1306_WHITE);
  centred("BANGER KIT v2", 55, 1);
}

/** Two eyes. `open` is their height in pixels, `look` moves them left or right. */
void drawEyes(int open, int look, const char* text) {
  const int radius = min(9, open / 2);
  for (int x : {30, 74}) oled.fillRoundRect(x + look, 25 - open / 2, 24, open, radius, SSD1306_WHITE);
  centred(text, 55, 1);
}

void drawShots(uint16_t shot, uint16_t shots, bool flash) {
  char big[6], small[8];
  snprintf(big, sizeof(big), "%u", shot);
  snprintf(small, sizeof(small), "/%u", shots);
  oled.setTextSize(shots < 100 ? 5 : 4);  // "100/100" still fits
  oled.setCursor(0, 6);
  oled.print(big);
  oled.setTextSize(2);
  oled.print(small);
  if (flash) {
    for (int i = 0; i < 8; i++) {
      static const int8_t dx[] = {0, 7, 10, 7, 0, -7, -10, -7}, dy[] = {-10, -7, 0, 7, 10, 7, 0, -7};
      oled.drawLine(114, 38, 114 + dx[i], 38 + dy[i], SSD1306_WHITE);
    }
    oled.fillCircle(114, 38, 5, SSD1306_WHITE);
  }
  oled.drawRect(0, 54, 128, 10, SSD1306_WHITE);
  oled.fillRect(2, 56, 124 * min(shot, shots) / max<uint16_t>(shots, 1), 6, SSD1306_WHITE);
}

void run(void*) {
  uint32_t firedAt = 0, blinkAt = 2500, lookAt = 4000;
  int look = 0;
  uint32_t shown = 0;

  oled.clearDisplay();
  drawLogo();
  oled.display();
  vTaskDelay(pdMS_TO_TICKS(1500));

  for (;;) {
    const uint32_t now = millis();
    if (screenFiring) firedAt = now;
    const bool counting = firedAt && now - firedAt < 900;  // keep the last number up for a moment
    const bool linked = screenLinked;

    int open = linked ? 34 : 4;  // asleep until the app connects
    if (linked && now > blinkAt) {
      open = 5;
      if (now > blinkAt + 140) blinkAt = now + random(1800, 5200);
    }
    if (now > lookAt) {
      look = linked ? int(random(-1, 2)) * 8 : 0;
      lookAt = now + random(900, 3500);
    }

    // Only a changed picture is sent.
    const uint32_t picture = counting ? 0x80000000u | (uint32_t(screenShot) << 16) | (uint32_t(screenShots) << 1) | screenFlash
                                      : 0x40000000u | (linked ? 0x10000u : 0) | (uint32_t(look + 16) << 8) | open;
    if (picture != shown) {
      shown = picture;
      oled.clearDisplay();
      if (counting) drawShots(screenShot, screenShots, screenFlash);
      else drawEyes(open, look, linked ? "READY" : "OPEN THE APP");
      oled.display();
    }
    vTaskDelay(pdMS_TO_TICKS(20));
  }
}

/** Starts the screen, if there is one. */
void begin() {
  Wire.begin(SCREEN_SDA, SCREEN_SCL, 400000);
  Wire.beginTransmission(SCREEN_ADDRESS);
  if (Wire.endTransmission() != 0) {
    Serial.println("No OLED found, working without it");
    Wire.end();
    return;
  }
  if (!oled.begin(SSD1306_SWITCHCAPVCC, SCREEN_ADDRESS, false, false)) return;
  Wire.setClock(400000);
  oled.setRotation(SCREEN_ROTATION);
  oled.setTextColor(SSD1306_WHITE);
  oled.setTextWrap(false);
  xTaskCreate(run, "screen", 4096, nullptr, tskIDLE_PRIORITY, nullptr);
}

}  // namespace screen
