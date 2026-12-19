# Bangerboy

12 gun sounds + 1-channel relay. FIRE press panna sound-um relay-um onna work aagum.
Phone/PC browser → Bluetooth → ESP32-C3 → relay.

## 1. Wiring

| Relay module | ESP32-C3 |
| ------------ | -------- |
| VCC          | 5V       |
| GND          | GND      |
| IN           | GPIO4    |

## 2. ESP32-C3 firmware

Arduino IDE-la `firmware/bangerboy/bangerboy.ino` open pannunga.

- Library: **NimBLE-Arduino** (2.x)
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

## 4. Vercel-la hosting

`app/vercel.json` ready-a irukku. Neenga panna vendiyadhu:

1. vercel.com → **Add New → Project** → GitHub-la `Bangerboy` repo import pannunga.
2. **Root Directory**: `app` select pannunga. (Idhu marandha build fail aagum.)
3. **Environment Variables**-la add pannunga: name `DATABASE_URL`, value `app/.env` file-la irukkura adhe address.
4. **Deploy**. Apram `https://...vercel.app` link-a open panni login pannunga.

Adhukku apram GitHub-ku push panna podhum, Vercel thaanave pudhu version podum.

Browser Bluetooth-ku `https://` address kattayam venum. Vercel link adhukku podhum. Android Chrome-la open panni
Menu → **Add to Home screen** kudutha app maari varum. iPhone Safari-la web Bluetooth illa, sound mattum varum.

## 5. Android APK

APK-kulla app, sounds ellam irukku. Login-um Setups-um mattum Vercel website-a use pannum, so **mudhalla Vercel-la
host pannunga**. App-la mudhal thadava login pannum podhu **Website link** kekkum: unga `...vercel.app` link-a podunga.

Marubadi build panna (Android SDK + JDK 17 illa 21 venum):

```
cd app
npm run android
cd android
gradlew assembleDebug
```

APK inga varum: `app/android/app/build/outputs/apk/debug/app-debug.apk`

Website link-a APK-kulaye vekkanumna, `npm run android`-ku munnadi `app/.env.android` file-la idha podunga. Apram app
link kekkaadhu:

```
VITE_SERVER_URL=https://unga-link.vercel.app
```

## Maathanum na

- **Real gun recording:** `app/public/sounds/ak47.wav` maari adhe file name-la replace pannunga.
  Bang-ku munnadi irukkura silence-a cut pannidunga, illana relay munnadiye click aagum.
- **Ovvoru gun-oda timing:** app-la **Settings** → gun select pannunga → maathunga → FIRE panni paarunga.
  - Time between shots: 36 - 2000 ms
  - ON time: 18 - 1000 ms
  - Shots in one pull (Auto): 1 - 200
  - Maathinadhu andha device-la mattum irukkum. **Setups**-la name potu **Save** panna database-la save
    aagum; endha device-la login pannalum **Load** pannalaam.
  - Ella device-kum default maathanumna `app/src/guns.js`-la `periodMs`, `onMs`, `mag`.
- **Colour theme:** app-la **Settings → Colour theme**. Pudhu theme add panna `app/src/theme.js`-la `THEMES`.
- **App icon:** `app/public/icon.svg` maathi `npm run icons`.
- **Hardware name (Banger kit v2):** moonu edathula maathanum: `app/src/kit.js`, `app/capacitor.config.json`, `.ino` file-la `DEVICE_NAME`.
- **Relay pin:** `.ino` file-la `RELAY_PIN`.

## Safety

- Bluetooth cut aana, illa app 1.5 second-ku pesalana, relay thaanave OFF aagum.
- Relay minimum 18 ms ON, 18 ms OFF. Adhukku mela vegama poga firmware vidaadhu.
- UZI 1 nimishathukku 1250 click. Saadharana (mechanical) relay ippadi adikkadi pona seekiram
  theyum. LED, motor maari DC load-ku MOSFET module use panna nalladhu.
