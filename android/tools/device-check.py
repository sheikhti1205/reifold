#!/usr/bin/env python3
"""Prove the workbench on a real emulator.

Checks launch, every top-level destination, creating a project, adding a task due
today, filtering it out and back, switching the project between List and Board and
finding the layout kept, the task appearing on Home, opening it, archiving it out
of every list, restoring it from its project, completing it from its own screen,
the project's task count, and archiving the project. It also checks back behaviour,
that the theme, accent and density survive a process restart, that the app still
opens at twice the text size, that search narrows the list, that quick capture opens
from a screen header, that a board column captures a task, that text shared from
another app arrives in it, that a backup written through the system picker comes
back on a clean install, and that an expanded window puts the task beside its list
while a medium window opens it over the list. Screenshots are written to
device-screens so the run can be reviewed.
"""

import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PACKAGE = "dev.reifold.local"
ACTIVITY = f"{PACKAGE}/dev.reifold.app.MainActivity"
# The emulator step runs from the repository root, so resolve the folder from this
# file instead of the working directory.
OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "device-screens")

DESTINATIONS = [
    ("Work", "No projects yet"),
    ("My Tasks", "Every task you have, across all projects."),
    ("Inbox", "What changed, newest first."),
    ("You", "APPEARANCE"),
]

# A wide window replaces the bottom bar with a rail on the left edge. At 420dpi
# the rail is about 210px wide; anything starting further right is content.
RAIL_DESTINATIONS = {"Home", "Work", "My Tasks", "Inbox", "You"}
RAIL_EDGE = 300


def adb(*args, binary=False):
    result = subprocess.run(["adb", *args], capture_output=True)
    if result.returncode != 0:
        raise SystemExit(
            f"adb {' '.join(args)} failed: {result.stderr.decode(errors='replace')}"
        )
    return result.stdout if binary else result.stdout.decode(errors="replace")


def dump():
    last = ""
    for _ in range(5):
        adb("shell", "uiautomator", "dump", "/sdcard/window.xml")
        raw = adb("exec-out", "cat", "/sdcard/window.xml")
        try:
            return ET.fromstring(raw)
        except ET.ParseError as error:
            last = str(error)
            time.sleep(0.6)
    raise SystemExit(f"could not read the UI hierarchy: {last}")


def dismiss_system_dialog(tree):
    """A loaded emulator can raise a launcher ANR over the app. Wait, then retry."""
    blocked = [node for node in tree.iter("node") if "isn't responding" in text_of(node)]
    if not blocked:
        return False
    node = find(tree, "Wait")
    if node is None or centre(node) is None:
        return False
    tap_node(node)
    time.sleep(1)
    return True


def dump_settled():
    tree = dump()
    if dismiss_system_dialog(tree):
        tree = dump()
    return tree


def text_of(node):
    return node.get("text") or ""


def matches(tree, text):
    return [node for node in tree.iter("node") if text in text_of(node)]


def find_desc(tree, description):
    for node in tree.iter("node"):
        if description == (node.get("content-desc") or ""):
            return node
    return None


def find(tree, text):
    """Prefer a node whose whole text matches, so a dialog button wins over a label."""
    exact = [node for node in tree.iter("node") if text_of(node) == text]
    if exact:
        return exact[0]
    found = matches(tree, text)
    return found[0] if found else None


def centre(node):
    bounds = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not bounds:
        return None
    x1, y1, x2, y2 = map(int, bounds.groups())
    return (x1 + x2) // 2, (y1 + y2) // 2, y1


def expect(text, message, attempts=3):
    for attempt in range(attempts):
        tree = dump_settled()
        if find(tree, text) is not None:
            print(f"ok: {message}", flush=True)
            return
        if attempt < attempts - 1:
            time.sleep(0.8)
    capture_failure(message)
    raise SystemExit(f"missing {message}: {text!r}")


def seen(text, attempts=3):
    """Whether the text is on screen, without leaving evidence behind when it is not."""
    for attempt in range(attempts):
        if find(dump_settled(), text) is not None:
            return True
        if attempt < attempts - 1:
            time.sleep(0.8)
    return False


def expect_revealed(text, message):
    tree = reveal(text)
    if find(tree, text) is None:
        capture_failure(message)
        raise SystemExit(f"missing {message}: {text!r}")
    print(f"ok: {message}", flush=True)


def tap_enabled(text):
    """Tap the first control with this text or description that is not disabled."""
    tree = dump_settled()
    for node in tree.iter("node"):
        label = text_of(node)
        if label != text and (node.get("content-desc") or "") != text:
            continue
        if node.get("enabled", "true") != "true":
            continue
        point = centre(node)
        if point is None:
            continue
        adb("shell", "input", "tap", str(point[0]), str(point[1]))
        time.sleep(0.8)
        return True
    return False


def tap_id(resource_id):
    """Tap the first enabled control with this platform identifier."""
    tree = dump_settled()
    for node in tree.iter("node"):
        if node.get("resource-id") != resource_id:
            continue
        if node.get("enabled", "true") != "true":
            continue
        point = centre(node)
        if point is None:
            continue
        adb("shell", "input", "tap", str(point[0]), str(point[1]))
        time.sleep(0.8)
        return True
    return False


def open_roots():
    """Open the folder drawer of a system file picker."""
    tree = dump_settled()
    for node in tree.iter("node"):
        if "Show roots" in (node.get("content-desc") or "") and centre(node):
            tap_node(node)
            time.sleep(0.8)
            return True
    return False


def choose_downloads():
    """Steer a system file picker to Downloads, opening the drawer if needed."""
    if tap_enabled("Downloads"):
        time.sleep(0.8)
        return True
    if open_roots() and tap_enabled("Downloads"):
        time.sleep(0.8)
        return True
    return False


def save_backup():
    """Finish the create-document picker, placing the file in Downloads.

    The picker's confirm control is a platform button whose label the system
    upper-cases on some builds, so it is found by its identifier as well as by
    name.
    """
    for _ in range(5):
        if tap_id("android:id/button1"):
            return
        if tap_enabled("Save") or tap_enabled("SAVE"):
            return
        choose_downloads()
    capture_failure("the save picker")
    raise SystemExit("could not save the backup file")


