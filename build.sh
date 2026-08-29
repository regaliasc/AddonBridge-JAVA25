#!/usr/bin/env bash
# Build AddonBridge.
#
#   ./build.sh             build the jar into build/libs
#   ./build.sh --deploy    build then copy the jar to the local dev server
#
# The PowerNukkitX jar is used as a compileOnly dependency. By default the one
# from the local dev server is used, otherwise export LINESIA_PNX_JAR.

set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
DEFAULT_PNX_JAR="/home/user/Bureau/Linesia/localhost/powernukkitx.jar"
DEFAULT_PLUGINS_DIR="/home/user/Bureau/Linesia/localhost/plugins"

log() { printf '\033[1;36m>\033[0m %s\n' "$*"; }
ok()  { printf '\033[1;32mv\033[0m %s\n' "$*"; }
err() { printf '\033[1;31mx\033[0m %s\n' "$*" >&2; }

cd "$PROJECT_DIR"

PNX_JAR="${LINESIA_PNX_JAR:-$DEFAULT_PNX_JAR}"
if [[ ! -f "$PNX_JAR" ]]; then
    err "PowerNukkitX jar not found: $PNX_JAR"
    err "  Export LINESIA_PNX_JAR=/path/to/powernukkitx.jar"
    exit 1
fi
export LINESIA_PNX_JAR="$PNX_JAR"
log "PowerNukkitX jar: $PNX_JAR"

VERSION="$(sed -n 's/^version *= *"\([^"]*\)".*/\1/p' build.gradle.kts | head -n1)"
JAR_NAME="AddonBridge-${VERSION}.jar"

log "gradle clean build"
./gradlew --quiet clean build

JAR_PATH="build/libs/$JAR_NAME"
[[ -f "$JAR_PATH" ]] || { err "jar missing: $JAR_PATH"; exit 1; }
ok "$JAR_PATH"

if [[ "${1:-}" == "--deploy" ]]; then
    PLUGINS_DIR="${LINESIA_PLUGINS_DIR:-$DEFAULT_PLUGINS_DIR}"
    [[ -d "$PLUGINS_DIR" ]] || { err "plugins folder not found: $PLUGINS_DIR"; exit 1; }
    cp "$JAR_PATH" "$PLUGINS_DIR/AddonBridge.jar"
    ok "deployed to $PLUGINS_DIR/AddonBridge.jar"
    log "drop your .mcaddon files into $PLUGINS_DIR/AddonBridge/addons/ then restart"
fi
