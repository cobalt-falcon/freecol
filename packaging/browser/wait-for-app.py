#!/usr/bin/env python3
"""Publish readiness only after the actual Java application has a visible window."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time


def query(*arguments):
    result = subprocess.run(arguments, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                            text=True, timeout=3)
    return result.stdout if result.returncode == 0 else ""


def visible_window(pid):
    clients = re.findall(r"0x[0-9a-fA-F]+", query("xprop", "-root", "_NET_CLIENT_LIST"))
    for window in clients:
        properties = query("xprop", "-id", window, "_NET_WM_PID", "WM_NAME")
        owner = re.search(r"_NET_WM_PID\([^)]*\)\s*=\s*(\d+)", properties)
        if not owner or int(owner[1]) != pid:
            continue
        geometry = query("xwininfo", "-id", window)
        width = re.search(r"Width:\s*(\d+)", geometry)
        height = re.search(r"Height:\s*(\d+)", geometry)
        if "Map State: IsViewable" in geometry and width and height and int(width[1]) >= 600 and int(height[1]) >= 400:
            title = re.search(r'WM_NAME\([^)]*\)\s*=\s*"(.*)"', properties)
            return {"window": window, "width": int(width[1]), "height": int(height[1]),
                    "title": title[1] if title else ""}
    return None


def main():
    pid, destination, app = int(sys.argv[1]), Path(sys.argv[2]), sys.argv[3]
    deadline = time.monotonic() + 120
    while time.monotonic() < deadline:
        try:
            os.kill(pid, 0)
            window = visible_window(pid)
        except ProcessLookupError:
            print("Java exited before displaying its application window.", file=sys.stderr)
            return 1
        except subprocess.TimeoutExpired:
            window = None
        if window:
            data = {"state": "ready", "app": app, "pid": pid, **window}
            temporary = destination.with_suffix(".tmp")
            temporary.write_text(json.dumps(data), encoding="utf-8")
            temporary.replace(destination)
            print("Browser application window ready: " + window["title"], flush=True)
            return 0
        time.sleep(.25)
    print("Java did not show an application window within 120 seconds.", file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
