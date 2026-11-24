#!/usr/bin/env python3
"""Bread-and-butter check (docs/performance.md, "Bread and butter: the HOME path").

Reads a launcher-bench summary CSV and compares Tachyon's four HOME-path medians with (a) the
best other launcher in the same session and (b) the limits below, which are the upper ends of
Tachyon's 95 % intervals on 2026-11-16. Exit code 1 if any metric is past its limit: stop and think
before the change goes to master.

usage: scripts/check-home-path.py ../bench/results/summary-<session>.csv [tachyon-id]
"""
import csv, sys

LIMITS = {  # (metric, anim) -> worst acceptable Tachyon median, ms
    ("hot_start_total_ms", "0"): 18.5,
    ("hot_start_total_ms", "1"): 17.0,
    ("home_first_frame_ms", "0"): 24.8,
    ("home_settled_ms", "1"): 269.0,
}
SELF = ("tachyon", "tachyon-jumpcut", "tachyon-gpu", "tachyon-layer", "tachyon-pre")


def main() -> int:
    if len(sys.argv) < 2:
        print(__doc__); return 2
    me = sys.argv[2] if len(sys.argv) > 2 else "tachyon"
    rows = [r for r in csv.DictReader(open(sys.argv[1])) if r.get("median") not in ("", None) and r.get("n") not in ("", "0")]
    bad = 0
    print(f"{'metric':24} {'anim':4} {me:>10} {'[95% CI]':>16} {'limit':>7} {'best other':>22}  verdict")
    for (metric, anim), limit in LIMITS.items():
        cell = [r for r in rows if r["metric"] == metric and r["anim"] == anim]
        mine = next((r for r in cell if r["launcher"] == me), None)
        if mine is None:
            print(f"{metric:24} {anim + 'x':4} {'-':>10}  not in this session"); continue
        others = sorted(((float(r["median"]), r["launcher"]) for r in cell if r["launcher"] not in SELF))
        m = float(mine["median"])
        ci = f"[{float(mine['ci_lo']):.1f}, {float(mine['ci_hi']):.1f}]" if mine.get("ci_lo") else ""
        best = f"{others[0][1]} {others[0][0]:.1f}" if others else "-"
        verdict = "ok" if m <= limit else "WORSE: stop and think"
        if others:
            verdict += "; ahead" if m < others[0][0] else "; behind or level"
        bad += m > limit
        print(f"{metric:24} {anim + 'x':4} {m:10.1f} {ci:>16} {limit:7.1f} {best:>22}  {verdict}")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