def backup_files():
    """The backup files already in Downloads, newest listing first."""
    listing = adb("shell", "ls", "/sdcard/Download")
    return [
        line.strip()
        for line in listing.splitlines()
        if line.strip().startswith("reifold-backup-")
    ]


def open_backup():
    """Pick the newest backup file from the system open-document picker."""
    for _ in range(5):
        tree = dump_settled()
        for node in tree.iter("node"):
            label = text_of(node)
            if not label.startswith("reifold-backup-"):
                continue
            if node.get("enabled", "true") != "true" or centre(node) is None:
                continue
            x, y, _ = centre(node)
            adb("shell", "input", "tap", str(x), str(y))
            time.sleep(1)
            return
        choose_downloads()
    capture_failure("the restore picker")
    raise SystemExit("could not choose the backup file in the restore picker")


def last_exit_reason():
    """The reason the system recorded for the app's last exit, for the log."""
    try:
        exits = adb("shell", "dumpsys", "activity", "exit-info", PACKAGE)
    except SystemExit:
        return "exit info unavailable"
    for line in exits.splitlines():
        if line.strip().startswith("reason="):
            return line.strip()
    return "no exit reason recorded"


def restore_backup():
    """Pick the backup and open its confirmation, retrying once if the pick kills the app.

    The emulator has removed the app's task as the document picker returned the
    file, which leaves the app relaunched on the You screen with no dialog. The
    restore writes nothing until the confirmation is accepted, so starting again
    from a fresh launch is safe. A second failure is a real one and is reported.
    """
    for attempt in range(2):
        tap_text("Restore")
        time.sleep(1.5)
        if attempt == 0:
            screenshot("23-restore-picker")
        open_backup()
        if seen("Restore this backup?", attempts=4):
            print("ok: the restore confirmation", flush=True)
            return
        # Record why the app went away, so a retry that succeeds still leaves the
        # evidence a later failure would need.
        print(f"  the app's last exit: {last_exit_reason()}", flush=True)
        print(
            "the restore dialog did not appear after picking the file; starting again",
            flush=True,
        )
        adb("shell", "am", "force-stop", PACKAGE)
        time.sleep(1)
        launch()
        tap_navigation("You")
    capture_failure("the restore confirmation")
    raise SystemExit("missing the restore confirmation: 'Restore this backup?'")


def open_task(title, message):
    """Open a task from a list row, retrying a tap the emulator dropped.

    A row tap is injected while the previous screen is still settling, and a
    loaded emulator can swallow one without any visible change. Tapping again
    from the list that is still on screen is harmless, so the check reads the
    hierarchy after each tap instead of trusting the first one.
    """
    for attempt in range(3):
        tap_text_here(title)
        time.sleep(1)
        tree = dump_settled()
        if find(tree, "DETAILS") is not None:
            print(f"ok: {message}", flush=True)
            return tree
    capture_failure(message)
    raise SystemExit(f"missing {message}: {title!r}")


def open_project(name, message):
    """Open a project from the Work list, retrying a dropped tap."""
    for attempt in range(3):
        tap_text_here(name)
        time.sleep(1)
        tree = dump_settled()
        if find(tree, "Add task") is not None:
            print(f"ok: {message}", flush=True)
            return tree
    capture_failure(message)
    raise SystemExit(f"missing {message}: {name!r}")


def tap_navigation(label):
    """Tap the bottom navigation item, not a heading with the same text.

    A cold emulator can drop an injected tap while the system is busy, so the tap
    is repeated until the destination reports itself selected. A dialog that just
    closed can leave the keyboard over the bar, so it is put away first.
    """
    hide_keyboard()
    for _ in range(3):
        tree = dump_settled()
        candidates = [node for node in matches(tree, label) if centre(node)]
        if not candidates:
            raise SystemExit(f"could not find {label!r} to tap")
        node = max(candidates, key=lambda candidate: centre(candidate)[2])
        x, y, _ = centre(node)
        adb("shell", "input", "tap", str(x), str(y))
        time.sleep(1.5)
        if navigation_selected(label):
            return
    raise SystemExit(f"the {label!r} destination did not open")


def navigation_selected(label):
    """True when a navigation item with this label reports itself selected."""
    tree = dump_settled()
    parents = {child: parent for parent in tree.iter() for child in parent}
    for node in matches(tree, label):
        current = node
        while current is not None:
            if current.get("selected") == "true":
                return True
            current = parents.get(current)
    return False


def node_bounds(node):
    found = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not found:
        return None
    return tuple(map(int, found.groups()))


def rail_labels(tree):
    """The destinations a wide window keeps in its rail, not in a bottom bar."""
    return [
        node for node in tree.iter("node")
        if text_of(node) in RAIL_DESTINATIONS
        and node_bounds(node) is not None
        and node_bounds(node)[0] < RAIL_EDGE
    ]


def tap_rail(label):
    """Tap a destination in the rail that a wide window puts on the left edge."""
    hide_keyboard()
    for _ in range(3):
        tree = dump_settled()
        candidates = [
            node for node in matches(tree, label)
            if node_bounds(node) is not None and node_bounds(node)[0] < RAIL_EDGE
        ]
        if not candidates:
            raise SystemExit(f"could not find {label!r} in the rail")
        point = centre(candidates[0])
        adb("shell", "input", "tap", str(point[0]), str(point[1]))
        time.sleep(1.5)
        if navigation_selected(label):
            return
    raise SystemExit(f"the {label!r} destination did not open from the rail")


def reveal(text, attempts=8):
    """Return a dump that contains the text, scrolling down if needed.

    The swipe stays in the middle of the screen rather than running its full
    height, so it scrolls the column inside a dialog as well as a whole screen.
    """
    tree = dump_settled()
    for _ in range(attempts):
        if find(tree, text) is not None:
            return tree
        adb("shell", "input", "swipe", "540", "1500", "540", "700")
        time.sleep(0.8)
        tree = dump_settled()
    return tree


