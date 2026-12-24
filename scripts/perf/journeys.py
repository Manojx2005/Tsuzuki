"""Summarise one or two journeys.sh results side by side. Usage: python -I journeys.py <before.txt> [after.txt]"""
import re
import statistics
import sys


def read(path):
    data = {}
    for line in open(path, encoding="utf-8"):
        name, _, rest = line.partition(":")
        run = re.match(r"([a-z]+)(\d*)$", name)
        if not run:
            continue
        fields = {k: int(v) for k, v in re.findall(r"(\w+)=(\d+)", rest)}
        if name == "start":
            data.setdefault("start", []).append(fields["ms"])
        elif "maxUI" in fields:
            # The first visit does work the later ones do not, so it stays apart.
            key = run[1] + (" first" if run[2] == "1" else "")
            data.setdefault(key, []).append((fields["maxUI"], fields["over16ms"], fields["frames"]))
        else:
            print(f"problem in {path}: {line.strip()}")
    return data


def show(rows):
    if not rows:
        return "-"
    if isinstance(rows[0], int):
        return f"{statistics.median(rows):.0f} ms ({min(rows)}-{max(rows)})"
    ui = [r[0] for r in rows]
    slow, frames = sum(r[1] for r in rows), sum(r[2] for r in rows)
    return f"{statistics.median(ui):.0f} ms, worst {max(ui)}; {slow}/{frames} slow"


runs = [read(p) for p in sys.argv[1:]]
for key in dict.fromkeys(k for r in runs for k in r):
    print(f"{key:18}" + "".join(f"{show(r.get(key, [])):36}" for r in runs))
