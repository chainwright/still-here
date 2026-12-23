#!/usr/bin/env python3
"""Walk through Still Here without a mouse or a hand: only by the names a screen reader would say.

Needs the app installed on a running PICO Emulator, adb, and PICO CLI (npm: @picoxr/pico-cli).
    python3 tools/walk.py            # PICO_CLI=/path/to/pico-cli if it is not on the PATH
    python3 tools/walk.py other      # only the second, shorter walk
It clears the app's data first. Every line it prints was read back from the running app.
"""
import json, os, shutil, subprocess, sys, time

CLI = shutil.which(os.environ.get("PICO_CLI", "pico-cli")) or sys.exit("PICO CLI not found: npm install -g @picoxr/pico-cli, or set PICO_CLI")
APP = "live.automateai.stillhere"
SET_TEXT = 2097152
failed = 0
seen = []  # what the last look returned


def cli(*args):
    out = subprocess.run([CLI, "interact", *args, "--package", APP, "--format", "json"], capture_output=True, text=True, timeout=40)
    try:
        return json.loads(out.stdout)
    except ValueError:
        sys.exit("pico-cli said: " + (out.stdout + out.stderr)[:400])


def heard():
    global seen
    data = cli("query").get("data") or {}
    seen = data.get("controls", []) + data.get("content", [])
    return seen


def find(words, nodes):
    """The node whose words contain every part of [words]; "..." stands for what depends on the day."""
    return next((n for n in nodes if all(w in n["name"].replace("\n", " ") for w in words.split("..."))), None)


def expect(words, wait=6.0, gone=False):
    """The room says [words] within [wait] seconds (or, with gone, stops saying them)."""
    global failed
    end = time.time() + wait
    while True:
        node = find(words, heard())
        if bool(node) != gone or time.time() > end:
            break
        time.sleep(0.4)
    ok = bool(node) != gone
    failed += not ok
    print(("  ok    " if ok else "  FAIL  ") + ("no longer: " if gone else "") + (node["name"].replace("\n", " ") if node else words), flush=True)
    return node


def do(words, action, text=None):
    global failed
    for nodes in (lambda: seen, heard):  # look again only if the last look did not show it
        node = find(words, nodes())
        act = next((a for a in (node or {}).get("actions", []) if action in (a.get("label"), a["key"])), None)
        if act:
            break
    if not act:
        failed += 1
        print(f"  FAIL  no action '{action}' on '{words}'")
        return
    more = ["--arguments", json.dumps({"ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE": text})] if text else []
    status = cli("perform", "--node", node["node"], "--action-id", str(act["id"]), *more).get("tool_status")
    failed += status != "SUCCESS"
    print(f"> {words}: {text or action}" + ("" if status == "SUCCESS" else f"  ({status})"), flush=True)


def head(where):
    subprocess.run([CLI, "camera", *where, "--format", "json"], capture_output=True, timeout=40)
    print("> the head: " + " ".join(where[2:] or ["back to the bed"]), flush=True)


def adb(*args):
    return subprocess.run(["adb", "shell", *args], capture_output=True, text=True).stdout


def start(fresh):
    if fresh:
        adb("pm", "clear", APP)
        for asked in ("SPATIAL_DATA", "HAND_TRACKING"):  # the two questions a person answers on the first launch
            adb("pm", "grant", APP, "com.picovr.permission." + asked)
    else:
        adb("am", "force-stop", APP)
    adb("am", "start", "-n", APP + "/.LaunchActivity")


def story():
    print("The story: one of the three is over")
    start(fresh=True)
    expect("Leo waves at the garbage truck. Every Monday, from this window.", 15)
    do("Mom's call", "turn it over")
    expect("The last time Mom called: nothing is written.")
    do("One more chapter", "turn it over")
    expect("The last time Leo asked for one more: ")
    do("Leo asked for one more", "Rub the date out")
    expect("One of the three has already happened for the last time.", 12)
    expect("One more chapter. T", 12)
    expect("Mom's call. ", 12)
    expect("Leo waves at the garbage truck. Every Monday, from this window. It is dark.")
    head(["move", "--text", "turn left 45 degrees"])
    do("Leo waves", "turn it over")
    expect("Leo ran to wave: Dec 7, maybe. It is only pencil.")
    do("Leo ran to wave", "Make it ink, for good")
    expect("Dec 7, in ink. He's seven now. It is dark.")
    expect("A truck stops outside. Somebody waves.", 20)
    do("A truck stops outside", "wave back")
    expect("The driver has seen you. He waves again.")
    expect("The truck still comes.", 25)
    head(["reset"])
    do("An empty place", "hang a note of your own here") if expect("An empty place in the room", 15) else None
    expect("One thing that still happens here")
    do("One thing that still happens here", "set_text", "Coffee with Dad")
    do("Thursday", "click")
    do("Hang it", "click")
    expect("The last time: Coffee with Dad. Nothing is written.")
    expect("Coffee with Dad. T", 14)  # it has turned its face back by itself: This, Tomorrow or Today
    print("The app is closed and opened again")
    start(fresh=False)
    expect("Coffee with Dad. T", 15)
    expect("in ink. He's seven now.")
    do("Coffee with Dad", "turn it over")
    do("Coffee with Dad", "Write today in pencil")
    expect("maybe. It is only pencil. It is dark.")
    do("Coffee with Dad", "Rub the date out")
    expect("Coffee with Dad. Nothing is written.")
    do("Coffee with Dad", "Take it down")
    expect("Coffee with Dad", gone=True)


def other_day():
    print("Another day: every date is rubbed out")
    start(fresh=True)
    expect("Leo waves at the garbage truck. Every Monday, from this window.", 15)
    for name, back in (("Leo waves", "Leo ran to wave"), ("One more chapter", "Leo asked for one more")):
        do(name, "turn it over")
        do(back, "Rub the date out")
    do("Mom's call", "turn it over")
    expect("All three still happen.", 12)
    # nobody turns to the window or waves this time: the driver waits, the room says where to look, and then he waves anyway
    expect("Look to the window.", 20)
    expect("A truck stops outside. Somebody waves.", 25)
    expect("Leo waves at the garbage truck. T...Its lamp is on.", 30)


t = time.time()
if "other" not in sys.argv:
    story()
other_day()
print(f"{failed} failed, {time.time() - t:.0f} s")
sys.exit(bool(failed))
