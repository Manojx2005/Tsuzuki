#!/usr/bin/env bash
# Record a flame graph (where the processor time goes) of the claudeqa release copy while you or the script act.
# Usage: scripts/perf/flame.sh <serial> <out folder> <label> <seconds> [shell command to run on the device meanwhile]
# Writes <label>.data, <label>.html (open in a browser) and <label>.txt (main thread, app and Compose functions by
# time including what they call). Waiting for the network, storage or a lock does not show up: use trace.sh for that.
# The copy from build-qa-release.sh allows it; the shipped app does not.
set -euo pipefail
export MSYS_NO_PATHCONV=1
serial=$1; dir=$2; label=$3; seconds=$4; action=${5:-}
SDK="$LOCALAPPDATA/Android/Sdk"; ADB="$SDK/platform-tools/adb.exe"; PKG=io.github.manojx2005.tsuzuki.claudeqa
tools=$(ls -d "$SDK"/ndk/*/simpleperf | tail -1)
mkdir -p "$dir"
"$ADB" -s "$serial" shell dumpsys window | grep mCurrentFocus | grep -q "$PKG" || { echo "STOP: $PKG not in front"; exit 2; }
"$ADB" -s "$serial" shell "rm -f /data/local/tmp/flame.data; simpleperf record --app $PKG -g -f 4000 --duration $seconds -o /data/local/tmp/flame.data >/data/local/tmp/flame.log 2>&1 & sleep 1.5; $action; wait"
"$ADB" -s "$serial" pull /data/local/tmp/flame.data "$dir/$label.data" >/dev/null
"$ADB" -s "$serial" shell "tail -3 /data/local/tmp/flame.log; rm -f /data/local/tmp/flame.data"
cd "$dir"
python "$(cygpath -m "$tools")/report.py" -i "$label.data" --children --sort symbol --percent-limit 0.8 -n > "$label.txt" 2>/dev/null || true
python "$(cygpath -m "$tools")/report_html.py" -i "$label.data" -o "$label.html" --no_browser >/dev/null 2>&1 || true
ls -la "$label".*
