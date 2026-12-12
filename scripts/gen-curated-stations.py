#!/usr/bin/env python3
"""Mirrors android .../data/CuratedStations.kt into app/data/curatedStations.json.

Android owns the list; the web only needs it so a shared curated ticket opens.
Run after editing CuratedStations.kt. A vitest parity test fails if they drift.
"""
import json, re, pathlib

root = pathlib.Path(__file__).resolve().parent.parent
src = (root / "android/app/src/main/kotlin/com/elsewheremusic/app/data/CuratedStations.kt").read_text()
body = src.split("val all: List<Station> = listOf(", 1)[1].split("\n  )\n", 1)[0]

def value(raw: str):
    raw = raw.strip().rstrip(",")
    if raw == "null": return None
    if raw in ("true", "false"): return raw == "true"
    if raw.startswith("listOf("): return re.findall(r'"((?:[^"\\]|\\.)*)"', raw)
    if raw.startswith('"'): return json.loads(raw)
    return float(raw) if "." in raw else int(raw)

stations = []
for block in re.findall(r"Station\(\n(.*?)\n    \),", body, re.S):
    entry = {}
    for line in block.split("\n"):
        m = re.match(r"\s+(\w+) = (.*)$", line)
        if m: entry[m.group(1)] = value(m.group(2))
    stations.append(entry)

out = root / "app/data/curatedStations.json"
out.write_text(json.dumps(stations, indent=2, ensure_ascii=False) + "\n")
print(f"{len(stations)} curated stations -> {out.relative_to(root)}")
