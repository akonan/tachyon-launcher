"""Build the site's chart data: results/summary-*.csv -> ../site/data.js (`window.TACHYON={...};`).

    ./bench.sh site-data                 # writes ../site/data.js
    ./bench.sh site-data --out file.js   # anywhere else (e.g. to diff against the committed file)

Inputs, all committed: results/summary-<session>.csv (written by `./bench.sh summarize`),
launchers.json (which launchers are compared: `include: true` and not a control row; their order
breaks ties) and stubs/generate.py (the benchmark app labels shown in the demo phone).
Standard library only, run with `python3 -I`.

Per chart: the rows of one (session, metric, animation scale). Each row: n, attempts, ok
(= the summary's `reportable`), median, and lo/hi = the bootstrap 95% CI of the median
(`ci_lo`/`ci_hi`); a row that is not ok keeps its median (if any) but no CI. Rows: ok ones by median
(ties in launchers.json order), then the rest, those with a median first.
The `renderer` chart has its own shape (no attempts, no CI) and an explicit set of rows.
"""
import argparse
import csv
import importlib.util
import json
import sys
from pathlib import Path

BENCH = Path(__file__).resolve().parent.parent
RESULTS = BENCH / "results"
DEFAULT_OUT = BENCH.parent / "site" / "data.js"
SCRIPT = "bench/lib/site_data.py"

# chart key -> (session, metric, animation scale). Which session backs which figure is an
# editorial choice (see site/index.html), so it is listed here, not derived.
CHARTS = [
    ("coldField", "full-2", "cold_start_total_ms", 0),
    ("coldClean", "goal-final", "cold_start_total_ms", 1),
    ("coldClean0", "goal-final", "cold_start_total_ms", 0),
    ("kbdOn", "goal-final-kbd", "search_open_input_to_ready_ms@q1-soft", 1),
    ("kbdOff", "goal-final-kbd", "search_open_input_to_ready_ms@q1-soft", 0),
    ("memory", "full-2", "mem_pss_kb", 1),
    ("hot", "goal-final", "hot_start_total_ms", 1),
    ("warm", "goal-final", "warm_start_total_ms", 1),
    ("homeFirst", "goal-final", "home_first_frame_ms", 1),
    ("homeSettled", "goal-final", "home_settled_ms", 1),
]

# The site's short display names (launchers.json carries the long ones, e.g. "KISS Launcher",
# "Pixel Launcher (emulator stock)"). Hard-coded: this is wording, not data.
NAMES = {
    "tachyon": "Tachyon", "stock": "Pixel Launcher", "olauncher": "Olauncher", "kiss": "KISS",
    "pie": "Pie Launcher", "discreet": "Discreet", "mlauncher": "mLauncher", "ulauncher": "µLauncher",
    "lastlauncher": "Last Launcher", "minimalsf": "MinimalSF", "kvaesitso": "Kvaesitso",
    "fossify": "Fossify", "lawnchair": "Lawnchair",
}

# The renderer comparison (session renderer-starts, animations off): Tachyon's three window kinds
# against Olauncher. Rows and labels are hard-coded: the session also has MinimalSF, which this
# chart leaves out, and the control rows' names here describe the renderer, not the launcher.
RENDERER = ("renderer-starts", "cold_start_total_ms", 0, {
    "tachyon": "Tachyon, CPU window (default)",
    "tachyon-layer": "Tachyon, hardware window",
    "olauncher": "Olauncher",
    "tachyon-gpu": "Tachyon, full GPU drawing",
})


def num(s):
    return float(s) if s not in ("", None) else None


def load(session):
    with open(RESULTS / f"summary-{session}.csv", newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def select(rows, metric, anim, ids):
    return [r for r in rows if r["metric"] == metric and int(r["anim"]) == anim and r["launcher"] in ids]


def order(rows, rank):
    """ok rows by median (ties: launchers.json order), then the others (with a median first)."""
    def key(r):
        ok, med = r["reportable"] == "True", num(r["median"])
        return (not ok, med is None, med if med is not None else 0.0, rank[r["launcher"]])
    return sorted(rows, key=key)


def compared_launchers():
    """launchers.json order of the launchers the site compares: included, not a control row."""
    launchers = json.loads((BENCH / "launchers.json").read_text(encoding="utf-8"))["launchers"]
    ids = [l["id"] for l in launchers if l.get("include") and not l.get("category", "").startswith("control")]
    rank = {l["id"]: i for i, l in enumerate(launchers)}
    return ids, rank


def chart(session, metric, anim, ids, rank):
    rows = []
    for r in order(select(load(session), metric, anim, ids), rank):
        ok = r["reportable"] == "True"
        row = {"id": r["launcher"], "name": NAMES[r["launcher"]], "n": int(r["n"]),
               "attempts": int(r["attempts"]), "ok": ok}
        if num(r["median"]) is not None:
            row["median"] = num(r["median"])
        if ok:
            row["lo"], row["hi"] = num(r["ci_lo"]), num(r["ci_hi"])
        rows.append(row)
    return {"session": session, "metric": metric, "anim": anim, "rows": rows}


def renderer(rank):
    session, metric, anim, names = RENDERER
    rows = [{"id": r["launcher"], "name": names[r["launcher"]], "median": num(r["median"]),
             "n": int(r["n"]), "ok": r["reportable"] == "True"}
            for r in order(select(load(session), metric, anim, names), rank)]
    return {"session": session, "metric": metric, "anim": anim, "rows": rows}


def stub_labels():
    """Every label of the benchmark app set (fillers, targets, decoys), sorted."""
    spec = importlib.util.spec_from_file_location("stub_generate", BENCH / "stubs" / "generate.py")
    gen = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(gen)
    labels = gen.labels(150) + [t["label"] for t in gen.TARGETS] + [d["label"] for d in gen.DECOYS]
    return sorted(labels)


def build():
    ids, rank = compared_launchers()
    data = {"note": f"generated by {SCRIPT} from bench/results/summary-*.csv; do not edit"}
    for key, session, metric, anim in CHARTS:
        data[key] = chart(session, metric, anim, ids, rank)
    data["renderer"] = renderer(rank)
    data["labels"] = stub_labels()
    return "window.TACHYON=" + json.dumps(data, ensure_ascii=False, separators=(",", ":")) + ";\n"


def main():
    ap = argparse.ArgumentParser(description="results/summary-*.csv -> site/data.js")
    ap.add_argument("--out", type=Path, default=DEFAULT_OUT, help=f"output file (default {DEFAULT_OUT})")
    a = ap.parse_args()
    a.out.write_text(build(), encoding="utf-8")
    print(f"wrote {a.out}", file=sys.stderr)


if __name__ == "__main__":
    main()
