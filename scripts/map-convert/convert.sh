#!/bin/bash
# usage: convert.sh <source world folder> <output parent> [paper jar]
# Converts every chunk of an old world to the current version with a plain Paper server and
# writes it back in the classic layout (level.dat, region/, entities/) that ASP imports.
# The Paper jar defaults to the newest paper-*.jar the controller downloaded to run/cloud/software.
set -uo pipefail
SRC="$1"; OUT="$2"; NAME=$(basename "$SRC")
SC=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$SC/../.." && pwd)
PAPER="${3:-$(ls "$ROOT"/run/cloud/software/paper-*.jar 2>/dev/null | sort -V | tail -1)}"
if [ -z "$PAPER" ] || [ ! -f "$PAPER" ]; then echo "No Paper jar found, pass it as third argument"; exit 1; fi
BUNDLE="$(dirname "$PAPER")/cache/$(basename "$PAPER" .jar)"
WORK=$(mktemp -d "${TMPDIR:-/tmp}/crimx-convert.XXXX")
cp -R "$SRC" "$WORK/$NAME"; rm -f "$WORK/$NAME/session.lock"
python3 -I "$SC/region.py" strip "$WORK/$NAME" | tail -1
python3 -I "$SC/chunklist.py" list "$WORK/$NAME/region" > "$WORK/chunks.txt"
python3 -I "$SC/chunklist.py" forceload "$WORK/$NAME/region" > "$WORK/forceload.txt"
COUNT=$(wc -l < "$WORK/chunks.txt" | tr -d ' ')
echo "eula=true" > "$WORK/eula.txt"
printf "level-name=%s\nonline-mode=false\nserver-port=%s\nspawn-protection=0\ngenerate-structures=false\n" "$NAME" $((40000 + RANDOM % 5000)) > "$WORK/server.properties"
mkfifo "$WORK/in"
( cd "$WORK" && java -Xmx3G -DbundlerRepoDir="$BUNDLE" -jar "$PAPER" --nogui < "$WORK/in" > "$WORK/out.log" 2>&1 ) &
PID=$!
exec 3> "$WORK/in"
wait_for() { for i in $(seq 1 $2); do grep -q "$1" "$WORK/out.log" && return 0; kill -0 $PID 2>/dev/null || return 1; sleep 1; done; return 1; }
if ! wait_for "Done (" 300; then echo "FAILED $NAME (start), log: $WORK/out.log"; echo stop >&3; exec 3>&-; exit 1; fi
cat "$WORK/forceload.txt" >&3
sleep $((10 + COUNT / 150))
echo "save-all flush" >&3
wait_for "Saved the game" 300
echo stop >&3; wait $PID; exec 3>&-
D="$WORK/$NAME/dimensions/minecraft/overworld"
python3 -I "$SC/chunklist.py" keep "$D/region" "$WORK/chunks.txt"
[ -d "$D/entities" ] && python3 -I "$SC/chunklist.py" keep "$D/entities" "$WORK/chunks.txt" > /dev/null
echo "$NAME: $COUNT chunks, versions after conversion:"; python3 -I "$SC/region.py" stats "$D"
mkdir -p "$OUT/$NAME"; rm -rf "$OUT/$NAME"/*
cp "$WORK/$NAME/level.dat" "$OUT/$NAME/level.dat"
mv "$D/region" "$OUT/$NAME/region"
[ -d "$D/entities" ] && mv "$D/entities" "$OUT/$NAME/entities"
cp "$WORK/out.log" "$OUT/$NAME.convert.log"
rm -rf "$WORK"
echo "OK $NAME"
