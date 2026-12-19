# Bangerboy

12 gun sounds + 1-channel relay. FIRE press panna sound-um relay-um onna work aagum.
Phone/PC browser → Bluetooth → ESP32-C3 → relay.

## 1. Wiring

| Relay module | ESP32-C3 |
| ------------ | -------- |
| VCC          | 5V       |
| GND          | GND      |
| IN           | GPIO4    |

0.96 inch OLED irundha (illaama-um work aagum):

| OLED | ESP32-C3 |
| ---- | -------- |
| VCC  | 3V3      |
| GND  | GND      |
| SCL  | GPIO6    |
| SDA  | GPIO5    |

3D print box (STL), 230V wiring, safety: [hardware/README.md](hardware/README.md)

## 2. ESP32-C3 firmware

Arduino IDE-la `firmware/bangerboy/bangerboy.ino` open pannunga.

- Library: **NimBLE-Arduino** (2.x), **Adafruit SSD1306** (Adafruit GFX-um serndhu varum)
- Board: **ESP32C3 Dev Module**
- USB CDC On Boot: **Enabled**

Upload panna apram, summa irukkum podhe relay ON-la irundha, file-oda top-la
`RELAY_ACTIVE_LOW` ah `false` nu maathi marubadiyum upload pannunga.

## 3. App

```
cd app
npm install
npm run dev
```

Chrome-la `http://localhost:5173` open panni, login pannunga. Apram **Connect Banger kit v2** (phone-la
**Connect**) → list-la **Banger kit v2** select pannunga.

### Login + database

Oru login mattum dhaan irukkum. Adhu dhaan app-a open pannum, setups-a save pannum.

- Database address `app/.env` file-la `DATABASE_URL`-a irukku. Adha yaarukkum anuppaadheenga, git-la podaadheenga.
- Email illa password maatha (pazhaya login work aagaadhu, setups appadiye irukkum):

```
cd app
npm run set-login -- pudhu@email.com pudhu-password
```

- 15 nimishathula 10 thadava thappu password pota, andha internet connection-la irundhu login block aagum.
- Oru thadava login panna apram internet illaama-um app open aagum. Save/Delete-ku mattum internet venum.

## 4. Website (Vercel)

Website: https://app-five-liard-13.vercel.app

GitHub `main`-ku push panna, Vercel thaanave pudhu version podum. Vercel project settings: **Root Directory** `app`,
**Environment Variable** `DATABASE_URL`. Database password maathina, Vercel-layum pudhusa pottu **Redeploy** pannunga.

Browser Bluetooth Android Chrome-layum computer Chrome-layum mattum work aagum.

## 5. Android app

`android/` folder-la irukku. Idhu native app (Kotlin, Jetpack Compose): website-a open panradhu illa. Sound, Bluetooth,
screens ellam phone-oda sondha vazhila odum. Android 8 illa adhukku mela venum.

- Login-um setups save-um mattum internet use pannum. Oru thadava login panna apram internet illaama-um app odum.
- Server address `android/gradle.properties`-la `bangerboy.server`. Adhu app-kullaye irukkum, app adha kekkaadhu.

Build panna (Android SDK, JDK 17):

```
cd android
gradlew testDebugUnitTest
gradlew assembleRelease
```

APK: `android/app/build/outputs/apk/release/app-release.apk`. Test pictures: `android/app/build/screens`.

Play Store-la poda sondha signing key venum: `android/app/build.gradle.kts`-la `signingConfig`.

## Maathanum na

- **Real gun recording:** `app/public/sounds/ak47.wav`, `android/app/src/main/res/raw/ak47.wav` maari adhe file
  name-la replace pannunga (16-bit WAV).
  Bang-ku munnadi irukkura silence-a cut pannidunga, illana relay munnadiye click aagum.
- **Ovvoru gun-oda timing:** app-la **Settings** → gun select pannunga → maathunga → FIRE panni paarunga.
  - Time between shots: 36 - 2000 ms
  - ON time: 18 - 1000 ms
  - Shots in one pull (Auto): 1 - 200
  - Maathinadhu andha device-la mattum irukkum. **Setups**-la name potu **Save** panna database-la save
    aagum; endha device-la login pannalum **Load** pannalaam.
  - Ella device-kum default maathanumna `app/src/guns.js`-um `android/.../Guns.kt`-um: `periodMs`, `onMs`, `mag`.
- **Colour theme:** app-la **Settings → Colour theme**. Pudhu theme add panna `app/src/theme.js`-um `android/.../Theme.kt`-um.
- **App icon:** `app/public/icon.svg` maathi `npm run icons`.
- **Hardware name (Banger kit v2):** moonu edathula maathanum: `app/src/kit.js`, `android/.../KitLink.kt`-la `KIT`, `.ino` file-la `DEVICE_NAME`.
- **Relay pin:** `.ino` file-la `RELAY_PIN`.

## Safety

- Bluetooth cut aana, illa app 1.5 second-ku pesalana, relay thaanave OFF aagum.
- Relay minimum 18 ms ON, 18 ms OFF. Adhukku mela vegama poga firmware vidaadhu.
- UZI 1 nimishathukku 1250 click. Saadharana (mechanical) relay ippadi adikkadi pona seekiram
  theyum. LED, motor maari DC load-ku MOSFET module use panna nalladhu.
