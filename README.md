# Digital Picture Frame

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="App icon" width="96">

Turn an Android tablet into a digital picture frame. Pick photos from the device, choose how long each one is shown, and the app plays them as a full-screen slideshow.

## Features

- Full-screen slideshow that keeps the screen on
- Choose which photos to show and how many seconds each one stays on screen
- Swipe to move between photos manually
- Skips photos that are deleted from the device, even while the slideshow is running
- Works with access to all photos, or only to the ones you select (Android 14+)
- Private: no ads, no tracking and no internet permission, so your photos never leave the device

## Requirements

Android 5.0 (API 21) or newer, up to Android 17 (API 37). Designed for tablets, but it also runs on phones.

## Usage

1. Open the app and allow access to your photos.
2. Set the number of seconds per photo, tap the photos you want, and press **Save**.
3. The slideshow starts. To change the settings later, touch the screen and tap the gear icon in the top corner.

Press Back twice to exit.

## Build and install

You need JDK 17 or newer and the Android SDK (API 37). The easiest way is to open the project in [Android Studio](https://developer.android.com/studio) (Quail 4, 2026.1.4, or newer) and press **Run**.

From the command line, set `ANDROID_HOME` to your Android SDK folder, connect a device with USB debugging enabled, and run:

```bash
git clone https://github.com/shja88/DigitalPictureFrame.git
cd DigitalPictureFrame
sh ./gradlew installDebug
```

On Windows, use `gradlew.bat installDebug` for the last step.

To only build the APK, run `assembleDebug` instead. The result is in `app/build/outputs/apk/debug/`.

## Built with

Kotlin, AndroidX and [Glide](https://github.com/bumptech/glide).

## License

Copyright (C) 2025-2026 Shalom Jamil

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the [LICENSE](LICENSE) file for details.

SPDX-License-Identifier: GPL-3.0-or-later
