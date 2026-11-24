#!/usr/bin/env bash
# Run the :core JMH benchmarks and print a table with per-benchmark budgets.
# Exits non-zero when any budget is exceeded.
#
#   scripts/bench-core.sh            # full run (~4 min), with allocation profiling
#   QUICK=1 scripts/bench-core.sh    # fewer iterations (~1.5 min) for a smoke check
#   INCLUDE=QueryBench scripts/bench-core.sh   # only matching benchmarks (regex)
#
# Budgets are for the host JVM (dev workstation). On-device budgets live in the :app
# macrobenchmark/perf report; the Palma is roughly 5-10x slower than this host.
set -euo pipefail
cd "$(dirname "$0")/.."

ARGS=(-PjmhProfilers=gc)
if [[ "${QUICK:-0}" == "1" ]]; then ARGS+=(-PjmhWarmup=2 -PjmhIterations=3); fi
if [[ -n "${INCLUDE:-}" ]]; then ARGS+=("-PjmhInclude=${INCLUDE}"); fi

LOG=core/build/bench-core.log
mkdir -p core/build
# JMH's forked-VM link server prints a harmless "handler is already registered" race; keep the log.
# --rerun: always measure (an up-to-date :core:jmh would silently report the previous run).
if ! ./gradlew --console=plain -q :core:jmh --rerun "${ARGS[@]}" >"$LOG" 2>&1; then
  cat "$LOG"; echo "JMH run failed (log: $LOG)" >&2; exit 2
fi

python3 -I - core/build/results/jmh/results.csv perf/budgets.json <<'PY'
import csv, json, os, sys

# Fallback budgets (microseconds per op, host JVM), keyed "Class.method"; perf/budgets.json
# ("host") overrides them and adds per-parameter keys "Class.method[param=value]" at ~3x the
# measured host value, which is what catches a hot-path regression.
BUDGET_US = {
    "IndexBuildBench.buildIndex": 4000,
    "IndexBuildBench.buildCatalogAndIndex": 5000,
    "QueryBench.keystrokeFullScan": 100,
    "TypingBench.typingIncrementalPerKeystroke": 20,
    "TypingBench.typingFullScanPerKeystroke": 50,
    "EngineBench.engineSearch": 100,
    "ConfigBench.jsonParseDefaultConfig": 100,
    "ConfigBench.loadDefaultConfig": 200,
    "ConfigBench.loadWithOverride": 400,
    "CalculatorBench.detectAndEvaluate": 5,
    "CalculatorBench.evaluateAndFormat": 10,
}
# Allocation budget (bytes/op) for the per-keystroke hot path.
ALLOC_BUDGET = {
    "TypingBench.typingIncrementalPerKeystroke": 512,
    "QueryBench.keystrokeFullScan": 512,
}

# perf/budgets.json ("host" section) is the source of truth when present; the dicts above
# are the fallback for a checkout without it.
if len(sys.argv) > 2 and os.path.exists(sys.argv[2]):
    host = json.load(open(sys.argv[2])).get("host", {})
    BUDGET_US = host.get("jmh", BUDGET_US)
    ALLOC_BUDGET = host.get("jmhAllocBytes", ALLOC_BUDGET)

rows, alloc = {}, {}
with open(sys.argv[1]) as f:
    for r in csv.DictReader(f):
        name = r["Benchmark"]
        params = ",".join(f"{k[7:]}={v}" for k, v in r.items() if k.startswith("Param: ") and v)
        if name.endswith(":gc.alloc.rate.norm") or name.endswith(":·gc.alloc.rate.norm"):
            base = name.split(":")[0]
            alloc[(base, params)] = float(r["Score"])
            continue
        if ":" in name:
            continue
        rows[(name, params)] = (float(r["Score"]), float(r["Score Error (99.9%)"] or 0), r["Unit"])

failed = 0
print(f"{'benchmark':58} {'params':34} {'us/op':>10} {'±':>8} {'B/op':>8} {'budget':>8}  result")
print("-" * 140)
for (name, params), (score, err, unit) in sorted(rows.items()):
    short = ".".join(name.split(".")[-2:])
    us = score if unit == "us/op" else score * (1000 if unit == "ms/op" else 0.001)
    # Per-parameter budget ("Class.method[params]") first, then the class-level fallback.
    key = f"{short}[{params}]"
    budget = BUDGET_US.get(key, BUDGET_US.get(short))
    a = alloc.get((name, params))
    ab = ALLOC_BUDGET.get(key, ALLOC_BUDGET.get(short))
    missing_alloc = ab is not None and a is None
    ok = (budget is None or us <= budget) and (ab is None or (a is not None and a <= ab))
    failed += 0 if ok else 1
    verdict = "ok" if ok else ("NO ALLOC DATA" if missing_alloc else "OVER BUDGET")
    print(f"{short:58} {params[:34]:34} {us:10.3f} {err:8.3f} {('%.0f' % a) if a is not None else '-':>8} {budget or '-':>8}  {verdict}")
print("-" * 140)
print(f"{len(rows)} benchmarks, {failed} over budget")
sys.exit(1 if failed else 0)
PY
