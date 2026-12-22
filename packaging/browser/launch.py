#!/usr/bin/env python3
"""Cross-platform launcher for isolated FreeCol/noVNC browser sessions."""
import argparse
import csv
import hashlib
import io
import json
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request
import webbrowser

ROOT = Path(__file__).resolve().parents[2]
RUNTIME = Path(__file__).resolve().parent
LABEL = "org.freecol.browser.project"
APP_LABEL = "org.freecol.browser.application"
DEFAULT_PORTS = {"editor": 6080, "game": 6081}


class LaunchError(Exception):
    pass


def project_id(root):
    return hashlib.sha256(str(root.resolve()).encode()).hexdigest()[:10]


def container_name(app, root=ROOT):
    return "freecol-{}-browser-{}".format(app, project_id(root))


def image_name():
    digest = hashlib.sha256()
    for name in ("Dockerfile", "start-session.sh", "index.html", "wait-for-app.py"):
        digest.update((RUNTIME / name).read_bytes().replace(b"\r\n", b"\n"))
    return "freecol-browser:" + digest.hexdigest()[:12]


def docker(*args, capture=True, timeout=30, check=True):
    try:
        result = subprocess.run(["docker", *args], text=True,
                                stdout=subprocess.PIPE if capture else None,
                                stderr=subprocess.PIPE if capture else None, timeout=timeout)
    except (OSError, subprocess.TimeoutExpired) as exc:
        raise LaunchError("Could not run Docker: {}. Start Docker Desktop (Linux containers) or Docker Engine.".format(exc)) from exc
    if check and result.returncode:
        raise LaunchError((result.stderr or "Docker command failed: " + " ".join(args)).strip())
    return result


def inspect_session(name, app, root=ROOT):
    result = docker("container", "inspect", name, check=False)
    if result.returncode:
        return None
    info = json.loads(result.stdout)[0]
    labels = info.get("Config", {}).get("Labels") or {}
    if labels.get(LABEL) != project_id(root) or labels.get(APP_LABEL) != app:
        raise LaunchError("Container {} is not owned by this project; it will not be changed.".format(name))
    return info


def published_port(info):
    bindings = info.get("NetworkSettings", {}).get("Ports", {}).get("6080/tcp") or []
    for binding in bindings:
        if binding.get("HostIp") == "127.0.0.1":
            return int(binding["HostPort"])
    raise LaunchError("Existing session has no localhost browser port. Stop and start it again.")


def mount(source, target):
    # Docker's --mount syntax is CSV; preserve spaces, commas and Windows drive paths.
    result = io.StringIO()
    csv.writer(result, lineterminator="").writerow(["type=bind", "source=" + str(source), "target=" + target])
    return result.getvalue()


def run_arguments(app, port, size, state, image, app_args, root=ROOT):
    uid = os.getuid() if hasattr(os, "getuid") else 10001
    gid = os.getgid() if hasattr(os, "getgid") else 10001
    return ["run", "--detach", "--name", container_name(app, root),
            "--label", LABEL + "=" + project_id(root), "--label", APP_LABEL + "=" + app,
            "--publish", "127.0.0.1:{}:6080".format(port), "--shm-size", "256m",
            "--user", "{}:{}".format(uid, gid), "--workdir", "/workspace",
            "--env", "HOME=/home/freecol", "--env", "FREECOL_BROWSER_SIZE=" + size,
            "--mount", mount(root, "/workspace"), "--mount", mount(state, "/home/freecol"),
            image, app, *app_args]


def check_port(port):
    try:
        with socket.socket() as sock:
            sock.bind(("127.0.0.1", port))
    except OSError as exc:
        raise LaunchError("Port {} is already in use. Choose another with --port NUMBER.".format(port)) from exc


def wait_for_http(name, app, port, timeout=125):
    deadline = time.monotonic() + timeout
    base = "http://127.0.0.1:{}".format(port)
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    while time.monotonic() < deadline:
        info = inspect_session(name, app)
        if not info or not info["State"]["Running"]:
            logs = docker("logs", "--tail", "50", name, check=False)
            raise LaunchError("Browser session exited during startup.\n" + logs.stdout + logs.stderr)
        try:
            with opener.open(base + "/session.json", timeout=2) as response:
                session = json.load(response)
            if session.get("state") == "ready" and session.get("app") == app:
                with opener.open(base + "/vnc.html", timeout=2) as response:
                    if response.status == 200 and b"noVNC" in response.read(65536):
                        return
        except (OSError, urllib.error.URLError, ValueError):
            pass
        time.sleep(.5)
    raise LaunchError("Session started but its browser page is not ready. Inspect it with docker logs " + name)


