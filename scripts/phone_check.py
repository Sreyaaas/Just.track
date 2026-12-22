"""Installs a release APK on the connected emulator, presses its way through the app and fails if it crashes.

Usage: python scripts/phone_check.py app.apk [output folder]

For test emulators only: it uninstalls the app first. It refuses to run on a real phone.
"""

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "com.justtrack.app"
APK = sys.argv[1]
OUT = Path(sys.argv[2] if len(sys.argv) > 2 else "phone-check")
OUT.mkdir(parents=True, exist_ok=True)
failures = []
shot_number = 0


def adb(*args, check=False, binary=False):
    done = subprocess.run(["adb", *args], capture_output=True, check=check, timeout=180)
    return done.stdout if binary else done.stdout.decode("utf-8", "replace")


def shell(command):
    return adb("shell", command)


def nodes():
    for attempt in range(12):
        # Remove the old dump first: a failed dump would otherwise show the previous screen.
        # On a slow emulator an earlier dump can hang and block every one after it, so clear it out.
        if attempt >= 3:
            shell("pkill -f uiautomator")
        cmd = "uiautomator dump --compressed /sdcard/ui.xml" if attempt % 2 else "uiautomator dump /sdcard/ui.xml"
        shell(f"rm -f /sdcard/ui.xml; {cmd}")
        raw = adb("exec-out", "cat", "/sdcard/ui.xml")
        start = raw.find("<?xml")
        if start >= 0:
            try:
                return list(ET.fromstring(raw[start:].strip().encode("utf-8")).iter("node"))
            except ET.ParseError:
                pass
        time.sleep(1)
    return []


def find(label, exact=False):
    for node in nodes():
        for value in (node.get("text", ""), node.get("content-desc", "")):
            if value and (value == label if exact else label.lower() in value.lower()):
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def screenshot(name):
    global shot_number
    shot_number += 1
    (OUT / f"{shot_number:02d}-{re.sub(r'[^a-z0-9]+', '-', name.lower())}.png").write_bytes(
        adb("exec-out", "screencap", "-p", binary=True)
    )


def empty_previews():
    """Names of the widget previews on screen that are one flat colour."""
    raw = adb("exec-out", "screencap", binary=True)
    width, height = (int.from_bytes(raw[i:i + 4], "little") for i in (0, 4))
    start = len(raw) - width * height * 4
    empty, seen = [], []
    for node in nodes():
        label = node.get("content-desc", "")
        if not label.endswith("widget preview"):
            continue
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
        if y2 - y1 < 60:
            continue
        seen.append(label)
        colours = {
            raw[at:at + 4]
            for y in range(y1 + 4, y2 - 4, 4)
            for x in range(x1 + 4, x2 - 4, 4)
            for at in [start + (y * width + x) * 4]
        }
        if len(colours) < 4:
            empty.append(label)
    return empty, seen


def launch():
    shell(f"am start -W -n {PACKAGE}/.MainActivity")
    time.sleep(4)


def crashed(step):
    log = adb("logcat", "-d", "-b", "crash", "-v", "brief")
    if PACKAGE not in log:
        return False
    failures.append(step)
    print(f"CRASH after: {step}\n{log}", flush=True)
    (OUT / f"crash-{len(failures)}.txt").write_text(f"{step}\n\n{log}", encoding="utf-8")
    screenshot(f"crash {step}")
    adb("logcat", "-c", "-b", "all")
    shell(f"am force-stop {PACKAGE}")
    launch()
    dismiss = find("Not now")
    if dismiss:
        shell(f"input tap {dismiss[0]} {dismiss[1]}")
        time.sleep(1)
    return True


def hide_keyboard():
    if "mInputShown=true" in shell("dumpsys input_method"):
        shell("input keyevent 4")
        time.sleep(1.5)


def system_freeze():
    """A slow emulator sometimes shows "Pixel Launcher isn't responding" over everything. That's
    the emulator, not this app, so wait it out instead of failing every step after it."""
    wait = find("Wait", exact=True)
    if wait and find("responding") is not None:
        print("emulator showed a not-responding box; pressed Wait", flush=True)
        shell(f"input tap {wait[0]} {wait[1]}")
        time.sleep(2)
        return True
    return False


def press(label, exact=False, required=True, wait=1.5):
    system_freeze()
    spot = find(label, exact)
    for _ in range(3 if required else 0):
        if spot is not None:
            break
        time.sleep(2)
        system_freeze()
        spot = find(label, exact)
    if spot is None:
        if required:
            print(f"not on screen: {label}", flush=True)
            screenshot(f"missing {label}")
            failures.append(f"could not find '{label}'")
        return False
    shell(f"input tap {spot[0]} {spot[1]}")
    time.sleep(wait)
    return not crashed(f"pressing '{label}'")


def back(step="back"):
    shell("input keyevent 4")
    time.sleep(1.2)
    crashed(step)


def add_entry(button, digits, category):
    if not press(button, exact=True, wait=2.5):
        return
    # Android 8 opens the keyboard over the number keys.
    hide_keyboard()
    for digit in digits:
        press(digit, exact=True, wait=0.3)
    hide_keyboard()
    press("choose category", wait=2)
    press(category, wait=2)
    # Picking a category only chooses it; this saves the entry.
    press(f"ADD • {category}", wait=2.5)


