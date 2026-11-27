# DialLane

[Español](README.es.md) · [Download the Android APK](https://github.com/LucasLG92/DialLane/releases/latest)

DialLane is an offline home screen for Android car head units. Tune FM through the car antenna, keep your favorite stations on the dashboard and open the phone projection receiver already installed in your car. Choose English, Spanish, French, German, Italian or Portuguese in **Settings → System → App language**, or follow the language of the head unit. English is the fallback for other system languages.

![DialLane home screen in English](docs/home-en.png)

## Install in your car

1. Download **DialLane-14.4.1.apk** from Releases. Open it with the head unit’s file manager, or install it from a computer with `adb install -r DialLane-14.4.1.apk`. On units with Wireless debugging, ADB works over the same local Wi-Fi network.
2. Launch **DialLane** from the existing home screen. Park the car and open **Radio**. Try tuning, switching stations and saving a favorite with the star.
3. Open **Connection** to link the manufacturer’s CarPlay or Android Auto receiver. You can link the factory equalizer from **Settings → Audio**.
4. Once you have checked sound, steering-wheel controls and the reversing camera, select DialLane as the default home app in Android settings. You can choose the factory launcher again from the same menu.

## How FM works

DialLane asks the factory tuner to handle reception. With a supported hardware seek command, **Next** searches ahead for a signal the tuner accepts. With a published station list, **Next** selects the next tunable entry. A private vendor tuner may require opening the factory radio app. CarPlay, Android Auto and DSP functions use compatible apps installed on the unit.

Open **Radio → Radio options → Station directory** to search 22,121 entries by name or country. The APK contains 2,690 shared and station-specific logos covering 2,863 entries. The remaining entries use initials. For recognized stations with packaged artwork, FM displays the station logo even when the receiver supplies a generic image. Tap the information icon beside an image for its source and license. DialLane works without the Android internet permission. [Coverage by country](catalogo/coverage.tsv)

## Build and test

Use Linux, Python 3, JDK 17, Android SDK Platform 35 and Build-Tools 35.0.1. Set `JAVA_HOME` and `ANDROID_SDK_ROOT`, then run the following from this repository.

```sh
./build.sh
python3 tests/verify_offline.py build/diallane.apk
```

The script creates a private development key under `build/` for your local builds. Android requires the same signing key for updates. Install the published APK to receive updates from this project.

For the FM contract and UI tests, use a clean Android 13+ emulator. Replace the serial with the one reported by `adb devices`.

```sh
./tests/build.sh
bash tests/fm/contract/verify.sh emulator-5554
adb -s emulator-5554 install build/diallane.apk
python3 tests/smoke.py emulator-5554
```

## Compatibility and translations

Requires Android 6.0 or later. Development tests use simulated FM providers. Reception, ZLink reconnection and steering-wheel behavior on a JIUYIN unit still need a physical test. For a compatibility report, include the unit model, Android and MCU versions and the name of the factory radio app.

To add a language, translate the XML strings and arrays under `src/main/res/values/` into a sibling `values-xx/` directory, preserve format arguments add its name and tag in AppLanguage.java, and add the locale to `res/xml/locales_config.xml`. On Android 13+ you can select a language specifically for DialLane in Android’s app language settings.

DialLane is licensed under [Apache 2.0](LICENSE). See the [catalog and artwork notes](catalogo/README.md) for third-party credits.
