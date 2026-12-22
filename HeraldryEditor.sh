#!/bin/sh
set -eu
cd "$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
HERALDRY_JAVA=java
if [ -n "${JAVA_HOME:-}" ]; then HERALDRY_JAVA="$JAVA_HOME/bin/java"; fi
exec "$HERALDRY_JAVA" -cp 'jar/FreeCol.jar:jar/*' net.sf.freecol.tools.HeraldryEditor --data-dir data "$@"
