#!/bin/bash
set -Eeuo pipefail

APP=${1:-editor}
shift || true
SIZE=${FREECOL_BROWSER_SIZE:-1600x1000}
if [[ ! "$SIZE" =~ ^([0-9]{3,4})x([0-9]{3,4})$ ]]; then
    echo "Invalid desktop size: $SIZE (expected e.g. 1600x1000)" >&2
    exit 2
fi
if [[ "$APP" != editor && "$APP" != game ]]; then
    echo "Unknown browser application: $APP" >&2
    exit 2
fi
if [[ ! -f /workspace/jar/FreeCol.jar || ! -d /workspace/data/base ]]; then
    echo "Mount the FreeCol project at /workspace, including jar/FreeCol.jar and data/base." >&2
    exit 2
fi

export DISPLAY=:99 HOME=/home/freecol
export XDG_RUNTIME_DIR="/tmp/freecol-runtime-$(id -u)"
export XDG_CONFIG_HOME="$HOME/.config" XDG_DATA_HOME="$HOME/.local/share" XDG_CACHE_HOME="$HOME/.cache"
mkdir -p "$HOME" "$XDG_RUNTIME_DIR" "$XDG_CONFIG_HOME" "$XDG_DATA_HOME" "$XDG_CACHE_HOME"
chmod 700 "$XDG_RUNTIME_DIR"
PIDS=()
cleanup() {
    trap - EXIT INT TERM
    for pid in "${PIDS[@]}"; do kill "$pid" 2>/dev/null || true; done
    wait 2>/dev/null || true
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

Xvfb "$DISPLAY" -screen 0 "${SIZE}x24" -ac -nolisten tcp -noreset &
PIDS+=("$!")
for attempt in {1..100}; do
    if xdpyinfo -display "$DISPLAY" >/dev/null 2>&1; then break; fi
    if ! kill -0 "${PIDS[0]}" 2>/dev/null; then echo "Virtual display failed to start." >&2; exit 1; fi
    sleep .1
done
xdpyinfo -display "$DISPLAY" >/dev/null
openbox --sm-disable &
PIDS+=("$!")
xsetroot -solid '#302014'
x11vnc -display "$DISPLAY" -localhost -rfbport 5900 -forever -shared -nopw \
    -noxdamage -repeat -wait 10 -defer 10 -quiet &
PIDS+=("$!")
WEBROOT=$(mktemp -d /tmp/freecol-web.XXXXXX)
ln -s /usr/share/novnc/* "$WEBROOT/"
websockify --web="$WEBROOT" 0.0.0.0:6080 127.0.0.1:5900 &
PIDS+=("$!")

JAVA_ARGS=(-Duser.home="$HOME" -Djava.awt.headless=false -Dsun.java2d.opengl=false -Dsun.java2d.xrender=false)
if [[ "$APP" == editor ]]; then
    JAVA_ARGS+=(-Xmx1G)
    MAIN=(net.sf.freecol.tools.HeraldryEditor --data-dir /workspace/data)
else
    JAVA_ARGS+=(-Xmx2G)
    MAIN=(net.sf.freecol.FreeCol --freecol-data /workspace/data --windowed --no-sound)
fi
echo "Starting FreeCol browser application: $APP on display $DISPLAY ($SIZE)"
java "${JAVA_ARGS[@]}" -cp '/workspace/jar/FreeCol.jar:/workspace/jar/*' "${MAIN[@]}" "$@" &
PIDS+=("$!")
JAVA_PID=${PIDS[-1]}
python3 /usr/local/lib/freecol-wait-for-app.py "$JAVA_PID" "$WEBROOT/session.json" "$APP"
for pid in "${PIDS[@]}"; do
    if ! kill -0 "$pid" 2>/dev/null; then echo "A required browser service exited during startup." >&2; exit 1; fi
done

# Stop the entire session if Java or any required display/network service exits.
set +e
wait -n "${PIDS[@]}"
RESULT=$?
set -e
exit "$RESULT"
