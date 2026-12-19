# Banger kit v2 case

Kaiku adakkamana keycap box: ESP32-C3 SuperMini + 50 x 26 mm relay module + 0.96 inch OLED. Size **69 x 55 x 31 mm**.

![Case](preview.png)

**Screw engayum illa.** Keycap dhaan full box: adha thalaikeezha vechu boards-a ulla vechu, keezha plate-a amukkina
4 pakkamum "tak"-nu plug aagum.
Ulla wall irukku: ESP32 + USB oru pakkam, **230V wire innoru pakkam**. 3 chinna control wire mattum oru chinna vazhiya pogum.

## Files (`stl/`)

| File | Colour |
| --- | --- |
| `keycap.stl` | Ivory / cream |
| `plate.stl` | Black |
| `panel-left-red.stl` | Red |
| `panel-front-blue.stl` | Blue |
| `panel-right-amber.stl` | Yellow |
| `screen-frame.stl` | Black |

Ellam onnonnu. `step/` folder-la adhe parts STEP format-la irukku: mould panravanga adha kepaanga.

## Print settings (fast, kammi filament)

| Setting | `keycap`, `plate` | `panel-...`, `screen-frame` |
| --- | --- | --- |
| Layer | **0.28 mm** | 0.2 mm |
| Walls | **3** | 3 |
| Top / bottom layers | 3 | 3 |
| Infill | **15%** | - |
| Support | **OFF** | OFF |
| Brim | OFF (corner thookina mattum ON) | OFF |

- 0.4 mm nozzle. Mothama sumaar **38 g**.
- Ellam 2 mm wall, so 3 walls pota full solid-a dhaan varum. **Walls-a 3-ku keezha kuraikkaadheenga**, adhu dhaan
  230V-ku safety.
- Innum kammi venumna 3 panel-um print pannaama, colour sticker ottunga.
- `keycap` print aana apram, screen idathula irukkura **2 mellisa sevuru** (support-ku vechadhu) pliers-la odachu
  edunga. Keezha irukkura floor-a thodaadheenga: adhu dhaan screen-a 230V-la irundhu pirikkudhu.
- Mudhalla saadha PLA-la `keycap` + `plate` mattum print panni, boards ukkarudha nu paarunga (**230V illaama**).
- 230V-oda use panra box-ku **flame retardant (UL94 V-0) PETG, ABS illa PC** mattum. Filament packet-la V-0 rating
  2 mm illa adhukku keezha thickness-ku irukka paarunga. Saadha PLA soodula ilagum, theeyum pidikkum.

Board ukkarala-na, scale vechu alandhu `case.py` top-la size maathi marubadi run pannunga.

## Vaanga vendiyadhu

- 0.96 inch OLED, SSD1306, **4 pin I2C** (27 x 27 illa 27.3 x 27.8 mm board)
- Zip tie, 2.5 mm agalam, 100 mm neelam: 2 (cable-a pidikka)
- Rubber feet: 4 (venumna, plate keezha otta)
- 2 core round cable, 0.75 mm2, 5 - 6.5 mm thadimana
- 2A fuse irukkura plug illa inline fuse

## Assembly

1. Plate-a mattum oru thadava keycap-la amukki, thirandhu paarunga. Romba tight illa loose-na `case.py`-la `BEAD`
   maathunga (perusu = tight).
2. Red, blue, yellow panel double side tape illa super glue pottu ottunga.
3. OLED-la neela header pin irundha vetti edunga, box-la adhukku idam illa. Wire-a neradiya solder pannunga.
   4 wire-a screen floor-la irukkura hole vazhiya ESP32 pakkam vidunga:

| OLED | ESP32-C3 |
| --- | --- |
| VCC | **3V3** (5V illa) |
| GND | GND |
| SCL | GPIO6 |
| SDA | GPIO5 |

4. OLED-a pin pakkam **pinnadi (cable pakkam)** irukkura maari vechu, mela black frame-a **amukkunga**, adhuve pidichukkum.
5. 3 control wire-a mudhalla solder pannunga:

| Relay | ESP32-C3 |
| --- | --- |
| VCC | 5V |
| GND | GND |
| IN | GPIO4 |

6. Keycap-a thalaikeezha vaiyunga. ESP32-a USB pakkam mudhalla hole-la nuzhaichu amukkunga.
7. Relay-a vaiyunga: **3 control wire pakkam USB pakkam**, 230V terminal innoru pakkam.
8. Cable-a pinnadi hole vazhiya ulla vidunga. Outer jacket saddle-a thaandi 2 mm ulla varanum.
9. 2 zip tie-a saddle-la irukkura hole vazhiya vittu, cable-a suthi nalla tight pannunga, vaal-a vetti edunga. Cable-a nalla izhuthu paarunga, **konjam kooda nagara koodaadhu**.
10. Cable-oda 2 wire: onnu relay **COM**, innonnu relay **NO**. Bare copper veliya theriya koodaadhu.
11. Plate-a neradiya vechu 4 pakkamum amukkunga, "tak"-nu kekkanum. Suthi idaiveli irukka koodaadhu.

**Thirakka:** plug kazhattitu, USB pakkam keezha irukkura chinna kuzhi-la flat screwdriver vechu thirugunga.

## Screen enna kaattum

![Screen](screens.png)

- Switch on: B logo
- App connect aagala: thoongura kan, **OPEN THE APP**
- Connect aana: kan thirandhu simittum, **READY**
- Fire: shot count, flash, progress bar

Picture thalaikeezha vandha `firmware/bangerboy/screen.h`-la `SCREEN_ROTATION` 2 aakkunga. Frame window-la picture
sariya nadula varala-na `case.py`-la `WINDOW_UP` maathunga. OLED illaama-um kit work aagum.

## 230V eppadi connect panradhu

Box chinnadhaaga, adhu **Live wire-a mattum** cut pannum, veettu wall switch maari. Cable-oda oru wire plug-oda Live-ku,
innonnu load-ku. Neutral-um Earth-um box-kulla varaadhu, load-ku neradiya pogum. Andha joint-a veliya oru
connector box-la pannunga. Plug kazhatti vechuttu pannunga, oru electrician kitta check pannikonga.

## Vikkaradhukku munnadi kattayam paakanum

1. **Indha relay vegathukku thaangaadhu.** Songle SRD datasheet: load-oda **30 switch / nimisham**, load illaama 300,
   life 1,00,000 switch. App-la AK-47 600 / nimisham, UZI 1250. Contact ottikittu **load ON-laye ninnudalaam**.
   Product-ku SSR (solid state relay) venum.
2. **Relay isolation kammi.** Coil - contact naduvula 1500V test dhaan. Customer USB port-a thoduvaanga, adhukku
   saadharanama 3000V test-ku mela venum. Box-aala idha sari panna mudiyaadhu.
3. **Box thaanaa thirakka koodaadhu.** Snap mattum pota, keezha vizhundha thirakkalaam, ulla 230V irukku. Test mudinju
   customer-ku pogura box-a plate orathula super glue pottu (illa ultrasonic weld) **nirandharama** moodunga, mobile
   charger maari.
4. **Zip tie pidippu, box, full product** ellam oru electrical safety lab-la test panni certificate vaanganum. Idhu innum
   endha lab-layum test aagala.

## Size maatha

```
pip install build123d trimesh manifold3d rtree scipy pillow
python hardware/case.py
python hardware/check.py
```

`check.py` paakuradhu: parts modhudha, neradiya assemble aagudha, 1 mm kambi veliya irundhu ulla poguma, 230V pakkam
wall thickness, snap pidikkudha, support illaama print aaguma.
