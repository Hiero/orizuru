# Setting up Porter

[Português (Brasil)](Configurar-o-Porter)

Only needed for **CPU**, **GPU** and **CPU temperature** on the bar, and for **Two taps lock the phone**. Everything else in Orizuru works without it.

Android doesn't let ordinary apps do these things. [Porter](https://porter.darken.eu) is a separate, free app that can give Orizuru this access. You need no PC and no root, only Wi-Fi, and about five minutes the first time.

## 1. Install Porter

1. Open [Porter's releases](https://github.com/d4rken-org/porter/releases) on your phone.
2. Under **Assets**, download the file that starts with `porter-v` and ends with `.apk`. Orizuru doesn't need the one called `porter-compat`.
3. Open the file and allow the installation if Android asks.

## 2. Turn on wireless debugging

1. Open Android's settings, then **About phone**. On Samsung, also open **Software information**.
2. Tap **Build number** seven times, until Android says that you are a developer. It may ask for your PIN.
3. Go back to the settings and open **Developer options**. They are usually at the very end or under **System**.
4. Turn on **USB debugging** and **Wireless debugging**. Allow your Wi-Fi network if Android asks.

## 3. Pair and start Porter

1. Open Porter. Under **Start via Wireless debugging**, tap **Pairing** and allow the notifications.
2. Go to **Developer options**, tap the words **Wireless debugging** (not the switch), then **Pair device with pairing code**. Android shows a code. Leave it open.
3. Pull down the notifications, open Porter's and type the code there.
4. Go back to Porter and tap **Start**. It now says **Porter is running**.

## 4. Allow Orizuru

1. In Orizuru's settings, under **With Porter (optional)**, tap **Allow Orizuru in Porter** and confirm.
2. Open **Arrange the bar** and add **CPU**, **GPU** or **CPU temperature**.
3. If you like, turn on **Two taps lock the phone**.

## After the phone restarts

Porter stops when the phone restarts, the readings show "–", and two taps don't lock. Open Porter and tap **Start** again, with Wi-Fi on. You don't have to pair again. Porter's settings also have an option to start by itself, which doesn't work on every phone.

## If something doesn't work

- **The code isn't accepted:** it changes each time. Close Android's window, open a new one and type the new code while it is open.
- **Orizuru isn't asked about any more:** open **Applications** in Porter and turn Orizuru on there.
- **Only the GPU shows "–":** that reading needs a Qualcomm Snapdragon chip.
- **Anything else about Porter:** see [its own guide](https://porter.darken.eu/setup) and [its help page](https://porter.darken.eu/troubleshooting).

## Good to know

Debugging access is powerful. Only allow apps you trust in Porter, and never give a pairing code to anyone. Orizuru only uses it for [a fixed set of readings and to turn the screen off](Privacy-and-Permissions). Some apps, such as some banking apps, don't like developer options being on. If one complains, turn them off again. The readings then stop, and the rest of Orizuru keeps working.
