#!/usr/bin/env bash
# Build the client and deploy the jar into the mods folder.
set -euo pipefail
cd "$(dirname "$0")"

./gradlew clientJar copyMods -q

JAR="build/libs/voltage-client-0.1.0.jar"
GAME_MODS="${MODS_DIR:-$HOME/.var/app/ch.tlaun.TL/data/game/mods}"

if [ ! -f "$JAR" ]; then
    echo "Error: jar was not built ($JAR)"
    exit 1
fi

mkdir -p "$GAME_MODS"
cp -f "$JAR" "$GAME_MODS/voltage-client-0.1.0.jar"
cp -f "$JAR" "run/mods/voltage-client-0.1.0.jar"

echo "OK: $JAR"
echo "OK: -> $GAME_MODS/voltage-client-0.1.0.jar"
echo "OK: -> run/mods/voltage-client-0.1.0.jar"
