# hptm, apka

**hptm** (high speed traveling mock) to fake gps na androida, który naprawdę *jedzie*. hamuje przed zakrętem,
stoi na światłach, wyprzedza, utknie w korku. trasę i cały przejazd liczy serwer (repo `hptm`), telefon tylko
odtwarza gotowe próbki i podaje je jako lokalizację (gps, sieć i fused, więc łapią to też apki z google play).

> ⚠️ do testowania własnych apek i zabawy. lokalizacja z hptm ma flagę „mock” i niczego nie ukrywamy.

## co umie

- jazda po trasie liczonej przez serwer: profile, postoje, stacje, przerwy co 2 h, start o godzinie
- sterowanie z panelu www (realtime) albo z telefonu, tempo ×1-×10, skok w dowolne miejsce trasy
- mapa z korkami, sygnalizacją, znakami stop, przejściami, przejazdami i fotoradarami
- **nagrywanie prawdziwej jazdy**: jedziesz naprawdę, potem odtwarzasz to na dowolnym telefonie
- wykres prędkości z ograniczeniami, zielona fala, własne profile prędkości
- kafelek w szybkich ustawieniach, start z powiadomienia, działa w tle

## na telefonie

1. opcje programisty → „wybierz aplikację do pozorowania lokalizacji” → **hptm**
2. zgoda na lokalizację i powiadomienia
3. w panelu www: urządzenia → dodaj → zeskanuj qr zwykłym aparatem (albo wpisz kod w apce)

## budowanie

```sh
./gradlew :ride:test testDebugUnitTest :app:assembleDebug -PserverUrl=https://twoj-serwer
```

`serverUrl` może zostać pusty, bo kod qr z panelu i tak przynosi adres.

- `ride/`: czysty kotlin. format przebiegu, interpolacja, zegar (tempo, pauza, pętla). testy na jvm.
- `app/`: `MockService` (pozorowanie), `RecordService` (nagrywanie), ekrany w compose, mapa maplibre.
- `app/src/test/zrzuty/`: zrzuty ekranów z robolectric + roborazzi, bez emulatora
  (`./gradlew testDebugUnitTest -Proborazzi.test.record=true`)

czcionki: barlow, barlow condensed, jetbrains mono (ofl). mapa © openstreetmap.

## licencja

[GPL-3.0-or-later](LICENSE). bierz i przerabiaj, ale jak rozprowadzasz zmienioną apkę (apk, sklep, cokolwiek),
to z kodem i na tej samej licencji. żadnych zamkniętych klonów.
