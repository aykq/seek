<div align="center">
  <img src="art/icon.png" alt="Seek" width="120">

  # Seek

  **Quick search for apps, contacts and simple calculations on Android**

  [![Latest Release](https://img.shields.io/github/v/release/aykq/seek?label=download&color=blue)](https://github.com/aykq/seek/releases/latest)
  [![License: MIT](https://img.shields.io/badge/license-MIT-green)](LICENSE)
  [![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/aykq/seek/releases)

  [Türkçe](README-TR.md)
</div>

---

Seek opens a search box with the keyboard already up. Type a few letters and it finds your apps and contacts. It also answers small questions like `12*7`, `100 usd try` or `5 km in mi` right in the list.

## Features

- **App search**: finds apps by name, by the start of any word, or by initials (`gps` for Google Play Store). Small typos are fine too, `whatsap` still finds WhatsApp.
- **Contacts**: call, send a message or open WhatsApp from the result row. Your starred contacts are listed when the search box is empty.
- **App shortcuts**: shortcuts that apps ship with show up in the results.
- **Learns your habits**: apps you open often move up. If you allow usage access, opens outside Seek count as well.
- **Calculator**: `12*(3+4)`, `2^10`, `17%5`
- **Currency**: `100 usd try`, `50 eur`. Rates are updated once a day.
- **Units**: `5 km in mi`, `30 c to f`
- **Quick access**: home screen search bar widget and a Quick Settings tile
- **Languages**: English and Turkish

## Installation

Download `seek-*.apk` from **[GitHub Releases](https://github.com/aykq/seek/releases/latest)** and open it on your phone.

**Requirements:** Android 8.0 or later.

## Getting Started

1. Open Seek and allow contacts access if you want to search contacts.
2. Add the Seek widget to your home screen or the Seek tile to Quick Settings.
3. In ⋮ → Settings you can:
   - allow usage access for better app ordering,
   - turn on "Keep running for faster opening" if Seek opens slowly,
   - turn on "Call directly" so the call button calls right away instead of opening the dialer,
   - pick the number format, `1.234,56` or `1,234.56`. By default it follows the phone language.

## Privacy

Your contacts, app list and usage data never leave your phone. The only thing Seek downloads is the daily exchange rate list from [frankfurter.app](https://www.frankfurter.app), which uses European Central Bank data. No ads, no analytics, no account.

## Known Limitations

- There is no web search.
- Shortcuts that apps create while running are only visible to the default launcher, so Seek can't show them.
- Some phones close background apps aggressively. If Seek opens slowly, Settings has a hint for your phone.

## Building

You need JDK 17 and the Android SDK.

```
./gradlew assembleDebug
```

Release builds are signed when `SEEK_RELEASE_KEYSTORE` and `SEEK_RELEASE_KEYSTORE_PASSWORD` are set.

## License

[MIT](LICENSE). The bundled IBM Plex Sans font files are under the [SIL Open Font License 1.1](licenses/IBM-Plex-OFL.txt).
