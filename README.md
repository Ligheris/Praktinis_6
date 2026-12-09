# Meteo Žemėlapis (`Praktikos_darbas_6`)

„Android“ mobilioji programėlė, skirta Lietuvos vietovių orų prognozėms peržiūrėti interaktyviame žemėlapyje, naudojant **Meteo.lt** viešąjį API, **OpenStreetMap** (`osmdroid`) žemėlapius ir **Firebase Authentication**.

## Pagrindinės funkcijos

- **Vartotojų autentifikacija (`AuthActivity`)**: prisijungimas ir registracija el. paštu bei slaptažodžiu per **Firebase Authentication**. Prieiga prie žemėlapio ir Meteo.lt API užklausų leidžiama tik prisijungusiems vartotojams.
- **Interaktyvus žemėlapis (`MainActivity`)**: Lietuvos vietovių atvaizdavimas **OpenStreetMap** (`TileSourceFactory.MAPNIK`) žemėlapyje su priartinimo ir kelių lietimų valdymu.
- **Paieška ir filtravimas**: vietovių filtravimas pagal pavadinimą ir savivaldybę (iki 250 žymeklių vienu metu, kad žemėlapis išliktų spartus).
- **Ilgalaikės orų prognozės**: paspaudus ant vietovės žymeklio, iš `api.meteo.lt/v1` parsiunčiama ir atvaizduojama ilgalaikė orų prognozė.
- **Lokali duomenų talpykla (`LocalWeatherCache`)**: vietovių sąrašas ir iki 20 paskutinių peržiūrėtų prognozių (LRU principu) išsaugomi `SharedPreferences`, todėl duomenis galima peržiūrėti ir be interneto ryšio.

## Technologijos ir bibliotekos

- **Kalba**: Java 11
- **Android SDK**: `minSdk 33`, `targetSdk 37`, `compileSdk 37`
- **UI**: Material Components (`com.google.android.material:material`), `ConstraintLayout`, `AppCompat`
- **Autentifikacija**: Firebase Authentication (`firebase-bom:33.7.0`, `firebase-auth`)
- **Žemėlapis**: `org.osmdroid:osmdroid-android:6.1.20`
- **Duomenų šaltinis ir JSON**: [Meteo.lt API v1](https://api.meteo.lt/v1), `com.google.code.gson:gson:2.11.0`
- **Testavimas**: JUnit 4, AndroidX Test, Espresso

## Projekto struktūra

```text
app/src/main/java/com/example/praktikos_darbas_6/
├── AuthActivity.java              # Prisijungimo ir registracijos ekranas
├── MainActivity.java              # Pagrindinis žemėlapio, filtrų ir prognozės ekranas
├── data/
│   ├── MeteoApiClient.java        # Asinchroninis Meteo.lt REST API klientas
│   └── LocalWeatherCache.java     # Vietovių ir prognozių talpykla (SharedPreferences)
└── model/
    ├── Coordinates.java           # Geografinės koordinatės
    ├── ForecastResponse.java      # Orų prognozės atsakymo modelis
    └── Place.java                 # Vietovės modelis
```

## Paleidimas ir konfigūracija

1. Klonuokite repozitoriją:
   ```bash
   git clone https://github.com/Ligheris/Praktinis_6.git
   ```
2. **Firebase konfigūracija**:
   - „Firebase Console“ susikurkite projektą ir įjunkite **Email/Password** prisijungimo būdą.
   - Pridėkite „Android“ programėlę su paketo pavadinimu `com.example.praktikos_darbas_6`.
   - Atsisiųskite `google-services.json` ir įkelkite jį į `app/` katalogą (`app/google-services.json`).
   - *(Be `google-services.json` projektas sukompiliuojamas, tačiau prisijungimo mygtukai bus išjungti.)*
3. Atidarykite projektą per **Android Studio** arba sukompiliuokite per komandinę eilutę:
   ```bash
   ./gradlew assembleDebug
   ```

## Testai

Vienetinius (*unit*) testus (įskaitant `LocalWeatherCacheTest`) galite paleisti komanda:

```bash
./gradlew testDebugUnitTest
```
