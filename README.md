# Nagar Raja: Business Game

An offline Indian property-trading board game for Android, in English, Tamil and Hindi. It saves after every move and ends in about 20 minutes.

It is in development and not on Google Play yet.

## The code

| Folder | What it holds |
|---|---|
| `rules` | The rules, the bot and the save files, in plain Java with no graphics |
| `sim` | Plays thousands of bot games on a PC to check the balance |
| `game` | The screens, drawn with libGDX |
| `android` | The Android app |

## Build and test

You need Java 17 and the Android SDK.

```
gradlew test                          all the tests
gradlew :sim:run --args="10000"       10,000 bot games each with 2, 3 and 4 players
gradlew :android:assembleDebug        a test build for your phone
```

The app asks for no permissions, so it can't use the internet. The build fails if that ever changes.

## Licence

No licence is given. The code is here to read, not to reuse.
