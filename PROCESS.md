# How the agent built this

I didn't type the code. I said what I wanted and what felt wrong. An AI coding agent wrote the Kotlin, ran the app in the
PICO emulator, recorded it, looked at the frames and went back to the code.

Tests cover the rules: what a note may become, when its next time is, how a sentence is read. They can't tell you that a
note never turned. Only looking can.

## The loop

1. Change the code, run the tests, build the app.
2. Start it in the emulator and use it like a stranger: mouse, keyboard, tracked hand.
3. Record that, cut the recording into frames, look at them.
4. Fix what the frames show. Then record it again, because a fix nobody has seen is a guess.

For some rounds a second agent got only the recording and the judge's instructions, without the code. It had no reason to be kind.

## What the recordings and screenshots caught

| On the screen | Why the code looked fine | Commit |
|---|---|---|
| The words on a note changed, but the paper never turned | Angles were sent in radians. The SDK expects degrees, so half a turn became three degrees | `fd88181` |
| After a restart the notes had moved with the person | The scene's origin is wherever your head is at launch. The home is pinned to the room now | `dc35fd6` |
| After an emulator reboot the pin was gone and nothing replaced it | Finding the old pin worked. Nobody had tried losing it | `03003b9` |
| Typing on a new note walked the camera across the room | Until the line is clicked, the emulator reads `W` `A` `S` `D` as steps. The line now says when it is listening | `df18d56` |
| One note cut the corner off the next | The transparent part of a panel still hides what is behind it. The thread is its own panel now | `e50f776` |
| "Not yet." stayed on the wall, and the truck's light passed at night | Each worked alone. They failed in the order a person does things | `8128aeb` |
| Turning your head showed the edge of the dark | The dark was in front of you. It is all round you now | `a58b134` |
| "Hold to make it ink", and nobody ever did | Leo's date was already ink. Now it stays pencil until a hand holds it | `9ecb80c` |

The first row is in the film as take 1 and take 2. The agent that saw only the recording wrote: "The notes do not turn.
[…] the words change between two neighbouring frames while the paper keeps its width to within a few pixels."

## What stayed with me

The choosing. The agent proposed ideas, scenes and lines, and I turned most of them down. This is one I kept.

## What a recording can't tell

How it feels on a headset, and how it sounds in a room. Everything above was seen in the emulator only.
