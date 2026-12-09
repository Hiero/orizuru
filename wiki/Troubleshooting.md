# Troubleshooting

**Play Protect says "App scan recommended".**
Google hasn't seen this version before. This is normal for a new app from outside the Play Store. Tap **Scan app**, and the installation can go on after the scan.

**Play Protect says "App blocked to protect your device".**
This can happen with Orizuru 0.3.0 or older, and with the [version with the notification count](Installation#the-version-with-the-notification-count). Use the normal version, from 0.3.1 on. If that one is blocked too, please [open an issue](https://github.com/Hiero/orizuru/issues).

**The bar doesn't open over some screens.**
Android hides such bars on the lock screen, in its own settings, on permission questions, and in apps that ask for it, such as some banking apps. This is a protection, and Orizuru doesn't work around it.

**Android says "Restricted setting" or "App was denied access", or a permission can't be turned on.**
Android can block some permissions for apps that were not installed from a store. Tap the grey switch once, so that Android shows its message, and close it. Back in Orizuru, tap **Did Android block it?** and open the **App info**. Tap the three dots at the top, choose **Allow restricted settings**, then turn the permission on. The three dots are only there after Android has shown its message.

**The bell shows no number.**
Only the version with the notification count shows one. There, either there are no notifications to count, or Orizuru has no notification access. See [Usage](Usage#notifications).

**The bar disappears after a while.**
Some phones close apps in the background to save battery. In Android's settings for Orizuru, set the battery use to **Unrestricted**.

**The swipe goes back instead of opening the bar.**
Start on the handle. Above and below it, the edge still belongs to Android's Back gesture. You can make the handle longer, move it or make it more visible under **Arrange the bar**.

**Another edge panel opens.**
Samsung's Edge panel uses the same place. Turn it off, or put Orizuru's handle on the other side.

**The bar turned itself off.**
If it stops several times within two minutes, it stays off. Turn it on again in the settings. If it keeps happening, please report it.

**CPU, GPU or temperature show "–".**
Porter isn't running, Orizuru isn't allowed in it, or your phone doesn't offer that reading. See [Setting up Porter](Setting-up-Porter).

**The colors don't match the wallpaper.**
Some phones don't tell apps the colors of a wallpaper that was set elsewhere. Set it with Orizuru's own picker.

## Known limits

- No widgets, notification dots or work profile. Instead of folders there are [categories](Usage#categories).
- Available in English and Brazilian Portuguese. [You can add another language](Translating).

## Report a problem

[Open an issue](https://github.com/Hiero/orizuru/issues) with your phone's model, its Android version and what you did. For a foldable, say which screen it was on.
