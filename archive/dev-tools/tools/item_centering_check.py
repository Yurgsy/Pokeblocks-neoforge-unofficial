#!/usr/bin/env python3
"""Regression check: decoration items must sit centred in their inventory slot (Trello card #58).

Launches a dev client (Fabric by default) with the dormant ItemCenteringCheck harness
(common/.../client/bench/ItemCenteringCheck.java) armed by `pokeblocks-item-centering-check.json` in
the run directory. The harness makes a fresh flat world, draws every decoration item (plus vanilla
stone and a doll as centred references) through the real GUI item path in a grid, screenshots it and
measures how far each item's drawn bounding box sits from its slot centre, in slot pixels (a slot is 16).

    python tools/item_centering_check.py                 # Fabric dev client
    python tools/item_centering_check.py --loader neoforge
    python tools/item_centering_check.py --max-offset 1.0

PASS = every item drew something and its horizontal offset is at most --max-offset slot pixels
(default 1.0). The screenshot and result land in build/item-centering-check/. Needs a machine that can
open a Minecraft window (about two minutes).
"""

import argparse
import json
import shutil
import subprocess
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
CONFIG_NAME = "pokeblocks-item-centering-check.json"
RESULT_NAME = "pokeblocks-item-centering-check-result.json"
WORLD_NAME = "Pokeblocks Item Centering"
SHOT_NAME = "item_centering.png"


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--loader", default="fabric", choices=["fabric", "neoforge", "forge"])
    ap.add_argument("--max-offset", type=float, default=1.0, help="max horizontal offset, in slot pixels")
    ap.add_argument("--timeout", type=int, default=900, help="seconds before giving up on the client")
    ap.add_argument("--out", default=str(REPO / "build" / "item-centering-check"))
    ap.add_argument("--offline", action="store_true", help="pass --offline to Gradle")
    args = ap.parse_args()

    run_dir = REPO / args.loader / "run"
    run_dir.mkdir(parents=True, exist_ok=True)
    shutil.rmtree(run_dir / "saves" / WORLD_NAME, ignore_errors=True)
    (run_dir / RESULT_NAME).unlink(missing_ok=True)
    (run_dir / "screenshots" / SHOT_NAME).unlink(missing_ok=True)
    (run_dir / CONFIG_NAME).write_text(json.dumps({"exit_when_done": True}), encoding="utf-8")

    gradlew = REPO / ("gradlew.bat" if sys.platform.startswith("win") else "gradlew")
    cmd = [str(gradlew), f":{args.loader}:runClient", "-q"] + (["--offline"] if args.offline else [])
    print("launching:", " ".join(cmd))
    try:
        subprocess.run(cmd, cwd=REPO, timeout=args.timeout, check=False)
    except subprocess.TimeoutExpired:
        print("client timed out", file=sys.stderr)
    finally:
        (run_dir / CONFIG_NAME).unlink(missing_ok=True)
        shutil.rmtree(run_dir / "saves" / WORLD_NAME, ignore_errors=True)

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    shot = run_dir / "screenshots" / SHOT_NAME
    if shot.exists():
        shutil.copy2(shot, out / SHOT_NAME)
    result_file = run_dir / RESULT_NAME
    if not result_file.exists():
        print("FAIL: the harness wrote no result (see the client log)")
        return 1
    shutil.copy2(result_file, out / RESULT_NAME)
    result = json.loads(result_file.read_text(encoding="utf-8"))

    failures = list(result.get("failures", []))
    print(f"{'item':28} {'dx':>7} {'dy':>7} {'w':>6} {'h':>6}")
    for item in result.get("items", []):
        if item.get("empty"):
            print(f"{item['id']:28} (drew nothing)")
            continue
        print(f"{item['id']:28} {item['dx']:7.2f} {item['dy']:7.2f} {item['width']:6.1f} {item['height']:6.1f}"
              + ("  (touches cell edge)" if item.get("touchesCellEdge") else ""))
        if abs(item["dx"]) > args.max_offset:
            failures.append(f"{item['id']} is {item['dx']:+.2f} slot px off centre (limit {args.max_offset})")
    if not result.get("items"):
        failures.append("no items measured")

    print(f"screenshot: {out / SHOT_NAME}")
    if failures:
        print("FAIL:\n  " + "\n  ".join(failures))
        return 1
    print("PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
