# How the agent built this

I built it together with an AI coding agent, Claude Code. I said what I wanted, and when something felt wrong I sent it back. The agent wrote the first prototypes with
Claude Opus 5.5 and this app with Opus 5.6, ran the app in the PICO emulator, recorded it, looked at the frames and went back to the code.

Tests cover the rules: what a note may become, when its next time is, how a sentence is read. They can't tell you that a
note never turned: on that build [39 of 39 passed](evidence/tests_while_nothing_turned.txt). Only looking can.

![Two rows of five video frames. Above, the words on the note change and the paper stays flat. Below, the note turns.](evidence/pictures/1_the_note_turns.jpg)

## The loop

1. Change the code, run the tests, build the app.
2. Start it in the emulator and use it like a stranger: mouse, keyboard, scripted hand.
3. Record that, cut the recording into frames, look at them.
4. Fix what the frames show. Then record it again, because a fix nobody has seen is a guess.

In one round a second agent got the recording and the README, but not the code. It had no reason to be kind.

## What the recordings and screenshots caught

| On the screen | Why the code looked fine | Commit |
|---|---|---|
| The words on a note changed, but the paper never turned | Angles were sent in radians. The SDK expects degrees, so half a turn became three degrees | `c667a21` |
| After a restart the notes had moved with the person | The scene's origin is wherever your head is at launch. The home is pinned to the room now | `bae8c9a` |
| After an emulator reboot the pin was gone and nothing replaced it | Finding the old pin worked. Nobody had tried losing it | `43313c1` |
| Typing on a new note walked the camera across the room | Until the line is clicked, the emulator reads `W` `A` `S` `D` as steps. The line now says when it is listening | `9159640` |
| One note cut the corner off the next | The transparent part of a panel still hides what is behind it. The thread is its own panel now | `3d36f64` |
| "Not yet." stayed on the wall, and the truck's light passed at night | Each worked alone. They failed in the order a person does things | `0b03a0d` |
| Turning your head showed the edge of the dark | The dark was in front of you. It is all round you now | `835f163` |
| The whole walk by name passed, and with a mouse the date by the window couldn't be held | The clickable air hung nearer than that one note and took the press. A name goes straight to the note; a mouse has to get there | `2174a77` |
| In the living room the note said "in this bed" in front of a television | The home had been laid out for one bedroom. Now the headset is asked where the curtain and the bed are, and [what it answered](core/src/test/resources) is in the tests | `46a35a9` |
| "Pick a place for it", said the wall, and a click on those very words did nothing | The words hang in front of the empty place they ask for. A press on them now goes to the place behind. They also appear by the window first, where you are still looking | `0de164e` |
| "Hold to make it ink", and nobody ever did | Leo's date was already ink. Now it stays pencil until a hand holds it | `89c4d9c` |
| Left by the Home button and opened again, the app showed an empty room | The scripts closed it by killing it. The Home button only puts the room away, and the app went on thinking it was open | `f10df1a` |

The first row is in the film, at 0:42. That agent, which never saw the code, wrote: "The notes do not turn.
[…] the words change between two neighbouring frames while the paper keeps its width to within a few pixels."
More of what it wrote, and what came of it: [evidence/second_agent.md](evidence/second_agent.md).

## What PICO CLI caught

We asked PICO CLI what the room offers to somebody who can't see it (`pico-cli interact query`). It found seven lines of
text and nothing to press. The words were ordinary text, so they could be read. Turning a note was our own gesture code,
and only a hand or a mouse could reach it.

Now a note says what is written on it, whether that is ink or pencil and whether its lamp is on. It also offers by name
what a hand can do: turn it over, rub the date out, make it ink, take it down (`6aa3cf6`).

The agent uses the same names. `tools/walk.py` goes through the app from the first morning to a note of its own, closes
it, opens it again and checks what the room says along the way. On its first run it closed the app while the new note
was still showing its back, and it had to learn to wait for a note to turn round, like anybody else in the room.

What PICO CLI returned: [query_before.json](evidence/query_before.json) on the first morning, before the change, and
[query_after.json](evidence/query_after.json) on the first morning now, with one note turned over. The last walk, line by line: [walk.txt](evidence/walk.txt).

## What two critics caught

Later two more agents judged the app, the page and the film as a jury would, each without seeing the other's
notes. Both saw that the three notes hung in one view, so there was nothing to turn round for. One added that the best
moment, the truck's shadow on the curtain, was "in the film and on the cover but not in the app". Now the note by the window hangs by the window, out of
sight from where you start, and the truck stops behind that curtain (`4781b37`).

![Before, three notes in one view of the bedroom. After, two of them, and the third by the window, to the left.](evidence/pictures/2_one_is_by_the_window.jpg)

In the next round one of them wrote: "Today the app ignores your hand. Make it true." The hand was in our film, and the app
didn't see it. Now it does (`aebd84f`). What both wrote: [evidence/critics.md](evidence/critics.md).

The other wrote that "the sample home fits one virtual room". It did. The agent went looking in the SDK's own classes and
found that the headset gives names to what is in the room: curtain, window, bed. Now the notes ask for those (`46a35a9`).

![In the living room. Before, the note says "in this bed" by a television. After, it doesn't. Then the truck's shadow on that room's curtain.](evidence/pictures/3_another_room.jpg)

All the pictures here are taken from recordings and captures of the emulator, cropped and put side by side.

## What stayed with me

The choosing. The agent proposed ideas, scenes and lines, and I decided what stayed. This is one I kept.

