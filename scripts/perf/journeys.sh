#!/usr/bin/env bash
# The everyday journeys of docs/PERFORMANCE.md on a phone (S22 layout), on the installed claudeqa release build.
# Usage: scripts/perf/journeys.sh <serial> <out.txt> [y of the Browse sections row, default 350]
# Start time (10 cold starts, `am start -W`), the five tabs, book details open / Back, and flings of the chapter list
# and the extension list. About two minutes. Read it with journeys.py. Needs a book with a long chapter
# list first in Library > All.
set -uo pipefail
export MSYS_NO_PATHCONV=1
serial=$1; out=$2; sections=${3:-350}
ADB="$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"; PKG=io.github.manojx2005.tsuzuki.claudeqa
here=$(cd "$(dirname "$0")" && pwd)
J() { SETTLE=${T:-1.0} bash "$here/jank.sh" "$serial" "$@" >> "$out"; }
sh_() { "$ADB" -s "$serial" shell "$@"; }
: > "$out"
sh_ cmd package compile -m speed-profile -f $PKG > /dev/null
act=$(sh_ cmd package resolve-activity --brief $PKG | tail -1 | tr -d '\r')
for i in 0 1 2 3 4 5 6 7 8 9 10; do
  sh_ am force-stop $PKG; sleep 1
  ms=$(sh_ am start -W -n "$act" | grep TotalTime | tr -dc 0-9); [ $i = 0 ] || echo "start: ms=$ms" >> "$out"; sleep 1.2
done
sleep 3
for r in 1 2 3 4; do
  J library$r tap 330 2150; J updates$r tap 530 2150; J browse$r tap 740 2150; J more$r tap 940 2150; J home$r tap 110 2150
done
sh_ input tap 330 2150; sleep 1.5; sh_ input tap 183 351; sleep 1.2
for r in 1 2 3 4; do T=1.6 J open$r tap 205 795; T=1.4 J back$r key 4; done
sh_ input tap 205 795; sleep 2
for r in 1 2 3 4 5; do T=1.8 J chapters$r swipe 540 1890 540 490; done
sh_ input keyevent 4; sleep 1.2
sh_ input tap 740 2150; sleep 1.2; sh_ input tap 540 "$sections"; sleep 2
for r in 1 2 3 4 5; do T=1.8 J extensions$r swipe 540 1890 540 490; done
sh_ input tap 200 "$sections"; sh_ input tap 110 2150
sh_ dumpsys battery | grep -m1 " temperature" >> "$out"
