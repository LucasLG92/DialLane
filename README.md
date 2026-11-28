# DialLane

Bring your favorite FM stations to the home screen of your Android head unit. Tap a preset to tune in, switch to your phone receiver for navigation, or open a car app from the same sidebar. The FM directory and station logos travel with you, even when the car is offline.

**[Download the Android APK](https://github.com/LucasLG92/DialLane/releases/download/v14.8/DialLane-14.8.apk)** · [Release notes](https://github.com/LucasLG92/DialLane/releases/tag/v14.8) · [Español](README.es.md)

## Home

See the station and frequency in the player. Tap a preset card on the right to tune in. A colored stripe marks the station on air. Three large controls let you move to the previous station, silence or resume FM, and move to the next. Tap the floating speaker for media volume, Back and Home. Drag it to a comfortable spot. To use it over other apps, open Settings → System → Use over other apps and enable Floating controls in Android Accessibility settings.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/en/night/home.png">
  <img src="docs/home-en.png" alt="Home with FM playback controls and four saved presets">
</picture>

[Day](docs/home-en.png) · [Night](docs/screenshots/en/night/home.png)

Swipe down from the top of any tab or tap the Wi-Fi and Bluetooth capsule to open Quick settings. Choose a network, open Bluetooth settings or adjust the brightness of DialLane. “Use system brightness” restores the Android setting.

## Radio

See what your tuner can receive and tap the star to save a station. On compatible tuners, the arrows seek a usable signal or move through the available station list. When the broadcaster and tuner provide track information, the player shows it alongside the station name.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/en/night/radio.png">
  <img src="docs/screenshots/en/day/radio.png" alt="FM station list, frequencies and favorite stars">
</picture>

[Day](docs/screenshots/en/day/radio.png) · [Night](docs/screenshots/en/night/radio.png)

The offline station directory covers 22,121 entries. Search by name or country. There are bundled logos for 2,863 entries, and each image has its own source and license. [Coverage by country](catalogo/coverage.tsv)

## Connection

Keep CarPlay and Android Auto within reach. Link each shortcut to the receiver app installed on your head unit, such as ZLink, then open it straight from the sidebar to use navigation from your phone.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/en/night/connection.png">
  <img src="docs/screenshots/en/day/connection.png" alt="Connection cards showing the CarPlay app grid and the Android Auto map and media player">
</picture>

[Day](docs/screenshots/en/day/connection.png) · [Night](docs/screenshots/en/night/connection.png)

## Apps

Find an installed app by name and tap to open it. Press and hold an app to hide it from the drawer. You can bring hidden apps back in Settings.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/en/night/apps.png">
  <img src="docs/screenshots/en/day/apps.png" alt="Installed app grid with a search field">
</picture>

[Day](docs/screenshots/en/day/apps.png) · [Night](docs/screenshots/en/night/apps.png)

## Settings

Choose a light dashboard for daylight, Dark or OLED for night driving, or set the hours for an automatic change. Adjust the text size and accent color to suit your display.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/en/night/settings.png">
  <img src="docs/screenshots/en/day/settings.png" alt="Appearance settings with four theme previews">
</picture>

[Day](docs/screenshots/en/day/settings.png) · [Night](docs/screenshots/en/night/settings.png)

## Install on your head unit

1. Download the signed APK and open it with the head unit’s file manager. From a computer, you can also install it with `adb install -r DialLane-14.8.apk`.
2. With the car parked, open DialLane from your current launcher. Try the radio and a saved preset. In **Connection**, select your CarPlay or Android Auto receiver. In **Settings → Audio**, you can link the factory equalizer.
3. When the sound, steering-wheel buttons and reversing camera work as expected, choose DialLane as the default Home app in Android Settings.

Android 6.0 or later. Integrated FM requires a compatible factory tuner. On head units with a private tuner interface, DialLane can open the factory radio app. Phone projection requires a compatible receiver already installed on the unit. The gallery shows the released APK on an Android emulator with sample FM broadcasts. Physical testing on the JIUYIN unit is pending.

Choose English, Spanish, French, German, Italian or Portuguese in **Settings → System → App language**, or follow the system language.

<details>
<summary>Build, test and contribute</summary>

Build on Linux with Python 3, JDK 17, Android SDK Platform 35 and Build-Tools 35.0.1. Set `JAVA_HOME` and `ANDROID_SDK_ROOT`.

```sh
./build.sh
python3 tests/verify_offline.py build/diallane.apk
```

Run the FM and interface tests on a clean Android 13+ emulator. Replace the serial below with the value from `adb devices`. Local builds use a development key in `build/`. Install the published APK for updates signed by the project.

```sh
./tests/build.sh
bash tests/fm/contract/verify.sh emulator-5554
adb -s emulator-5554 install build/diallane.apk
python3 tests/smoke.py emulator-5554
```

For a compatibility report, include your unit model, Android version, MCU version and factory radio app. To contribute a translation, add the translated resources under `src/main/res/values-xx/`, preserve the format arguments and register the language in `AppLanguage.java` and `res/xml/locales_config.xml`.

</details>

[Code license · Apache 2.0](LICENSE) · [Station and artwork credits](catalogo/README.md)
