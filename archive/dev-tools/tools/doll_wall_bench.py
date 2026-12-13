#!/usr/bin/env python3
"""Before/after measurement for chunk-mesh dolls (the many-dolls lag fix), on a real client.

Launches a dev client (Fabric by default) with the dormant DollWallBenchmark harness
(common/.../client/bench/DollWallBenchmark.java) armed by `pokeblocks-doll-wall-bench.json` in the run
directory. The harness makes a fresh flat world, places a wall of dolls facing the camera, and measures
the same wall three times: chunk-mesh dolls on (baked into the chunk), forced off (every doll on the
per-frame GeckoLib renderer, the old behaviour), and on again. Each phase records FPS and frame time,
how many dolls were baked vs live, and a screenshot with the HUD hidden; the result also carries pixel
differences between the phases, because the two paths are supposed to look the same.

    python tools/doll_wall_bench.py                        # 20x8 wall, 10 s per phase, Fabric dev client
    python tools/doll_wall_bench.py --width 40 --height 10 --seconds 15
    python tools/doll_wall_bench.py --loader neoforge

PASS = the harness completed all three phases, dolls were baked with the feature on and none with it
off, the probe saw baked dolls, and the on-vs-off screenshots differ in fewer than --max-diff of the
pixels (default 5%). The FPS numbers are the point, not a gate: they are printed and written to
build/doll-wall-bench/result.json with the screenshots. Needs a machine that can open a Minecraft window
(about two minutes).
"""

import argparse
import json
import shutil
import subprocess
import sys
import time
from pathlib import Path

# This file lives in <repo>/tools/.
REPO = Path(__file__).resolve().parents[1]
CONFIG_NAME = "pokeblocks-doll-wall-bench.json"
RESULT_NAME = "pokeblocks-doll-wall-bench-result.json"
WORLD_NAME = "Pokeblocks Doll Wall"


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--loader", default="fabric", choices=["fabric", "neoforge", "forge"])
    ap.add_argument("--width", type=int, default=20, help="dolls per row")
    ap.add_argument("--height", type=int, default=8, help="rows")
    ap.add_argument("--seconds", type=int, default=10, help="sampling time per phase")
    ap.add_argument("--settle-ticks", type=int, default=200, help="ticks to wait after each toggle before sampling")
    ap.add_argument("--size", default="1600x900", help="window size WxH")
    ap.add_argument("--max-diff", type=float, default=0.05, help="max changed-pixel fraction between on and off")
    ap.add_argument("--timeout", type=int, default=900, help="seconds before giving up on the client")
    ap.add_argument("--out", default=str(REPO / "build" / "doll-wall-bench"))
    ap.add_argument("--keep-world", action="store_true", help="leave the benchmark world for inspection")
    ap.add_argument("--offline", action="store_true", help="pass --offline to Gradle")
    args = ap.parse_args()

    run_dir = REPO / args.loader / "run"
    run_dir.mkdir(parents=True, exist_ok=True)
    shutil.rmtree(run_dir / "saves" / WORLD_NAME, ignore_errors=True)
    for stale in [run_dir / RESULT_NAME, *(run_dir / "screenshots").glob("doll_wall_*.png")]:
        stale.unlink(missing_ok=True)

    width, height = args.size.lower().split("x")
    (run_dir / CONFIG_NAME).write_text(json.dumps({
        "exit_when_done": True, "width": args.width, "height": args.height, "seconds": args.seconds,
        "settle_ticks": args.settle_ticks, "width_px": int(width), "height_px": int(height),
    }, indent=2), encoding="utf-8")

    gradlew = REPO / ("gradlew.bat" if sys.platform.startswith("win") else "gradlew")
    cmd = [str(gradlew), f":{args.loader}:runClient", "-q"] + (["--offline"] if args.offline else [])
    print("launching:", " ".join(cmd))
    start = time.time()
    try:
        subprocess.run(cmd, cwd=REPO, timeout=args.timeout, check=False)
    except subprocess.TimeoutExpired:
        print("client timed out", file=sys.stderr)
    finally:
        (run_dir / CONFIG_NAME).unlink(missing_ok=True)
        if not args.keep_world:
            shutil.rmtree(run_dir / "saves" / WORLD_NAME, ignore_errors=True)

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    for shot in sorted((run_dir / "screenshots").glob("doll_wall_*.png")):
        shutil.move(str(shot), out / shot.name)
    log = run_dir / "logs" / "latest.log"
    if log.exists():
        shutil.copy2(log, out / "latest.log")

    result_path = run_dir / RESULT_NAME
    if not result_path.exists():
        print("no result file: the harness never finished (see " + str(out / "latest.log") + ")", file=sys.stderr)
        sys.exit(1)
    result = json.loads(result_path.read_text(encoding="utf-8"))
    result["elapsedSeconds"] = round(time.time() - start)
    (out / "result.json").write_text(json.dumps(result, indent=2), encoding="utf-8")
    result_path.unlink(missing_ok=True)

    failures = list(result.get("failures", []))
    if not result.get("complete"):
        failures.append("harness did not complete every phase")
    print(f"\nwall: {result.get('dollsPlaced')} dolls placed ({result.get('dollsNotPlaced')} failed)")
    print(f"{'phase':<10}{'fps avg':>9}{'fps min':>9}{'frame ms':>10}{'baked':>7}{'live':>6}")
    for phase in result.get("phases", []):
        print(f"{phase['phase']:<10}{phase['fpsAverage']:>9.1f}{phase['fpsMin']:>9}{phase['frameMsAverage']:>10.2f}"
              f"{phase['dollsBaked']:>7}{phase['dollsLive']:>6}")
    if result.get("squeakLiveAfterTicks", -1) >= 0:
        print(f"squeak: doll went live after {result['squeakLiveAfterTicks']} ticks, baked again after "
              f"{result['squeakBakedAfterTicks']} more")
    for d in result.get("screenshotDiffs", []):
        if "error" in d:
            failures.append(f"screenshot diff {d['a']} vs {d['b']}: {d['error']}")
            continue
        print(f"screenshots {d['a']} vs {d['b']}: {d['changedFraction'] * 100:.2f}% of pixels changed, "
              f"mean channel diff {d['meanChannelDiff']:.2f}")
        if d["changedFraction"] > args.max_diff:
            failures.append(f"screenshots {d['a']} vs {d['b']} differ in {d['changedFraction'] * 100:.1f}% of pixels (max {args.max_diff * 100:.0f}%)")
    if log.exists():
        for line in log.read_text(encoding="utf-8", errors="replace").splitlines():
            if "---- Minecraft Crash Report ----" in line or "Mixin apply" in line and "failed" in line:
                failures.append("log: " + line.strip()[:200])
    print(f"\nresults -> {out}")
    if failures:
        print("FAIL")
        for f in failures:
            print("  - " + f)
        sys.exit(1)
    print("PASS")


if __name__ == "__main__":
    main()
