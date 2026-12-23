# Still Here

Three paper notes hang in a room, each where something happens. The front says what and how often. The back is for the
last time it happened: in ink, in pencil, or still blank.

Pencil says *maybe*: it can be rubbed out, or held until it turns to ink. Ink does not come off. Nothing turns to ink
until a person holds it. In the evening every note goes dark, and then the ones that are still alive light up,
one at a time. The one that stays dark is yours to find. Then you hang one of your own, and it turns over by itself: there is already a line for the last time.

A native app for PICO OS 6, written in Kotlin with the PICO Spatial SDK 6.3.4. It asks for no permissions and uses no
network. Everything you write stays in the app's own folder.

## Try it in the PICO emulator, with a mouse

1. Start the emulator and leave it in its default room, `bedroom_day`.
2. `adb install app-app-release.apk`, then open **Still Here** from the launcher.
3. Click the note on the bed to turn it over. The very first click may only wake the emulator window. Its date is
   pencil: hold the button and scrub it off.
4. Turn the note on the right. Its back is blank. The room goes dark and says that one of the three has already happened
   for the last time. Two lamps come on. (To hear the garbage truck pass, turn the note by the window first and wait ten
   seconds.)
5. Turn over the note that stayed dark. Its date is still pencil. Press and hold for two seconds to accept it, or rub it out:
   then it was not the last time, and its lamp comes on too.
6. Drag with the right mouse button to look around, `W` `A` `S` `D` to walk. The window is on the left.
7. When the room asks, click an empty place above or beside the bed. Click the line on the new note, type a sentence, for example
   `Leo's cold feet, Sunday mornings`, and click **Hang it**. The day is read from your words; if they name none, circle one. Your
   computer's keyboard works, and so does the small keyboard button that appears beside the line.
8. Take your hand off the mouse and watch your note.
9. Leave the app and open it again. Your note is where you put it. Turn it over: hold the empty line and today's date is
   written there in pencil. Or take the note down.

To begin again from the first morning: `adb shell pm clear live.automateai.stillhere`.

## Without a mouse

Every note can be read and used by name, through Android's accessibility tree. For example: "The last time Leo asked for one more: Dec 11,
maybe. It is only pencil." with *turn it back*, *Rub the date out* and *Make it ink, for good*. With the app in a running
emulator and [PICO CLI](https://www.npmjs.com/package/@picoxr/pico-cli) installed, this walks through all of it and checks every
answer, in about a minute and a half. It clears the app's data first.

```
python3 tools/walk.py
```

## Build

JDK 17 and the Android SDK, platform 35.

```
./gradlew :core:test                # the rules, the clock and the storage; no emulator
./gradlew :app:assembleAppRelease   # the app
```

| Module | What is in it |
|---|---|
| `core` | Plain Kotlin, no Android: what a note can become, when its next time is, how a sentence is read, how a home is written down. |
| `app` | The room: panels, entities, light and sound. |

`app` has two variants. `app` is the one to install. `film` adds equipment for scripted takes (a stand-in room, commands
over adb, and a hand drawn from the tracked joints, because the emulator reports a hand and shows none). None of that is in `app`.

How an AI agent built it, and what looking at the screen caught: [PROCESS.md](PROCESS.md).

## Sound and type

The truck is "City garbage truck, residential neighborhood" by freesound_community, Pixabay Content License. The
handwriting is Caveat, SIL Open Font License 1.1.

## Licence

Apache License 2.0, see [LICENSE](LICENSE). What comes from others is listed in [NOTICE](NOTICE).