def scroll_to_top(times=5):
    """Return a screen that was read to its last row to its first row.

    reveal() only moves down, so a row above the current position would never be
    found after reading an action at the bottom of the task screen.
    """
    for _ in range(times):
        adb("shell", "input", "swipe", "540", "700", "540", "1500")
        time.sleep(0.5)


def tap_text(text):
    tree = reveal(text)
    node = find(tree, text)
    if node is None or centre(node) is None:
        capture_failure(f"missing {text}")
        raise SystemExit(f"could not find {text!r} to tap")
    x, y, _ = centre(node)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(0.8)


def tap_text_here(text):
    """Tap text that is already on screen, without a scroll that hides the evidence.

    A row the walkthrough just read has to be reachable without moving the screen.
    Scrolling for it would turn a lost screen into a lost screen plus a swipe.
    """
    tree = dump_settled()
    node = find(tree, text)
    if node is None or centre(node) is None:
        capture_failure(f"missing {text}")
        raise SystemExit(f"could not find {text!r} to tap")
    x, y, _ = centre(node)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(0.8)


def tap_desc(description):
    tree = dump_settled()
    node = find_desc(tree, description)
    if node is None or centre(node) is None:
        capture_failure(f"missing {description}")
        raise SystemExit(f"could not find {description!r} to tap")
    x, y, _ = centre(node)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(0.8)


def checked(text):
    """True when this text belongs to a control that is selected or checked."""
    tree = reveal(text)
    parents = {child: parent for parent in tree.iter() for child in parent}
    node = find(tree, text)
    while node is not None:
        if node.get("checked") == "true" or node.get("selected") == "true":
            return True
        node = parents.get(node)
    return False


def tap_chip(text):
    """Tap a chip by its label, so a heading with the same words is not hit."""
    tree = dump_settled()
    parents = {child: parent for parent in tree.iter() for child in parent}
    for node in tree.iter("node"):
        if text_of(node) != text:
            continue
        target = node
        while target is not None:
            if target.get("checkable") == "true":
                point = centre(target)
                if point is not None:
                    adb("shell", "input", "tap", str(point[0]), str(point[1]))
                    time.sleep(0.8)
                    return True
            target = parents.get(target)
    return False


def visible_controls(tree=None):
    """The controls the screen fully shows, as (node, label, bounds).

    A Compose row or navigation item usually holds its label in a child, and a
    screen reader reads the whole subtree, so a control is named when anything
    inside it carries text or a description. A row cut off by the edge of a
    scroll view drops its clipped children from the dump, so only a control that
    fits inside the screen is judged.
    """
    if tree is None:
        tree = dump_settled()
    parents = {child: parent for parent in tree.iter() for child in parent}
    controls = []
    for node in tree.iter("node"):
        if node.get("clickable") != "true" or node.get("enabled") == "false":
            continue
        bounds = node_bounds(node)
        if bounds is None or bounds[2] <= bounds[0] or bounds[3] <= bounds[1]:
            continue
        ancestor = parents.get(node)
        while ancestor is not None and ancestor.tag == "node":
            outer = node_bounds(ancestor)
            if outer is not None and (
                bounds[0] < outer[0] or bounds[1] < outer[1]
                or bounds[2] > outer[2] or bounds[3] > outer[3]
            ):
                bounds = None
                break
            ancestor = parents.get(ancestor)
        if bounds is None:
            continue
        label = " ".join(
            part
            for part in (
                (node.get("text") or "").strip(),
                (node.get("content-desc") or "").strip(),
            )
            if part
        ) or next(
            (
                ((part.get("text") or part.get("content-desc") or "").strip())
                for part in node.iter("node")
                if (part.get("text") or part.get("content-desc") or "").strip()
            ),
            "",
        )
        controls.append((node, label, bounds))
    return controls


def unlabelled_controls():
    """Controls a screen reader would reach without hearing what they do."""
    return [node.get("class") or "control" for node, label, _ in visible_controls() if not label]


def focus_order_problems():
    """Pairs of controls one container lists against the way it draws them.

    uiautomator walks the accessibility tree, which is the order a screen reader
    hears. Inside one container the tree should follow the screen: an upper row
    before a lower one, and in one band of rows the left control before the
    right. Containers are judged apart, because the shell composes the screen
    before the bars around it, and a control wrapped in a clickable parent is
    read as part of that parent, so only leaves are compared.

    The navigation bar is one such container, but with five destinations it
    alone offers four pairs. Its pairs still have to read in order; they are
    returned separately so a caller cannot mistake the bar for the screen.
    """
    tree = dump_settled()
    parents = {child: parent for parent in tree.iter() for child in parent}
    groups = {}
    for node, label, bounds in visible_controls(tree):
        if any(part.get("clickable") == "true" for part in node.findall(".//node")):
            continue
        holder = parents.get(node)
        while holder is not None and holder.get("clickable") == "true":
            holder = parents.get(holder)
        groups.setdefault(id(holder), []).append((label, bounds))
    problems = []
    compared = 0
    content = 0
    for controls in groups.values():
        labels = [label for label, _ in controls]
        navigation = len(controls) >= 3 and set(labels) <= RAIL_DESTINATIONS
        if not navigation:
            content += len(controls)
        for (first, a), (second, b) in zip(controls, controls[1:]):
            if not navigation:
                compared += 1
            same_band = a[1] < b[3] and b[1] < a[3]
            if same_band:
                if b[0] < a[0] - 4:
                    problems.append((first, second))
            elif b[1] < a[1] - 4:
                problems.append((first, second))
    return problems, compared, content


def check_controls(message, minimum=1):
    """A screen names the controls it shows and reads its own content in order.

    The navigation bar would otherwise satisfy any count by itself: five
    destinations always offer several pairs in one container. Only controls
    outside it count towards `minimum`, so a destination with nothing readable
    of its own fails instead of passing on the shell.
    """
    missing = unlabelled_controls()
    if missing:
        capture_failure(f"unlabelled controls on {message}")
        raise SystemExit(f"{message} has controls with no name: {sorted(set(missing))}")
    out_of_order, compared, content = focus_order_problems()
    if content < minimum:
        capture_failure(f"the reading order on {message}")
        raise SystemExit(
            f"{message} shows only the navigation bar to a screen reader, "
            f"with no control of its own"
        )
    if out_of_order:
        capture_failure(f"focus order on {message}")
        first, second = out_of_order[0]
        raise SystemExit(f"{message} reads {second!r} before {first!r}, out of order on the screen")
    return compared


