# hptm, app

**english** · [polski](README.pl.md)

**hptm** (high speed traveling mock) is fake gps for android that actually *drives*. brakes before bends,
waits at lights, overtakes, gets stuck in traffic. the route and the whole drive are computed by the server
([niktaninic/hptm](https://github.com/niktaninic/hptm)), the phone just plays back the ready samples and feeds them
as its location (gps, network and fused, so apps from google play pick it up too).

ready apks: [releases](https://github.com/niktaninic/hptm-android/releases). the app speaks english and polish
(follows the phone, or pick one in settings).

<img src="docs/jazda-wynik-en.png" width="240" alt="route"> <img src="docs/jazda-w-trakcie-en.png" width="240" alt="driving"> <img src="docs/trasy-en.png" width="240" alt="routes and recording"> <img src="docs/ustawienia-en.png" width="240" alt="settings">

> ⚠️ for testing your own apps and messing around. locations from hptm carry the "mock" flag and we don't hide anything.

## what it does

- drives a route computed by the server: profiles, stops, stations, breaks every 2 h, start at a set time
- control from the web panel (realtime) or from the phone, rate ×1-×10, jump anywhere on the route
- map with traffic, lights, stop signs, crossings, rail crossings and speed cameras
- **recording a real drive**: drive for real, then play it back on any phone
- speed chart with limits, green wave, custom speed profiles
- quick settings tile, start from the notification, works in the background
- a recording goes to disk first and uploads once there's signal (nothing gets lost without network)

## on the phone

1. developer options → "select mock location app" → **hptm**
2. allow location and notifications
3. in the web panel: devices → add → scan the qr with the regular camera (or type the code in the app)

## building

```sh
./gradlew :ride:test testDebugUnitTest :app:assembleDebug -PserverUrl=https://your-server
```

`serverUrl` can stay empty, the qr code from the panel brings the address anyway.

- `ride/`: plain kotlin. the ride format, interpolation, the clock (rate, pause, loop). tests on the jvm.
- `app/`: `MockService` (mocking), `RecordService` (recording), compose screens, maplibre map.
- `app/src/main/java/cloud/nikt/hptm/i18n/`: texts are polish in the code, english lives in `En.kt` (a test makes sure nothing is missing)
- `app/src/test/zrzuty/`: screenshots from robolectric + roborazzi, no emulator (`en/` in english)
  (`./gradlew testDebugUnitTest -Proborazzi.test.record=true`)

fonts: barlow, barlow condensed, jetbrains mono (ofl). map © openstreetmap.

## license

[GPL-3.0-or-later](LICENSE). take it and hack on it, but if you distribute a modified app (apk, store, whatever),
it goes with the source and under the same license. no closed clones.
