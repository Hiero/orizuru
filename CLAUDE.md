# Orizuru: notes for Claude

Android launcher (Kotlin, plain Views, package hiero.orizuru, Android 15+). Empty home screen, drawer with only the chosen apps,
bar opened from an edge handle over any app. Tested on a Galaxy Z Fold6; other phones only on emulators.

## Build
- `./gradlew testStandardDebugUnitTest assembleDebug` with JDK 21. Log tag: Orizuru.
- Releases are signed with the key in ORIZURU_KEYSTORE / ORIZURU_KEYSTORE_PASSWORD (`app/build.gradle.kts`). A version tag makes the release (`release.yml`).
- `site/` is the website and `wiki/` the wiki; both are published from main. Keep them in step with the app's texts.
  The website is in English (`site/index.html`) and Brazilian Portuguese (`site/pt-br/index.html`, pictures in `site/media/pt-br`), with a shared `style.css`. The wiki has every page in both languages too. Change both together.
- Two flavors, same id and key: `standard` (the one to recommend) and `counter` (notification count, `-notification-count.apk`).
  Only `counter` declares the notification listener, because Play Protect can block downloaded APKs that do. Keep it, SMS and accessibility out of `standard`.

## Rules
- No text in the code: `res/values/strings.xml` (English, with notes for translators) and `res/values-pt-rBR/strings.xml`, always both. Enums keep the string's id.
  One file per language, found by itself (`generateLocaleConfig`); other languages may have gaps. `LanguagesTest` checks them. How-to: `wiki/Translating.md`.
- No feature may need a PC, adb or root. Only permissions that can be given on the phone itself. No internet permission, no accessibility service.
- One layout for both screens. `Placement` (pure, unit tested) measures in dp from the bottom and the chosen side, never in percent.
- CPU / GPU and two taps to lock only through the optional Porter helper (`ReadingsService`: fixed readings and `lock`, no other commands; raise its version in `Helper` with every change). Unknown values show "–", never an estimate.
  Readings are taken only while the bar is open.
- The home role sits on the disabled alias `.Home`, enabled when the user asks for it: a new home candidate can make Android forget the default.
- Settings pages extend `Page` (`row`, `switch`, `slider`, `choice`, `pill`, `ask`), all menus are `Menu`. No stock dialogs or buttons.
- Menus never cover their icon (`Placement.beside`).
- Colors come from `Palette` / `Tones`, never from `system_neutral*` / `system_accent*` directly. `getWallpaperColors` can be null (Samsung), so the
  picker stores the picture's color with the wallpaper's id.

## Good to know
- The wallpaper page has the whole picture with its outlines only for two screens. With one, the preview says it all (a tester found two views confusing).
- `Notices` counts notifications only when the open bar asks, and never reads their text. Without the access, and in `standard`, there is only the bell.
- `Screens` learns each screen's size when it is seen, and a foldable's other one from Android's list of switched-off displays (undocumented category, so learning stays as the fallback). Two shapes = foldable, one = normal phone.
- Samsung keeps one wallpaper per screen: the public `setBitmap(.., which)` accepts FLAG_SYSTEM / FLAG_LOCK combined with 4 (inner) or 16 (cover).
  Elsewhere the cover shows the middle of the main wallpaper (`Screen.follows`, seen on an emulated Pixel Fold with Android 15).
- `SetupActivity` has the home role last, because Android leaves the page when the home app changes.
- The bar is on by default and starts as soon as the overlay permission is there (`BarService.wanted`). A separate switch to find first left testers without a bar.
- `Restarts`: after 4 starts without a clean end in 2 minutes the bar stays off.
- `Favorites`: off by default, the empty home screen is the standard. With `UNLOCK` the row is made visible when the screen goes off (`Unlock`), and its time starts with USER_PRESENT,
  which can come while `isKeyguardLocked` is still true. Test with a PIN (`locksettings set-pin`).
- `Backup` files from before `numberColors`, `categories` and `favorites` existed must still load.
- `Categories` (pure, unit tested) only says which app belongs where; the order is always the drawer's (`Apps.picked`). `Sign` ids are saved: never rename them.
- `Access`: Android refuses overlay, usage and notification access to downloaded APKs until "Allow restricted settings" in App info, and that menu only exists
  after its refusal message was shown. Test: `appops set hiero.orizuru ACCESS_RESTRICTED_SETTINGS deny`, then tap the grey switch.
- `porter_guide` in strings.xml points to the wiki page `Setting-up-Porter` / `Configurar-o-Porter`: never rename those pages.
- Android hides the bar over its Settings app. Don't test it there.
- Emulated foldable: `cmd device_state state 0` / `2` folds and unfolds; `screencap` needs `-d <display id>`.