def parser():
    result = argparse.ArgumentParser(description="Run the Heraldry Editor or FreeCol in a local browser through Docker/noVNC.")
    result.add_argument("app", choices=DEFAULT_PORTS)
    result.add_argument("--port", type=int, help="HTTP port (editor: 6080, game: 6081)")
    result.add_argument("--size", default="1600x1000", help="Virtual desktop size, default 1600x1000")
    result.add_argument("--state-dir", type=Path, help="Persistent browser user-data directory")
    result.add_argument("--no-browser", action="store_true", help="Print the URL without opening a browser")
    actions = result.add_mutually_exclusive_group()
    actions.add_argument("--stop", action="store_true", help="Stop this project's session; retain saved files")
    actions.add_argument("--status", action="store_true", help="Show session state")
    actions.add_argument("--check", action="store_true", help="Check prerequisites without starting a session")
    result.add_argument("--rebuild", action="store_true", help="Rebuild the runtime image before starting")
    return result


def main(argv=None):
    raw = list(sys.argv[1:] if argv is None else argv)
    if "--" in raw:
        split = raw.index("--")
        args = parser().parse_args(raw[:split])
        app_args = raw[split + 1:]
    else:
        args, app_args = parser().parse_known_args(raw)
    port = args.port if args.port is not None else DEFAULT_PORTS[args.app]
    if not 1024 <= port <= 65535:
        raise LaunchError("Choose a browser port between 1024 and 65535.")
    match = re.fullmatch(r"(\d{3,4})x(\d{3,4})", args.size)
    if not match or not (900 <= int(match[1]) <= 3840 and 600 <= int(match[2]) <= 2160):
        raise LaunchError("Desktop size must be between 900x600 and 3840x2160.")
    if shutil.which("docker") is None:
        raise LaunchError("Docker is missing. Install Docker Desktop (Windows) or Docker Engine (Linux).")
    try:
        engine = docker("info", "--format", "{{.OSType}}", timeout=25).stdout.strip()
    except LaunchError as exc:
        raise LaunchError("Docker is not ready. Start Docker Desktop (Linux containers) or Docker Engine.\n" + str(exc)) from exc
    if engine != "linux":
        raise LaunchError("Docker must use Linux containers.")
    name = container_name(args.app)
    info = inspect_session(name, args.app)
    if args.stop:
        if info:
            if info["State"]["Running"]:
                docker("stop", "--time", "15", name)
            docker("rm", name)
        print("Stopped {} browser session; saved files retained.".format(args.app))
        return 0
    if args.status:
        print("{}: {}".format(name, info["State"]["Status"] if info else "not started"))
        if info and info["State"]["Running"]:
            print("http://127.0.0.1:{}/".format(published_port(info)))
        return 0
    if not (ROOT / "jar/FreeCol.jar").is_file() or not (ROOT / "data/base").is_dir():
        raise LaunchError("jar/FreeCol.jar or data/base is missing. Build FreeCol first.")
    if args.check:
        if info and info["State"]["Running"]:
            port = published_port(info)
        else:
            check_port(port)
        print("Ready: Docker Linux engine, FreeCol.jar, data/base; {} browser port {}.".format(args.app, port))
        return 0
    if info and info["State"]["Running"]:
        size_supplied = any(arg == "--size" or arg.startswith("--size=") for arg in raw)
        current_env = dict(item.split("=", 1) for item in info.get("Config", {}).get("Env", []) if "=" in item)
        changed_port = args.port is not None and args.port != published_port(info)
        changed_size = size_supplied and args.size != current_env.get("FREECOL_BROWSER_SIZE")
        if args.rebuild or app_args or args.state_dir is not None or changed_port or changed_size:
            raise LaunchError("Session already running. Stop it with --stop before changing its launch options.")
        port = published_port(info)
        print("Reusing the running session.")
    else:
        check_port(port)
        image = image_name()
        if args.rebuild or docker("image", "inspect", image, check=False).returncode:
            print("Building the browser runtime (first run downloads Java, X11 and noVNC)...", flush=True)
            docker("build", "--tag", image, str(RUNTIME), capture=False, timeout=None)
        state = (args.state_dir or ROOT / ".freecol-browser" / args.app).resolve()
        state.mkdir(parents=True, exist_ok=True)
        if info:
            docker("rm", name)
        docker(*run_arguments(args.app, port, args.size, state, image, app_args))
    wait_for_http(name, args.app, port)
    address = "http://127.0.0.1:{}/vnc.html?autoconnect=1&resize=scale&reconnect=1&reconnect_delay=1000".format(port)
    print("{}: {}".format("Heraldry Editor" if args.app == "editor" else "FreeCol", address))
    print("The session keeps running when this terminal or browser tab closes. Use --stop to stop it.")
    if not args.no_browser:
        webbrowser.open(address)
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (LaunchError, OSError, ValueError, json.JSONDecodeError) as error:
        print("Browser launcher: " + str(error), file=sys.stderr)
        sys.exit(1)
    except KeyboardInterrupt:
        print("Launcher interrupted; any running session is kept. Use --status or --stop.", file=sys.stderr)
        sys.exit(130)