def screenshot(name):
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, f"{name}.png")
    with open(path, "wb") as handle:
        handle.write(adb("exec-out", "screencap", "-p", binary=True))
    print(f"captured: {path}")


def capture_failure(message):
    """Leave the screen, hierarchy and logcat behind so a failure is diagnosable."""
    name = re.sub(r"[^a-z0-9]+", "-", message.lower()).strip("-")
    tree = dump()
    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, f"failure-{name}.xml"), "w", encoding="utf-8") as handle:
        handle.write(ET.tostring(tree, encoding="unicode"))

    texts = [text_of(node) for node in tree.iter("node") if text_of(node)]
    print("visible text: " + " | ".join(texts), flush=True)
    screenshot(f"failure-{name}")

    logcat = adb("logcat", "-d", "-t", "4000")
    crash = adb("logcat", "-d", "-b", "crash", "-t", "400")
    exits = adb("shell", "dumpsys", "activity", "exit-info", PACKAGE)
    with open(os.path.join(OUT, f"failure-{name}-logcat.txt"), "w", encoding="utf-8") as handle:
        handle.write(logcat)
        handle.write("\n\n=== crash buffer ===\n")
        handle.write(crash)
        handle.write("\n\n=== exit info ===\n")
        handle.write(exits)
    print("logcat tail:", flush=True)
    print("\n".join(logcat.strip().splitlines()[-40:]), flush=True)
    print("crash buffer:", flush=True)
    print("\n".join(crash.strip().splitlines()[-40:]), flush=True)
    print("exit info:", flush=True)
    print("\n".join(exits.strip().splitlines()[-40:]), flush=True)


def resumed_activity():
    status = adb("shell", "dumpsys", "activity", "activities")
    match = re.search(r"(?:mResumedActivity|topResumedActivity)[^\n]*?(\S+/\S+)", status)
    return match.group(1) if match else ""


def keyboard_shown():
    return "mInputShown=true" in adb("shell", "dumpsys", "input_method")


def hide_keyboard():
    """Put the keyboard away so it cannot sit over a bar that is about to be tapped."""
    if keyboard_shown():
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(0.8)


def tap_node(node):
    point = centre(node)
    if point is None:
        raise SystemExit("the target has no bounds")
    adb("shell", "input", "tap", str(point[0]), str(point[1]))


def enter_name(open_text, confirm_text, value):
    """Open a naming dialog, type the value and confirm it."""
    tap_text(open_text)
    tree = dump_settled()
    fields = [node for node in tree.iter("node") if node.get("class") == "android.widget.EditText"]
    if not fields:
        raise SystemExit(f"the dialog opened by {open_text!r} has no text field")
    tap_node(fields[0])
    time.sleep(0.5)
    adb("shell", "input", "text", value.replace(" ", "%s"))
    time.sleep(0.5)
    if keyboard_shown():
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(0.5)
    tap_text(confirm_text)


def add_task(title, due_today):
    """Add a task from a project screen, optionally due on the day the picker opens."""
    tap_text("Add task")
    tree = dump_settled()
    fields = [node for node in tree.iter("node") if node.get("class") == "android.widget.EditText"]
    if not fields:
        raise SystemExit("the task dialog has no title field")
    tap_node(fields[0])
    time.sleep(0.5)
    adb("shell", "input", "text", title.replace(" ", "%s"))
    time.sleep(0.5)
    if keyboard_shown():
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(0.5)
    if due_today:
        tap_text("Set due date")
        expect("Set", "the date picker")
        tap_text("Set")
    tap_text("Add")


def project_actions(name):
    tree = dump_settled()
    buttons = [node for node in tree.iter("node") if f"Actions for {name}" in (node.get("content-desc") or "")]
    if not buttons:
        raise SystemExit(f"no actions control for {name!r}")
    tap_node(buttons[0])


def leave_project():
    """Step out of a project that its destination restored.

    Work keeps the screen it was left on, so returning to it can land inside a
    project. The project's Add task control tells the two screens apart.
    """
    if find(dump_settled(), "Add task") is not None:
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)


def process_id():
    """The app's process id, or empty when it is not running.

    pidof exits non-zero when nothing matches, and for this check that is an
    answer rather than a failure.
    """
    result = subprocess.run(
        ["adb", "shell", "pidof", PACKAGE],
        capture_output=True,
        text=True,
    )
    return result.stdout.strip()


def launch():
    adb("shell", "am", "start", "-W", "-n", ACTIVITY)
    time.sleep(2)
    for _ in range(4):
        if not dismiss_system_dialog(dump()):
            return
        adb("shell", "am", "start", "-W", "-n", ACTIVITY)
        time.sleep(1)


def reminder_clock():
    """The device's clock a couple of minutes ahead, on a five-minute step.

    The clock dial names every five-minute step, so a time on one of those steps
    can be chosen by name instead of by position.
    """
    raw = adb("shell", "date", "+%H:%M").strip()
    hour, minute = raw.split(":")
    total = (int(hour) * 60 + int(minute) + 2 + 4) // 5 * 5
    total %= 24 * 60
    return total // 60, total % 60


def wait_for_notification(timeout=300):
    """Poll the notification shade until ReiFold posts something."""
    waited = 0
    while waited < timeout:
        if PACKAGE in adb("shell", "dumpsys", "notification", "--noredact"):
            return True
        time.sleep(10)
        waited += 10
    return False


def set_reminder_time(hour, minute):
    """Choose the time on the clock dial.

    The dialog opens on the hour ring, where each hour is a named control.
    Choosing an hour moves the dial to the minute ring, where every five-minute
    step is named too, so no position has to be guessed.
    """
    for description in (f"{hour} hours", f"{minute} minutes"):
        tree = dump_settled()
        node = find_desc(tree, description)
        if node is None or centre(node) is None:
            capture_failure(f"the {description} on the dial")
            raise SystemExit(f"the time picker has no {description!r} control")
        tap_node(node)
        time.sleep(0.6)
    tap_text("Set")


