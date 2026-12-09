# Development

## Build

You need JDK 21 and the Android SDK (platform 35). Set `ANDROID_HOME` to the SDK, or put `sdk.dir=` in `local.properties`.

```sh
git clone https://github.com/Hiero/orizuru
cd orizuru
./gradlew testStandardDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/standard/debug/app-standard-debug.apk
```

A build of your own has a different signature from the releases, so save your layout and uninstall the release first.

This builds two versions: `standard`, and `counter` with the [notification count](Installation#the-version-with-the-notification-count).

## How it works

- **Home and drawer** are one activity, `HomeActivity`. It handles size changes itself, so an open drawer survives folding.
- **The bar** is a "display over other apps" window that belongs to `BarService`.
- **`Placement`** decides where everything goes. It measures in dp from the bottom and the chosen side, never in percent, so that both screens feel the same.
- **`Screens`** learns the size of each screen when it sees it. Two shapes make a foldable.
- **`Framing`** finds the important part of a picture, and **`Tones`** makes readable colors from it.
- **`ReadingsService`** runs through Porter and returns the CPU and GPU readings and can turn the screen off.
- **The texts** are in `app/src/main/res/values/strings.xml`, with one file for each translation. See [Translating](Translating).

`CLAUDE.md` has the rules the code follows and the reasons for them.

## Contributing

Issues and pull requests are welcome, above all from other foldables. Say which phone you tested on. The parts without Android code have unit tests; please keep them passing.
