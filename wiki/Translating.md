# Translating

All texts of the app are in one file. A new language is one more file, and no code has to change.

## Add a language

1. Copy [`app/src/main/res/values/strings.xml`](https://github.com/Hiero/orizuru/blob/main/app/src/main/res/values/strings.xml) to a folder for your language beside it:

   | Language | Folder |
   |---|---|
   | German | `values-de` |
   | French | `values-fr` |
   | Brazilian Portuguese | `values-pt-rBR` (a region has an `r` before it) |

2. Translate what stands between the tags. The notes in the file say where a text appears and when it has to be short.

   ```xml
   <string name="choose_apps">Choose apps</string>
   <string name="choose_apps">Apps auswählen</string>
   ```

3. Open a pull request. If you don't use Git, [open an issue](https://github.com/Hiero/orizuru/issues) and attach the file.

You don't have to translate everything. Lines you leave out are shown in English.

## Rules

- Keep the `name`, and placeholders such as `%1$s` and `%1$d`. They may move within the sentence.
- Write `\'` for an apostrophe, `\n` for a new line and `&amp;` for &.
- `plurals` have one text for each form your language needs: `zero`, `one`, `two`, `few`, `many`, `other`. `other` is always needed.
- For things in Android's settings, use the words Android uses in your language.

## Check it

```sh
./gradlew testStandardDebugUnitTest assembleDebug
```

The tests name every text with a wrong name, a missing placeholder or a missing plural form. They also run on every pull request, so you can let GitHub do it.

Your language then appears by itself in Android's settings under **App languages**, where you can try it without changing the language of the phone.

## The wiki and the website

They are optional. The pages are in `wiki/` and `site/`; the Portuguese ones show how it is done.
