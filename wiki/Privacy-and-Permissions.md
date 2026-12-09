# Privacy and Permissions

**Orizuru has no internet permission.** It can't send anything anywhere. There are no ads, accounts or statistics.

## What you are asked for

| Permission | Why | Needed? |
|---|---|---|
| Display over other apps | Shows the handle and the bar over other apps | Only for the bar |
| Usage access | Suggests the apps you used most in the last 30 days, during the setup | Optional. You can take it away afterwards. |
| Notification access | Shows the number of notifications on the bar | Optional, and only in the [version with the notification count](Installation#the-version-with-the-notification-count) |
| Porter | Reads CPU and GPU load and the CPU temperature, and turns the screen off if you want two taps to lock the phone | Optional |

## What Android gives without asking

- Running in the background, so that the bar stays available, and starting with the phone
- Setting the wallpaper
- Opening the notifications with a swipe
- Asking Android to uninstall an app. Android always asks you first.

Orizuru doesn't use an accessibility service, so it can't read what is on your screen.

## More details

- Android's notification access would allow an app to read and answer your notifications. The normal version of Orizuru can't ask for it. The other one only counts them, while the bar is open. It doesn't look at their text, keep them or change them.
- The readings on the bar are only taken while it is open.
- The part that runs through Porter returns a fixed set of readings and can turn the screen off. It accepts no other commands.
- You choose wallpapers in Android's own photo page, so Orizuru only sees the picture you pick.
- A saved layout file contains the names of the apps in your drawer and bar. Keep that in mind before you share one.
