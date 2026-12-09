<img src=".github/raw/Phonix.jpg" alt="App Banner" width="100%"></img>
<p align="center"></p>
<h1 align="center"><span><img src=".github/raw/app_icon.png" alt="App Icon" height="27" width="27"></span><span>  Phonix</span></h1>
<p align="center">A clean, fast Android dialer with a built-in contact editor.</p>

## Features

- **Minimal permissions, no ads:** only what a dialer needs, with no internet permission, no ads and no trackers
- **Everything a dialer should do:** make and receive calls, dial pad, call log, missed-call notifications, and a proper in-call screen
- **Dual-SIM ready:** pick the SIM before you call, and see which SIM each call used in your call history
- **Built-in contact viewer and editor:** view, add and edit contacts without leaving the app
- **Cool Material design:** clean Material 3 look with light and dark themes and an adaptive icon

## Building

- Debug: `./gradlew :apk:assembleDebug`
- Unit tests: `./gradlew :apk:testDebugUnitTest`
- Release: `./gradlew :apk:assembleRelease`. It is only signed (and so installable) when these environment variables are set: `PHONIX_KEYSTORE_FILE`, `PHONIX_KEYSTORE_PASSWORD`, `PHONIX_KEY_ALIAS`, `PHONIX_KEY_PASSWORD`. In CI, add the secrets `PHONIX_KEYSTORE_BASE64`, `PHONIX_KEYSTORE_PASSWORD`, `PHONIX_KEY_ALIAS` and `PHONIX_KEY_PASSWORD`. Pushing a tag like `v1.7.1` also publishes a GitHub release.

## Acknowledgements

Phonix is a fork of [Koler](https://github.com/Chooloo/koler), and keeps much of its architecture and design.

The goal of this project is to revive and maintain Koler by continuing its development and improving its functionality.
Special thanks to the original Koler developers and contributors for their work.

Other open-source libraries used include Picasso, Dagger Hilt, AndroidX, Material Components, and the avatar view by Abdul Aris R.


## Development
This app is developed with the help of
- Claude AI — Coding assistance
- Termux (Android) — Version control and development
- GitHub Actions — Automated builds

No laptop or desktop computer was used in the development of this project.

## Copyright and License
Copyright (C) 2026 Md. Rasel Molla

Phonix is free software, released under the [GNU General Public License (GPL)](LICENCE), the same license as the original Koler. 