def main():
    adb("install", "-r", sys.argv[1])
    adb("shell", "pm", "clear", PACKAGE)
    # A starved emulator can raise a launcher "isn't responding" dialog over the
    # app, which swallows every tap behind it. Keep error dialogs off the screen.
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
    # The reminder's time picker follows the device clock setting, and the
    # walkthrough types the hour and minute, so the whole run keeps a 24 hour clock.
    adb("shell", "settings", "put", "system", "time_12_24", "24")
    launch()

    if not resumed_activity().startswith(PACKAGE):
        raise SystemExit(f"ReiFold is not resumed: {resumed_activity()!r}")
    print("ok: the app launched")

    expect("Nothing is overdue", "Home overdue module")
    expect("On this device", "workspace context")
    screenshot("01-home")

    for index, (label, proof) in enumerate(DESTINATIONS, start=2):
        tap_navigation(label)
        expect(proof, label)
        screenshot(f"0{index}-{label.lower().replace(' ', '-')}")

    tap_text("AMOLED")
    if not checked("AMOLED"):
        raise SystemExit("the AMOLED theme was not selected")
    print("ok: AMOLED theme selected")
    screenshot("05b-you-amoled")

    tap_text("Dark")
    if not checked("Charcoal surfaces"):
        raise SystemExit("the dark theme was not selected")
    print("ok: dark theme selected")

    tap_text("Moss")
    if not checked("Moss"):
        raise SystemExit("the accent was not selected")
    print("ok: accent selected")

    tap_text("Compact")
    if not checked("Compact"):
        raise SystemExit("the density was not selected")
    print("ok: density selected")
    screenshot("06-you-dark-moss")

    adb("shell", "am", "force-stop", PACKAGE)
    time.sleep(1)
    launch()
    tap_navigation("You")

    if not checked("Charcoal surfaces"):
        raise SystemExit("the theme did not survive a restart")
    if not checked("Moss"):
        raise SystemExit("the accent did not survive a restart")
    if not checked("Compact"):
        raise SystemExit("the density did not survive a restart")
    print("ok: theme, accent and density survived a restart")
    screenshot("07-relaunch-dark-moss")

    # A rotated window keeps the person on the destination they were reading and
    # moves the destinations into the rail, because a landscape phone is wide
    # enough for one.
    tap_navigation("Work")
    expect("No projects yet", "Work before rotating")
    adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
    adb("shell", "settings", "put", "system", "user_rotation", "1")
    time.sleep(2)
    # A starved emulator can still be drawing the rotation when the first dump
    # lands, so the rail is looked for over a few reads.
    rail = []
    for _ in range(6):
        rail = rail_labels(dump_settled())
        if rail:
            break
        time.sleep(1)
    if not rail:
        capture_failure("the landscape window")
        raise SystemExit("the landscape window did not show the navigation rail")
    expect("No projects yet", "Work after rotating")
    screenshot("07g-work-landscape")
    adb("shell", "settings", "put", "system", "user_rotation", "0")
    time.sleep(2)
    expect("No projects yet", "Work after rotating back")
    adb("shell", "settings", "put", "system", "accelerometer_rotation", "1")
    time.sleep(0.5)
    print("ok: a rotated window keeps the destination and its content", flush=True)

    adb("shell", "settings", "put", "system", "font_scale", "2.0")
    time.sleep(1)
    adb("shell", "am", "force-stop", PACKAGE)
    time.sleep(1)
    launch()
    tap_navigation("Home")
    expect("Nothing is overdue", "Home at twice the text size")
    screenshot("07b-home-large-text")
    tap_navigation("Work")
    reveal("No projects yet")
    expect("No projects yet", "Work at twice the text size")
    screenshot("07c-work-large-text")
    tap_navigation("My Tasks")
    reveal("No tasks yet")
    expect("No tasks yet", "My Tasks at twice the text size")
    screenshot("07d-my-tasks-large-text")
    tap_navigation("Inbox")
    reveal("No activity yet")
    expect("No activity yet", "Inbox at twice the text size")
    screenshot("07e-inbox-large-text")
    tap_navigation("You")
    expect("PROFILE", "You at twice the text size")
    screenshot("07f-you-large-text")
    adb("shell", "settings", "put", "system", "font_scale", "1.0")
    time.sleep(1)
    adb("shell", "am", "force-stop", PACKAGE)
    time.sleep(1)
    launch()
    print("ok: the app runs at twice the text size")

    tap_navigation("Work")
    expect("No projects yet", "Work after restart")

    enter_name("New project", "Create", "Launch")
    expect("Launch", "the created project")
    expect("No tasks", "the project's task count")
    screenshot("08-work-new-project")

    enter_name("New folder", "Create", "This quarter")
    expect("This quarter", "the new folder")
    expect("0 projects", "the empty folder's count")
    screenshot("08b-work-folder")

    project_actions("Launch")
    tap_text("Edit project")
    expect("Folder", "the project's folder field")
    if not tap_chip("This quarter"):
        capture_failure("the folder chip")
        raise SystemExit("the project dialog has no folder chip")
    tap_text("Save")
    expect("1 project", "the project inside its folder")
    screenshot("08c-work-folder-grouped")

    open_project("Launch", "the project's screen")
    expect("No tasks yet", "the project's empty task list")
    add_task("Write the brief", due_today=True)
    expect("Write the brief", "the added task")
    expect("Backlog", "the task's status")
    expect("Due", "the task's due date")
    screenshot("09-project-task")
    check_controls("the project screen", minimum=1)

    tap_text("Filter")
    expect("Filter tasks", "the filter sheet")
    expect("PRIORITY", "the filter's priority group")
    screenshot("10-filter-sheet")

    tap_text("Urgent")
    tap_text("Apply")
    expect("No tasks match this filter", "the filter hid the task")
    expect("0 of 1", "the filtered count")
    screenshot("11-filter-empty")

    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    open_project("Launch", "the project again")
    expect("No tasks match this filter", "the project kept its filter")
    expect("Filter (1)", "the filter control reporting one condition")

    tap_text("Clear filter")
    expect("Write the brief", "clearing the filter brought the task back")

    tap_text("Board")
    expect("BACKLOG", "the board's status column")
    expect("Write the brief", "the task on the board")
    screenshot("12-project-board")

    tap_desc("View options")
    expect("View options", "the view options sheet")
    screenshot("12c-view-options")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(0.5)

    tap_desc("Move Write the brief")
    expect("Move task", "the move sheet")
    screenshot("12d-move-sheet")
    # The move writes the task's status and its place in the column, so the list
    # is read afterwards to prove the change reached every view, then the task is
    # put back where the rest of the walkthrough expects it.
    tap_text("In progress")
    time.sleep(1)
    tap_text("List")
    expect("In progress", "the task's status after the board move")
    tap_text("Board")
    time.sleep(1)
    tap_desc("Move Write the brief")
    expect("Move task", "the move sheet after the move")
    tap_text("Backlog")
    time.sleep(1)
    tap_text("List")
    expect("Backlog", "the task moved back")
    tap_text("Board")
    time.sleep(1)

    tap_desc("Add a task to Backlog")
    expect("Title", "the board column's capture dialog")
    screenshot("12b-board-column-capture")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(0.5)

    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    open_project("Launch", "the project still on the board")
    expect("BACKLOG", "the board kept the project's layout")
    tap_text("List")
    expect("Backlog", "the list layout")

    # Android can take the process away while a person is typing. The sheet they
    # were in and the words they had entered have to come back together, and the
    # process really has to go, because a resume would prove nothing.
    tap_desc("View options")
    expect("View options", "the view options sheet before a process death")
    tap_text("New view")
    expect("Name the new view", "the new view dialog")
    tree = dump_settled()
    fields = [node for node in tree.iter("node") if node.get("class") == "android.widget.EditText"]
    point = centre(fields[0]) if fields else None
    if point is None:
        capture_failure("the new view dialog")
        raise SystemExit("the new view dialog has no text field")
    adb("shell", "input", "tap", str(point[0]), str(point[1]))
    time.sleep(0.5)
    adb("shell", "input", "text", "Draft%sview")
    time.sleep(0.5)

    before = process_id()
    if not before:
        capture_failure("the app before the process death")
        raise SystemExit("the app was not running before the process death")
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    time.sleep(2)
    for _ in range(3):
        adb("shell", "am", "kill", PACKAGE)
        time.sleep(1)
        if not process_id():
            break
    if process_id():
        capture_failure("the process that would not die")
        raise SystemExit("could not take the app's process away for this check")
    launch()
    if process_id() == before:
        capture_failure("the process after the relaunch")
        raise SystemExit("the app came back in the same process, so nothing was restored")
    expect("Draft view", "the typed view name after the process died", attempts=5)
    screenshot("12e-restored-view-dialog")
    # The restore can leave the dialog, the keyboard and the sheet open in any
    # order, so back out until a destination is readable again.
    for _ in range(5):
        if find(dump_settled(), "My Tasks") is not None:
            break
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)
    print("ok: a typed view name came back after the process died", flush=True)

    tap_navigation("My Tasks")
    expect("Write the brief", "the task in My Tasks")
    expect("Launch", "the task's project in My Tasks")
    screenshot("13-my-tasks-task")

    tap_text("Search tasks")
    adb("shell", "input", "text", "Write")
    time.sleep(0.8)
    expect("Write the brief", "the search found the task")
    screenshot("13b-my-tasks-search")
    # Back hides the keyboard but keeps the words, so the search is still on.
    # Clear it the way a person would before reading a filter's empty state.
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(0.5)
    tap_desc("Clear search")
    expect("Write the brief", "clearing the search brought the task back")
    expect("Filter", "the filter control after the search")
    time.sleep(0.5)

    tap_text("Filter")
    expect("PRIORITY", "the filter sheet")
    tap_text("No due date")
    tap_text("Apply")
    expect("No tasks match this filter", "the filter emptied the list")
    screenshot("13c-my-tasks-filtered")
    tap_text("Clear filter")
    expect("Write the brief", "the cleared filter brought the task back")

    tap_desc("View options")
    expect("SAVED VIEWS", "the view options sheet")
    tap_text("New view")
    expect("Name the new view", "the new view dialog")
    tree = dump_settled()
    fields = [node for node in tree.iter("node") if node.get("class") == "android.widget.EditText"]
    if not fields:
        raise SystemExit("the view dialog has no name field")
    tap_node(fields[0])
    time.sleep(0.5)
    adb("shell", "input", "text", "Sprint")
    time.sleep(0.5)
    if keyboard_shown():
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(0.5)
    tap_text("Save")
    # The module heading draws the saved name in capitals, like every other
    # heading on the screen.
    expect("SPRINT", "the new view became the list's view")
    screenshot("13d-my-tasks-view")

    tap_navigation("Home")
    expect("Write the brief", "the task due today on Home")
    expect("Launch", "the task's project on Home")
    expect("MY DAY", "the day's own module on Home")
    expect("COMING WEEK", "the week after today on Home")
    expect("PROJECTS", "the project summary on Home")
    expect("0 of 1 done", "the project's progress on Home")
    screenshot("14-home-today")

    tap_desc("New task")
    expect("New task", "the capture dialog")
    screenshot("14b-quick-capture")
    tap_text("Cancel")
    expect("Write the brief", "Home after closing capture")

    adb(
        "shell", "am", "start", "-W",
        "-a", "android.intent.action.SEND",
        "-t", "text/plain",
        "-n", ACTIVITY,
        "--es", "android.intent.extra.TEXT", "Shared-brief",
    )
    time.sleep(1.5)
    expect("Shared-brief", "the text shared from another app")
    screenshot("14c-shared-capture")
    tap_text("Cancel")
    expect("Write the brief", "Home after closing the shared capture")

    open_task("Write the brief", "the task's own screen")
    expect("Launch", "the task's project on its screen")
    expect("Backlog", "the task's status on its screen")
    expect_revealed("Archive task", "the task's archive action")
    scroll_to_top()
    screenshot("15-task-detail")
    check_controls("the task screen", minimum=1)

    reveal("Start date")
    tap_text("Start date")
    expect("Set", "the start date picker")
    tap_text("Set")
    time.sleep(0.5)
    screenshot("15b-task-start-date")

    # The gate says a new install receives a reminder, so one is set for the next
    # minute and the app is left in the background until the system posts it.
    # The emulator's default 12-hour picker asks for an hour and a half of the
    # day; the walkthrough enters a 24-hour clock, so the setting is switched for
    # the time picker and put back once it closes.
    adb("shell", "settings", "put", "system", "time_12_24", "24")
    reveal("Reminder")
    tap_text("Reminder")
    time.sleep(1.5)
    for _ in range(3):
        allow = find(dump_settled(), "Allow")
        if allow is None:
            break
        tap_node(allow)
        time.sleep(1.5)
    expect("Set", "the reminder date picker")
    tap_text("Set")
    expect("Set a time", "the reminder time picker")
    remind_hour, remind_minute = reminder_clock()
    set_reminder_time(remind_hour, remind_minute)
    adb("shell", "settings", "put", "system", "time_12_24", "12")
    time.sleep(1)
    screenshot("15c-reminder-set")
    # The row draws the device locale's short time, which is a 12-hour clock
    # here, while the reminder itself is kept at the minute that was entered.
    # Some Android builds put a narrow no-break space before AM or PM, so the
    # two non-breaking space variants are read as an ordinary space.
    half_day = "AM" if remind_hour < 12 else "PM"
    shown_hour = remind_hour % 12 or 12
    shown_time = f"{shown_hour}:{remind_minute:02d} {half_day}"
    rows = [
        text_of(node).replace("\u202f", " ").replace("\u00a0", " ")
        for node in dump_settled().iter("node")
    ]
    if not any(shown_time in row for row in rows):
        capture_failure("the reminder row")
        raise SystemExit("the reminder was not kept on the task")
    print(f"ok: a reminder was set for {remind_hour:02d}:{remind_minute:02d}", flush=True)

    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    if not wait_for_notification():
        capture_failure("the reminder notification")
        raise SystemExit("the reminder did not arrive")
    print(f"ok: the reminder arrived as a notification", flush=True)
    adb("shell", "cmd", "statusbar", "expand-notifications")
    time.sleep(1)
    screenshot("15d-reminder-notification")
    adb("shell", "cmd", "statusbar", "collapse")
    time.sleep(0.5)
    launch()
    time.sleep(1.5)
    if find(dump_settled(), "DETAILS") is None:
        open_task("Write the brief", "the task after the reminder arrived")

    tap_text("Archive task")
    tap_text("Archive")
    expect_revealed("Restore task", "the archived task's restore action")
    screenshot("16-task-archived")

    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    expect("Nothing needs your attention", "the archived task left Home")

    tap_navigation("Work")
    expect_revealed("ARCHIVED", "the project's archived module")
    expect_revealed("Write the brief", "the archived task in its project")
    screenshot("17-project-archived")

    open_task("Write the brief", "the archived task's own screen")
    expect_revealed("Restore task", "the archived task's restore action")
    tap_text("Restore task")
    expect_revealed("Archive task", "the restored task's archive action")

    tap_text("Delete")
    expect("Move this task to the trash?", "the delete confirmation")
    screenshot("18b-task-delete")
    tap_text("Move to trash")
    time.sleep(1)
    expect_revealed("TRASH", "the project's trash module")
    expect_revealed("Write the brief", "the task waiting in the trash")
    screenshot("18c-project-trash")
    tap_text("Restore task")
    time.sleep(1)
    scroll_to_top()
    expect("Backlog", "the restored task back in the project")
    screenshot("18-project-restored")

    # The snapshot is taken while the task is open and its project active, so the
    # restore at the end can show the file's state rather than the screen it left.
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    tap_navigation("You")
    tap_text("Back up")
    time.sleep(1.5)
    screenshot("18d-save-picker")
    save_backup()
    expect_revealed("Backup saved.", "the backup written through the system picker")
    backups = backup_files()
    if not backups:
        raise SystemExit("the backup file is not in Downloads")
    print(f"ok: the backup file is on the device: {backups[-1]}", flush=True)
    screenshot("18e-backup-saved")

    tap_navigation("Home")
    expect("Write the brief", "the task still open on Home")
    open_task("Write the brief", "the task screen again")
    tap_text("Backlog")
    tap_text("Done")
    expect("Done", "the task completed from its screen")
    screenshot("19-task-done")

    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    expect("Nothing needs your attention", "the completed task left Home")
    expect("1 of 1 done", "the project's progress after the task finished")

    tap_navigation("Work")
    leave_project()
    expect("1 task", "the project's task count")
    tree = dump_settled()
    if not any("of 1 done" in (node.get("content-desc") or "") for node in tree.iter("node")):
        capture_failure("the project progress")
        raise SystemExit("the project did not report how far it has got")
    print("ok: the project reports its progress", flush=True)
    screenshot("20-work-task-count")

    # A folder is a grouping, not a container: taking it away leaves the project
    # where it was.
    tap_desc("Actions for This quarter")
    tap_text("Delete folder")
    expect("Delete this folder?", "the folder's confirmation")
    tap_text("Delete folder")
    time.sleep(1)
    expect("Launch", "the project after its folder was deleted")
    if find(dump_settled(), "This quarter") is not None:
        capture_failure("the deleted folder")
        raise SystemExit("the deleted folder is still in the directory")
    print("ok: deleting a folder left its project in the directory", flush=True)
    screenshot("20b-work-folder-deleted")

    project_actions("Launch")
    tap_text("Archive project")
    expect("No projects yet", "archived project left the active list")
    expect_revealed("Launch", "the archived project")
    screenshot("21-work-archived")

    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    expect("Nothing is overdue", "back returns to Home")

    tap_navigation("Inbox")
    expect("Write the brief", "the task in the activity list")
    expect("Launch", "the project in the activity list")
    expect_revealed("Archived", "the archive in the activity list")
    expect_revealed("Completed", "the completion in the activity list")
    expect_revealed("Restored", "the restore in the activity list")
    expect_revealed("Reminder set", "the reminder in the activity list")
    screenshot("22-inbox")

    # The Phase 1 gate asks for a backup restored on a clean install, so the app is
    # wiped, its empty state is read, and only then is the file applied. The snapshot
    # was taken with the task open, so a task that comes back open is the file's
    # state and not the state the device was in before the wipe.
    adb("shell", "pm", "clear", PACKAGE)
    launch()
    tap_navigation("Work")
    expect("No projects yet", "the clean install starts empty")
    tap_navigation("You")
    restore_backup()
    screenshot("23b-restore-confirm")
    tap_text("Replace and restore")
    expect_revealed(
        "Restored. Everything from the file is now on this device.",
        "the backup applied",
    )
    screenshot("23c-restored")

    tap_navigation("Home")
    expect("Write the brief", "the task from the file, open again")
    tap_navigation("Work")
    expect("Launch", "the project from the file")
    expect("1 task", "the restored project's task count")
    screenshot("23d-restored-project")

    # The project's own facts are edited from its directory row, and the marker and
    # star change what the row shows without changing a single task.
    project_actions("Launch")
    tap_text("Edit project")
    expect("Description", "the project edit dialog")
    tap_text("Moss")
    reveal("Starred")
    tap_desc("Star project")
    screenshot("23e-project-edit")
    tap_text("Save")
    expect("Starred", "the starred project in the directory")
    print("ok: the project's description, marker and star were saved", flush=True)

    # Each project keeps its own columns in its own order, and a status keeps the
    # category that decides completion when its label changes.
    project_actions("Launch")
    tap_text("Statuses")
    expect("Each project works its tasks through its own columns", "the project's statuses")
    screenshot("23f-status-list")
    enter_name("Add status", "Add", "Waiting")
    expect("Waiting", "the added status")
    tap_text("Waiting")
    expect("Not started", "the category of an existing status")
    screenshot("23g-status-edit")
    tap_text("Cancel")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    expect("Launch", "the project directory after the statuses dialog")
    print("ok: the project's statuses were added and read", flush=True)

    # An expanded window moves the destinations into a rail and keeps the list
    # while a task is open, so the task sits beside it instead of over it. A
    # medium window has the rail but not the room for two panes, so the task
    # still opens over the list.
    adb("shell", "wm", "size", "2400x2560")
    time.sleep(1.5)
    tree = dump_settled()
    if not rail_labels(tree):
        capture_failure("the navigation rail")
        raise SystemExit("the expanded window did not show the navigation rail")
    print("ok: the expanded window shows its destinations in a rail", flush=True)
    screenshot("24-expanded-list")

    tap_rail("Work")
    expect("Launch", "the project at an expanded width")
    open_project("Launch", "the project list at an expanded width")
    open_task("Write the brief", "the task beside its list")
    tree = dump_settled()
    if find(tree, "Add task") is None:
        capture_failure("the list beside the task")
        raise SystemExit("the expanded window replaced the list instead of keeping it")
    print("ok: the task opens beside the list at an expanded width", flush=True)
    screenshot("24b-expanded-task-pane")

    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    if find(dump_settled(), "DETAILS") is not None:
        capture_failure("the supporting pane closed")
        raise SystemExit("back did not close the supporting pane")
    print("ok: back closes the supporting pane and keeps the list", flush=True)

    adb("shell", "wm", "size", "1600x2560")
    time.sleep(1.5)
    tree = dump_settled()
    if not rail_labels(tree):
        capture_failure("the navigation rail at a medium width")
        raise SystemExit("the medium window did not show the navigation rail")
    open_task("Write the brief", "the task at a medium width")
    if find(dump_settled(), "Add task") is not None:
        capture_failure("the medium width layout")
        raise SystemExit("the medium window split instead of opening the task over the list")
    print("ok: the medium window keeps the rail and opens the task over the list", flush=True)
    screenshot("25-medium-task")

    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    adb("shell", "wm", "size", "reset")
    time.sleep(1.5)

    # A screen reader should hear what every control does. Each destination with
    # real content is opened and its clickable controls are read; one whose text
    # and description are both empty would read as nothing at all. The
    # navigation bar does not count as the destination's own content, and Inbox
    # records activity without offering a control on any row, so it has none.
    for label in ("Home", "Work", "My Tasks", "Inbox", "You"):
        tap_navigation(label)
        time.sleep(0.4)
        check_controls(label, minimum=0 if label == "Inbox" else 1)
    print("ok: every destination names its controls and reads its own in order", flush=True)

    # The narrowest phone the product supports is 360 dp wide. Each destination is
    # opened at that width and archived, so a control that sits off the right edge
    # is visible in the run rather than only in a review.
    adb("shell", "wm", "size", "945x2100")
    time.sleep(1.5)
    tap_navigation("Home")
    expect("Nothing is overdue", "Home at 360 dp")
    screenshot("25b-narrow-home")
    tap_navigation("My Tasks")
    # The list keeps whichever grouping was last chosen, so the heading under the
    # title is a group name and not the list's own. The subtitle and a drawn task
    # prove the destination opened at this width without depending on that choice.
    expect("Every task you have, across all projects.", "My Tasks at 360 dp")
    expect("Write the brief", "the task at 360 dp")
    screenshot("25c-narrow-my-tasks")
    tap_navigation("You")
    # The screen keeps the place it was left at, and the backup report was read at
    # its bottom, so it is read from its first section instead.
    scroll_to_top()
    expect("PROFILE", "You at 360 dp")
    screenshot("25d-narrow-you")
    adb("shell", "wm", "size", "reset")
    time.sleep(1.5)

    tap_navigation("You")
    scroll_to_top()
    expect("PROFILE", "the You screen's profile section")
    expect("Personal", "the workspace name in the profile")
    reveal("One task, every view")
    expect("One task, every view", "the help list")
    reveal("ABOUT")
    expect("ABOUT", "the You screen's about section")
    screenshot("26-you-about")

    tap_navigation("Home")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    if resumed_activity().startswith(PACKAGE):
        raise SystemExit("back did not leave the app from Home")
    print("ok: back returns Home, then leaves the app")

    print("PASS: shell, project, task, filter, activity and backup checks")


if __name__ == "__main__":
    main()
