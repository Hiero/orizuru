# Usage

## Home screen

| Do this | To |
|---|---|
| Swipe up | open the drawer |
| Swipe down | open the notifications |
| Swipe left or right | open one app, if you [chose one](#swipe-sideways-optional) |
| Tap an empty place twice | lock the phone, if you [turned it on](#two-taps-to-lock-optional) |
| Hold an empty place | change the wallpaper, the bar, the drawer or the settings |
| Swipe in from the handle at the edge | open the bar |

### Favorites (optional)

Up to five apps can wait on the home screen. Open **Apps on the home screen** in the settings and choose when to show them:

- **Never:** the home screen stays empty. This is how Orizuru starts.
- **After unlocking:** they are there when you first see the home screen after unlocking, and fade after about five seconds.
- **Always:** they stay.

Hold one to move or remove it, or to open its app info. They are where the drawer opens, in the same place on both screens.

### Swipe sideways (optional)

Choose one app under **Swipe sideways opens an app** in the settings. A swipe to the left or right on the empty home screen then opens it. To turn it off, untick the app.

### Two taps to lock (optional)

Turn on **Two taps lock the phone** in the settings. It needs [Porter](Setting-up-Porter), because Android doesn't let ordinary apps do this without asking for your PIN afterwards. This way your fingerprint keeps working.

To wake the phone with two taps, look for such an option in Android's own settings. Apps can't do that.

## Drawer

- It shows only the apps you chose. **Search all apps** finds every app on the phone.
- **Hold an app and move it** to change its place.
- **Hold an app without moving** for its options, such as removing it from the drawer, adding it to the bar, or uninstalling it.
- Pull the drawer down to close it.

Choose the apps in the settings, under **Choose apps**. The button at the top right switches between a list and tiles.

### Categories

Categories group the apps in the drawer, like folders. They are a row of tags above the search field, and you only see it once you have made one.

- **Make one:** hold an app, then **Move to a category** and **New category**. Or open **Categories** in the settings. Tick the apps that go in it on the same page; an app from another category moves over.
- **Move an app:** drag it onto a tag, hold it and choose **Move to a category**, or tick it on the category's page (hold the tag, then **Change**).
- **Switch:** tap a tag, or swipe the apps sideways.
- **Change a tag:** hold it to rename it, show an icon instead of the name, or move it. The first tag can be changed too, but stays first.
- **Delete one:** hold it, choose **Change**, then **Delete the category**. Its apps stay in the drawer.

The first tag, **Main**, shows the apps without a category. If you would rather see all your apps there and use the others as filters, turn on **Show all apps in it** under **Categories**. The tag is then called **All**, unless you gave it a name.

An app can be in one category. The search always finds all apps.

## Bar

Swipe in from the handle, a thin line at the edge of the screen. It works over other apps. Tap outside the bar to close it.

Hold something on the bar, or open **Arrange the bar** in the settings, to change:

- **Items:** apps, clock, battery, RAM, network speed, free storage, notifications, flashlight, volume, app drawer and separators. Drag them into your order.
- **Handle:** left or right edge, height, length, and how visible it is
- **Apps before scrolling:** with more apps than this, only the apps scroll. The rest stays in place.
- **Color:** from your wallpaper, or one you choose
- **Colors for the numbers:** the battery, CPU, GPU and temperatures change color at limits you set

### Notifications

The bell opens the notifications. To see how many there are, you need the [version with the notification count](Installation#the-version-with-the-notification-count). There, open **Count the notifications** in the settings and allow Orizuru on Android's page. Lasting ones, such as a running download, are not counted.

## Wallpaper

1. Open **Choose a wallpaper** in the settings. Say whether it is for the home screen, the lock screen or both, and pick a picture.
2. Orizuru looks for the important part and frames it for your screens. If it guessed wrong, drag or pinch the preview.
3. Tap **Set wallpaper**. Just above it you can still change where the picture is used.

On a foldable you see both screens, and the whole picture below them, where you can tap what matters most. If one is missing, your phone doesn't tell apps about it while it is off. Fold or unfold the phone once, and Orizuru learns its size. Samsung foldables keep a separate picture for each screen, so you can adjust each one. On others, the cover screen shows the middle of the same picture, and both move together.

Orizuru's own colors follow the wallpaper. The rest of the phone keeps its colors.

## CPU and GPU (optional)

Android doesn't let ordinary apps read these. Orizuru can get them through [Porter](https://github.com/d4rken-org/porter), a separate app:

1. Install Porter and start it. [Setting up Porter](Setting-up-Porter) shows every step.
2. In Orizuru's settings, under **With Porter (optional)**, allow Orizuru in Porter.
3. Add **CPU**, **GPU** or **CPU temperature** to the bar.

After the phone restarts, Porter may have to be started again. Until then these show "–". The GPU reading needs a Qualcomm Snapdragon chip. Everything else works without Porter.
