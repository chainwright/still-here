# Still Here

Three paper notes hang in a room, each where something happens. The front says what and how often. The back is for the
last time it happened: in ink, in pencil, or still blank.

Pencil says *maybe*: it can be rubbed out, or held until it turns to ink. Ink does not come off. Nothing turns to ink
until a person makes it. When the two in front of you have been read and the pencil on one is settled, the room goes dark, and then the ones that are still alive light up,
one at a time. The one that stays dark is by the window, and you have to turn to find it. Settle it, and a garbage truck stops
outside: its shadow falls on the curtain. The driver gives you about twenty seconds to look, and then he waves. Hold up an open
hand and he sees it.

Then you hang one of your own, ahead of you or to either side. The first one turns over by itself: there is already a line for the last time.
The next morning the room is light again, and at six the lamps come back.

A native app for PICO OS 6, written in Kotlin with the PICO Spatial SDK 6.3.4. It asks for two permissions: your
hands, so that the driver can see you wave, and the shape of the room, so that the notes find the window and the bed. It works without them. It uses no network. Everything you write stays in the app's own folder.

## Try it in the PICO emulator, with a mouse

A few minutes, sound on. You need the PICO emulator (we used 6.3.0) and [PICO CLI](https://www.npmjs.com/package/@picoxr/pico-cli).
Start the emulator and put it in the bedroom of our pictures. Its living room will do as well: the notes look for the window themselves.

```
pico-cli emulator config set background bedroom_night
pico-cli app install still-here-release.apk      # from the latest release; or: adb install still-here-release.apk
pico-cli app launch live.automateai.stillhere
```

The app asks two things, once: your hands, so that the driver can see you wave, and the shape of the room, so that the notes find the window and the bed. It works without either. If a click does nothing, click again: the first one may only wake the emulator's window.

1. Click the note on the bed.
2. Press on the date and scrub at once, left and right, until it's gone. (Held still for two seconds, it turns to ink for good.)
3. Click the note on the right. The room goes dark, and in about ten seconds the first lamp comes on.
4. Hold the right button and drag to the left until the whole window is in view. Click the note by the window, then hold its date for two seconds.
5. Keep looking at the curtain. In about ten seconds he waves. Press on the lit curtain to wave back.
6. Turn back to the bed. When the room asks, click an empty place, click the line on the new note, and wait until it says "Sunday pancakes".
7. Type something that still happens in your home, click **Hang it**, and take your hand off the mouse.
8. Your note lights, turns over by itself and turns back. The day is read from your words; the ones it heard were circled, and a
   click puts them right. A small button beside the line opens the headset's own keyboard.
9. Leave the app by the emulator's Home button and **Confirm**, and open it again. Your note is where you put it. Turn it over: hold the empty line and today's date is
   written there in pencil. Or take the note down.

If you rubbed the window's date out in step 4, its lamp comes on when the driver waves.

To see the same truck behind another window, put the emulator in `livingroom_night`, clear the app and start it again.

To begin again from the first morning: `adb shell pm clear live.automateai.stillhere`.

## Without a mouse

Every note can be read and used by name, through Android's accessibility tree. For example: "The last time Leo ran to wave: Dec 7,
maybe. It is only pencil." with *turn it back*, *Rub the date out* and *Make it ink, for good*. With the app in a running
emulator and [PICO CLI](https://www.npmjs.com/package/@picoxr/pico-cli) installed, this walks through the first evening and checks what the room
says along the way, in about three minutes. It needs Python 3 and `adb`, and it clears the app's data first.

```
python3 tools/walk.py
```

## Build

JDK 17 and the Android SDK, platform 35, with `ANDROID_HOME` set. On Windows it is `gradlew.bat`.

```
./gradlew :core:test                # the rules, the clock and the storage; no emulator
./gradlew :app:assembleAppRelease   # the app; the release names the file still-here-release.apk
```

| Module | What is in it |
|---|---|
| `core` | Plain Kotlin, no Android: what a note can become, when its next time is, how a sentence is read, how a home is written down. |
| `app` | The room: panels, entities, light and sound. |

`app` has two variants. `app` is the one to install. `film` adds equipment for scripted takes (commands
over adb, and a hand drawn from the tracked joints, because the emulator reports a hand and shows none). None of that is in `app`.

How an AI agent built it, and what looking at the screen caught: [PROCESS.md](PROCESS.md).

## Sound, shadow and type

The truck's engine is "Idling Truck" by n_audioman (freesound.org/s/294451, CC BY 4.0, edited) with "Truck maneuvering and
unloading" by Joseph Sardin under it, and the horn is from "Bus horns" by Joseph Sardin and Axeline T., both BigSoundBank, CC0. The truck, the arm and the light on the curtain are drawn by `tools/draw_street.py`. The
handwriting is Caveat, SIL Open Font License 1.1.

## Licence

Apache License 2.0, see [LICENSE](LICENSE). What comes from others is listed in [NOTICE](NOTICE).