def open_from_sidebar(label):
    if find("Open menu", exact=True) is None:
        # Lost: start from the home screen, so one wrong turn doesn't fail everything after it.
        shell(f"am force-stop {PACKAGE}")
        launch()
    press("Open menu", exact=True, wait=1.5)
    if not press(label, exact=True, required=False, wait=3):
        shell("input swipe 200 1100 200 400 300")
        time.sleep(1)
        press(label, exact=True, wait=3)
    screenshot(label)


def main():
    if "emulator" not in adb("get-serialno"):
        sys.exit("Refusing to run: this is not an emulator.")
    adb("uninstall", PACKAGE)
    print(adb("install", "-g", APK), flush=True)
    adb("logcat", "-c", "-b", "all")
    launch()
    crashed("opening the app")
    # A new install first asks what you want to track.
    screenshot("what to track")
    press("Skip, use the usual set", required=False, wait=2)
    screenshot("home empty")

    press("records", wait=2)
    screenshot("list empty")
    press("Chart View", required=False, wait=2)

    add_entry("Add Expense", "120", "Food")
    add_entry("Add Expense", "45", "Transport")
    add_entry("Add Income", "900", "Salary")
    screenshot("home with entries")

    press("records", wait=2.5)
    screenshot("list")
    press("By Day", required=False, wait=2)
    press("By Category", required=False, wait=2)
    press("Chart View", required=False, wait=2)

    press("SPENT", exact=True, wait=2)
    screenshot("received")
    press("RECEIVED", exact=True, wait=2)
    centre = find("SPENT", exact=True)
    if centre:
        # Flip spent/received quickly, part-way through the animations.
        for pause in (0.1, 0.3, 0.05, 0.5, 0.1, 0.2, 0.05, 0.8, 0.1, 0.4):
            shell(f"input tap {centre[0]} {centre[1]}")
            time.sleep(pause)
        time.sleep(2)
        crashed("flipping spent/received quickly")

    press("Spend Analysis", exact=True, wait=3)
    screenshot("analysis")
    back("leaving spend analysis")

    if len(sys.argv) <= 3:
        # What ChatGPT or Claude sends when someone taps Share and picks just.track.
        shell(f"am start -W -n {PACKAGE}/.MainActivity -a android.intent.action.SEND -t text/plain "
              "--es android.intent.extra.TEXT 'https://claude.ai/share/1' --es android.intent.extra.SUBJECT 'Spiti plan'")
        time.sleep(4)
        crashed("sharing a chat")
        screenshot("shared chat")
        hide_keyboard()
        press("Tomorrow morning", exact=True, wait=3)
        press("Don’t allow", required=False)
        press("Save", exact=True, wait=3)
        screenshot("saved chats")
        press("Spiti plan", exact=True, wait=5)
        screenshot("opened the chat")
        shell(f"am start -W -n {PACKAGE}/.MainActivity")
        time.sleep(2)
        back("leaving saved chats")

        open_from_sidebar("Settings")
        press("Search settings", wait=2)
        shell("input text bug")
        time.sleep(2)
        hide_keyboard()
        press("Report a bug", exact=True, wait=5)
        screenshot("reported a bug")
        shell(f"am start -W -n {PACKAGE}/.MainActivity")
        time.sleep(2)
        back("leaving settings search")
        back("leaving settings")

        # Draws every widget with the release build, where missing keep rules have broken them before.
        open_from_sidebar("Settings")
        press("Widgets", exact=True, wait=8)
        all_seen = set()
        for part in range(11):
            empty, seen = empty_previews()
            if empty:
                time.sleep(10)
                empty, seen = empty_previews()
            all_seen.update(seen)
            screenshot(f"widgets {part + 1}")
            failures.extend(f"{label} is empty" for label in empty)
            shell("input swipe 200 1000 200 500 600")
            time.sleep(2)
        print(f"Widget previews seen: {sorted(all_seen)}", flush=True)
        # The last ones can be out of view on some screens.
        if len(all_seen) < 7:
            failures.append(f"saw only {len(all_seen)} widget previews")
        crashed("the widgets page")
        # A widget that can't be drawn leaves an empty card, not a crash.
        drawing = [line for line in adb("logcat", "-d", "-v", "time").splitlines() if "JustTrack/Widget" in line]
        for line in drawing:
            print(line, flush=True)
        if any("Couldn't draw" in line for line in drawing):
            failures.append("a widget preview is empty")
        back("leaving widgets")
        back("leaving settings")

    # A new install starts with only the core features in the menu; the rest are under More features.
    sidebar = ["Trips", "Settle up", "Bills & subscriptions", "Cards & coupons", "Settings"]
    if len(sys.argv) > 3:
        sidebar = sys.argv[3].split(",")
    for place in sidebar:
        open_from_sidebar(place)
        back(f"leaving {place}")

    # Turn the phone, and use large text.
    shell("settings put system accelerometer_rotation 0; settings put system user_rotation 1")
    time.sleep(3)
    crashed("turning the phone sideways")
    screenshot("sideways")
    shell("settings put system user_rotation 0; settings put system font_scale 1.5")
    time.sleep(4)
    crashed("large text")
    press("records", required=False, wait=2)
    screenshot("large text list")
    shell("settings put system font_scale 1.0")

    (OUT / "logcat.txt").write_text(adb("logcat", "-d", "-v", "time", "*:W"), encoding="utf-8")
    if failures:
        sys.exit("Problems:\n- " + "\n- ".join(failures))
    print("No crashes.")


main()
