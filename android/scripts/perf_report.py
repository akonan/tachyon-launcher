#!/usr/bin/env python3
"""Turn one scripts/perf.sh run into perf/report.md + perf/history.csv and check budgets.

Inputs (all in --run-dir, any may be missing when a step was skipped):
  steps.tsv            step<TAB>status(ok|fail|skip)<TAB>detail
  metrics.tsv          key<TAB>value      (adb/apk/memory/test-count metrics from the shell)
  macro-*.json         Macrobenchmark output (benchmarkData.json)
  jmh.csv              JMH results (core/build/results/jmh/results.csv)
  jmh.txt              bench-core.sh table
  inapp.txt            `dumpsys activity <launcher>` (in-app recorder)
Budgets: perf/budgets.json, section --target (emulator|device). Keys are metric keys (below);
each budget is {"max": x} and/or {"min": y}. Exit status 1 when any budget is violated or a
step failed. Run with python3 -I (no implicit imports from the working directory).
"""
import argparse
import csv
import glob
import json
import os
import sys

STARTUP_MODES = ["COLD", "WARM", "HOT"]
COMPILATIONS = ["None", "BaselineProfile", "Full"]


def load_macro(run_dir):
    """Flatten every macro JSON into {key: value}; key = Class.test.metric.stat."""
    out, context = {}, None
    for path in sorted(glob.glob(os.path.join(run_dir, "macro-*.json"))):
        with open(path) as f:
            data = json.load(f)
        context = context or data.get("context")
        for b in data.get("benchmarks", []):
            cls = b["className"].rsplit(".", 1)[-1]
            base = f"{cls}.{b['name']}"
            for m, v in b.get("metrics", {}).items():
                for stat in ("median", "minimum", "maximum"):
                    if stat in v:
                        out[f"{base}.{m}.{stat}"] = v[stat]
                if "runs" in v:
                    out[f"{base}.{m}.n"] = len(v["runs"])
            ns = [len(v["runs"]) for v in b.get("metrics", {}).values() if "runs" in v]
            if ns and b.get("repeatIterations"):
                # an iteration that produced no measurement at all disappears from every metric's runs
                out[f"{base}.droppedIterations"] = b["repeatIterations"] - min(ns)
            for m, v in b.get("sampledMetrics", {}).items():
                for stat in ("P50", "P90", "P95", "P99"):
                    if stat in v:
                        out[f"{base}.{m}.{stat}"] = v[stat]
    return out, context


def load_tsv(path):
    rows = []
    if os.path.exists(path):
        with open(path) as f:
            for line in f:
                line = line.rstrip("\n")
                if line:
                    rows.append(line.split("\t"))
    return rows


def load_jmh(path):
    rows = []
    if not os.path.exists(path):
        return rows
    with open(path) as f:
        for r in csv.DictReader(f):
            name = r["Benchmark"]
            if ":" in name:
                continue
            params = ",".join(f"{k[7:]}={v}" for k, v in r.items() if k.startswith("Param: ") and v)
            rows.append((".".join(name.split(".")[-2:]), params, float(r["Score"]), r["Unit"]))
    return rows


def fmt(v):
    if v is None:
        return "–"
    if isinstance(v, str):
        return v
    if abs(v) >= 1000:
        return f"{v:,.0f}"
    if abs(v) >= 100:
        return f"{v:.0f}"
    if abs(v) >= 10:
        return f"{v:.1f}"
    return f"{v:.2f}"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--run-dir", required=True)
    ap.add_argument("--budgets", required=True)
    ap.add_argument("--target", required=True)
    ap.add_argument("--sha", required=True)
    ap.add_argument("--date", required=True)
    ap.add_argument("--report", required=True)
    ap.add_argument("--history", required=True)
    ap.add_argument("--notes", default="")
    ap.add_argument("--serial", default="")
    a = ap.parse_args()

    with open(a.budgets) as f:
        budgets_all = json.load(f)
    budgets = budgets_all.get(a.target, {})
    macro, context = load_macro(a.run_dir)
    steps = load_tsv(os.path.join(a.run_dir, "steps.tsv"))
    metrics = dict(macro)
    for k, v in load_tsv(os.path.join(a.run_dir, "metrics.tsv")):
        try:
            metrics[k] = float(v)
        except ValueError:
            pass
    step_status = {s[0]: s[1] for s in steps}

    # Which step produces which budget prefix (a skipped step makes its budgets "skipped").
    def producer(key):
        if key.startswith("StartupBenchmark.") or key.startswith("ConfigOverrideStartupBenchmark."):
            return "macro-startup"
        if key.startswith("RenderModeBenchmark."):
            return "macro-render"
        if key.startswith("BaselineLauncherBenchmark."):
            return "macro-baseline"
        if key.startswith("baseline."):
            return "baseline-adb"
        if key.startswith("frames.") or key.startswith("damage."):
            return "instrumented"
        if "Benchmark." in key:
            return "macro-interaction"
        if key.startswith("adb."):
            return "adb"
        if key.startswith("tests.instrumented"):
            return "instrumented"
        if key.startswith("tests.jvm"):
            return "jvm-tests"
        if key.startswith("apk."):
            return "build"
        return ""

    checks = []  # (key, value, bound, status)
    violations = 0
    for key, b in sorted(budgets.items()):
        if key.startswith("_"):
            continue
        v = metrics.get(key)
        prod = producer(key)
        if v is None:
            st = step_status.get(prod, "skip")
            if st == "skip":
                checks.append((key, None, b, "skipped"))
            else:
                checks.append((key, None, b, "NO DATA"))
                violations += 1
            continue
        ok = True
        if "max" in b and v > b["max"]:
            ok = False
        if "min" in b and v < b["min"]:
            ok = False
        checks.append((key, v, b, "ok" if ok else "OVER BUDGET"))
        if not ok:
            violations += 1
    failed_steps = [s for s in steps if s[1] == "fail"]

    # ------------------------------------------------------------------ report
    L = []
    w = L.append
    verdict = "PASS" if violations == 0 and not failed_steps else "FAIL"
    w(f"# Tachyon perf report")
    w("")
    w(f"**{verdict}** · {a.date} · `{a.sha}` · target **{a.target}**"
      + (f" (`{a.serial}`)" if a.serial else ""))
    w("")
    if context:
        bld = context.get("build", {})
        w(f"Device: {bld.get('model', '?')} · API {bld.get('version', {}).get('sdk', '?')} · "
          f"{context.get('cpuCoreCount', '?')} cores · build `{bld.get('fingerprint', '?')}`")
        w("")
    if a.target == "emulator":
        w("> Emulator numbers measure this workstation's CPU through a software GPU (swiftshader); "
          "they are regression guards, not Palma numbers. The device budget set is in "
          "`perf/budgets.json` (`PERF_TARGET=device`).")
        w("")
    w(f"Budgets: {sum(1 for c in checks if c[3] == 'ok')} ok, {violations} violated, "
      f"{sum(1 for c in checks if c[3] == 'skipped')} skipped · steps failed: {len(failed_steps)}")
    w("")

    dropped = sorted((k[:-len(".droppedIterations")], v) for k, v in metrics.items() if k.endswith(".droppedIterations") and v)
    if dropped:
        w("Dropped iterations (no measurement; the benchmark's n is lower than its iterations): "
          + ", ".join(f"`{k}` {int(v)}" for k, v in dropped))
        w("")
    w("## Steps")
    w("")
    w("| Step | Status | Detail |")
    w("| --- | --- | --- |")
    for s in steps:
        w(f"| {s[0]} | {s[1]} | {s[2] if len(s) > 2 else ''} |")
    w("")

    # Startup matrix.
    if any(k.startswith("StartupBenchmark.") for k in metrics):
        w("## Startup (HOME intent, Macrobenchmark, median ms)")
        w("")
        w("Time to display = the system's `launching: io.github.akonan.tachyon` slice (intent → first frame; "
          "what `am start -W` calls TotalTime). COLD = process killed behind Settings; WARM = activity "
          "recreated; HOT = HOME from Settings. In brackets: launcher view repaints during the start "
          "(max over iterations; each one is an e-ink update).")
        w("")
        w("| Start | " + " | ".join(COMPILATIONS) + " |")
        w("| --- | " + " | ".join("---:" for _ in COMPILATIONS) + " |")
        for m in STARTUP_MODES:
            cells = []
            for c in COMPILATIONS:
                base = f"StartupBenchmark.startup[{m}_{c}]"
                ttd = metrics.get(f"{base}.timeToDisplayFirstMs.median")
                draws = metrics.get(f"{base}.viewDrawsCount.maximum")
                cells.append(fmt(ttd) + (f" ({draws:.0f})" if draws is not None else ""))
            w(f"| {m} | " + " | ".join(cells) + " |")
        w("")
        w("Cold-start breakdown (BaselineProfile, median ms):")
        w("")
        base = "StartupBenchmark.startup[COLD_BaselineProfile]"
        parts = [("bindApplication", "bindApplicationFirstMs"), ("onCreate (main)", "tachyon.onCreateFirstMs"),
                 ("init (io thread, parallel)", "tachyon.initFirstMs"), ("  fonts", "tachyon.fontsFirstMs"),
                 ("  config load", "tachyon.configLoadFirstMs"), ("  snapshot load", "tachyon.snapshotLoadFirstMs"),
                 ("first frame (doFrame)", "firstFrameFirstMs"), ("  launcher onDraw", "tachyon.firstDrawFirstMs")]
        w("| Section | ms |")
        w("| --- | ---: |")
        for label, m in parts:
            w(f"| {label} | {fmt(metrics.get(f'{base}.{m}.median'))} |")
        w("")
        ob = "ConfigOverrideStartupBenchmark.coldStartWithOverride"
        if f"{ob}.timeToDisplayFirstMs.median" in metrics:
            w(f"Cold start with a realistic config.json override (perf/fixtures/config.json, BaselineProfile): "
              f"time to display {fmt(metrics.get(f'{ob}.timeToDisplayFirstMs.median'))} ms, "
              f"config load {fmt(metrics.get(f'{ob}.tachyon.configLoadFirstMs.median'))} ms, "
              f"init {fmt(metrics.get(f'{ob}.tachyon.initFirstMs.median'))} ms, "
              f"repaints max {fmt(metrics.get(f'{ob}.viewDrawsCount.maximum'))}.")
            w("")

    inter = sorted({k.split(".")[1] for k in metrics if k.startswith("InteractionBenchmark.")})
    if inter:
        w("## Interactions (CompilationMode.Partial = Baseline Profile)")
        w("")
        w("| Benchmark | Metric | median | min | max | n |")
        w("| --- | --- | ---: | ---: | ---: | ---: |")
        for t in inter:
            base = f"InteractionBenchmark.{t}"
            names = sorted({k[len(base) + 1:].rsplit(".", 1)[0] for k in metrics if k.startswith(base + ".")})
            for m in names:
                if f"{base}.{m}.median" not in metrics:
                    continue
                w(f"| {t} | {m} | {fmt(metrics.get(f'{base}.{m}.median'))} | {fmt(metrics.get(f'{base}.{m}.minimum'))} | "
                  f"{fmt(metrics.get(f'{base}.{m}.maximum'))} | {fmt(metrics.get(f'{base}.{m}.n'))} |")
        w("")
        sampled = [t for t in inter if f"InteractionBenchmark.{t}.frameDurationCpuMs.P50" in metrics]
        if sampled:
            w("Frame timing (`FrameTimingMetric`, hardware renderers only, ms):")
            w("")
            w("| Benchmark | frameDurationCpuMs P50 / P95 / P99 | frameOverrunMs P50 / P95 / P99 |")
            w("| --- | --- | --- |")
            for t in sampled:
                base = f"InteractionBenchmark.{t}"
                c = " / ".join(fmt(metrics.get(f"{base}.frameDurationCpuMs.{p}")) for p in ("P50", "P95", "P99"))
                o = " / ".join(fmt(metrics.get(f"{base}.frameOverrunMs.{p}")) for p in ("P50", "P95", "P99"))
                w(f"| {t} | {c} | {o} |")
            w("")

    frames_tsv = os.path.join(a.run_dir, "frames.tsv")
    if os.path.exists(frames_tsv) or any(k.endswith("framesCount.maximum") for k in metrics):
        w("## Frames per interaction (each frame is one e-ink panel update)")
        w("")
        w("Instrumented (`FramesPerInteractionTest`, debug build, in-process counters): launcher-window frames per "
          "interaction (traversals in which a launcher view drew; IME and system windows not counted; "
          "median / max over repetitions, budget on the max) and the launcher view's damage as a share of the full "
          "view, for `eink.damage` **regions** (diff of what the last frame drew; the software window honours "
          "the dirty rectangle) and **full** (the default and the previous behaviour: the whole view on every change).")
        w("")
        if os.path.exists(frames_tsv):
            rows = {}
            for line in open(frames_tsv).read().splitlines()[1:]:
                p = line.split("\t")
                if len(p) >= 6:
                    rows.setdefault(p[0], {})[p[1]] = p
            budget = {"openSearch": "<= 2", "keystroke": "1", "argumentKeystroke": "1", "volumeSelect": "1",
                      "homeFromSearch": "1", "launch": "0"}
            w("| Interaction | budget | frames regions (med/max) | damage regions | frames full (med/max) | damage full |")
            w("| --- | ---: | ---: | ---: | ---: | ---: |")
            for k, v in rows.items():
                r, f = v.get("regions"), v.get("full")
                cell = lambda x: f"{x[3]} / {x[4]}" if x else "–"
                dmg = lambda x: f"{x[5]}%" if x else "–"
                w(f"| {k} | {budget.get(k, '')} | {cell(r)} | {dmg(r)} | {cell(f)} | {dmg(f)} |")
            w("")
        fr = sorted(k for k in metrics if k.startswith("InteractionBenchmark.") and k.endswith("framesCount.maximum"))
        if fr:
            w("Macrobenchmark (`tachyon.frame` slices per measured interaction, release-like build, max over iterations; "
              "`partialDraws` = launcher draws with a partial dirty rectangle):")
            w("")
            w("| Benchmark | frames max | frames median | view draws max | partial draws median |")
            w("| --- | ---: | ---: | ---: | ---: |")
            for k in fr:
                t = k.split(".")[1]
                base = f"InteractionBenchmark.{t}"
                w(f"| {t} | {fmt(metrics.get(k))} | {fmt(metrics.get(base + '.framesCount.median'))} | "
                  f"{fmt(metrics.get(base + '.viewDrawsCount.maximum'))} | {fmt(metrics.get(base + '.partialDrawsCount.median'))} |")
            w("")

    if any(k.startswith("baseline.") or k.startswith("BaselineLauncherBenchmark.") for k in metrics):
        w("## Tachyon vs Olauncher (emulator, median ms)")
        w("")
        verify = os.path.join(a.run_dir, "baseline-verify.txt")
        if os.path.exists(verify):
            w("Baseline APK: " + open(verify).read().strip())
            w("")
        w("| Measurement | method | Tachyon | n | Olauncher | n |")
        w("| --- | --- | ---: | ---: | ---: | ---: |")
        for kind, label in (("cold", "cold start (HOME intent, process killed)"), ("warm", "warm start (activity recreated)"),
                            ("hot", "HOME from another app (hot)")):
            pm, om = metrics.get(f"baseline.adb.tachyon.{kind}.median"), metrics.get(f"baseline.adb.olauncher.{kind}.median")
            if pm is not None or om is not None:
                w(f"| {label} | `am start -W` TotalTime, interleaved | {fmt(pm)} | {fmt(metrics.get(f'baseline.adb.tachyon.{kind}.n'))} | "
                  f"{fmt(om)} | {fmt(metrics.get(f'baseline.adb.olauncher.{kind}.n'))} |")
        for test, m, label in (("cold", "timeToDisplayFirstMs", "cold start"), ("warm", "timeToDisplayFirstMs", "warm start"),
                               ("hot", "timeToDisplayFirstMs", "hot start (HOME intent)"),
                               ("homeKeyFromApp", "homeLaunchingFirstMs", "real HOME key from Settings"),
                               ("searchToLaunch", "targetLaunchingFirstMs", "swipe up, type \"sett\" -> Settings first frame")):
            p = f"BaselineLauncherBenchmark.{test}[tachyon].{m}"
            o = f"BaselineLauncherBenchmark.{test}[olauncher].{m}"
            if f"{p}.median" in metrics or f"{o}.median" in metrics:
                w(f"| {label} | Macrobenchmark `launching:` slice, Full | {fmt(metrics.get(p + '.median'))} | {fmt(metrics.get(p + '.n'))} | "
                  f"{fmt(metrics.get(o + '.median'))} | {fmt(metrics.get(o + '.n'))} |")
        w("")
        w("Caveats: emulator (swiftshader, this workstation's CPU), not the Palma's e-ink panel; both compiled with "
          "`speed` for these runs (Olauncher is not profileable, so it has no Baseline Profile mode and no in-app trace "
          "sections or frame counts); Olauncher draws a wallpaper and uses AndroidX/AppCompat views, Tachyon a software "
          "window; the `launching:` slice ends at the first frame the system sees, not at the panel. Search launch: "
          "Olauncher launches the unique match by itself, Tachyon on Enter, so Tachyon's number includes one more key.")
        w("")

    if any(k.startswith("RenderModeBenchmark.") for k in metrics):
        w("## Renderer A/B (`home.renderer`, trace-only metrics, median ms)")
        w("")
        w("window = software window (default), layer = hardware window + CPU layer, gpu = plain hardware. "
          "launching = system intent → first frame; keyToDraw ends when the launcher's onDraw returns "
          "(the RenderThread work of layer/gpu comes after it: renderThread is the sum for the 3 keystrokes).")
        w("")
        modes = ["window", "layer", "gpu"]
        rows = [("cold start: launching", "coldStart", "launchingFirstMs"),
                ("cold start: first doFrame", "coldStart", "firstDoFrameFirstMs"),
                ("HOME from app: launching", "homeFromApp", "launchingFirstMs"),
                ("HOME from app: homeResume", "homeFromApp", "homeResumeFirstMs"),
                ("typing: keyToDraw avg", "typeObs", "keyToDrawAvgAverageMs"),
                ("typing: main-thread doFrame avg", "typeObs", "doFrameAvgAverageMs"),
                ("typing: RenderThread sum (3 keys)", "typeObs", "renderThreadSumMs"),
                ("typing: view draws (3 keys)", "typeObs", "viewDrawsCount")]
        w("| Metric | " + " | ".join(modes) + " |")
        w("| --- | " + " | ".join("---:" for _ in modes) + " |")
        for label, test, m in rows:
            w(f"| {label} | " + " | ".join(fmt(metrics.get(f"RenderModeBenchmark.{test}[{r}].{m}.median")) for r in modes) + " |")
        w("")

    other = [(k, v) for k, v in sorted(metrics.items()) if k.split(".")[0] in ("adb", "apk", "mem", "tests", "frames", "damage")]
    if other:
        w("## Size, memory, adb timings, tests")
        w("")
        w("| Metric | Value |")
        w("| --- | ---: |")
        for k, v in other:
            w(f"| {k} | {fmt(v)} |")
        w("")

    jmh = load_jmh(os.path.join(a.run_dir, "jmh.csv"))
    if jmh:
        w("## Core JMH (host JVM, µs/op; budgets enforced by scripts/bench-core.sh)")
        w("")
        w("| Benchmark | Params | Score | Unit |")
        w("| --- | --- | ---: | --- |")
        for name, params, score, unit in sorted(jmh):
            w(f"| {name} | {params} | {fmt(score)} | {unit} |")
        w("")

    w("## Budgets")
    w("")
    w("| Metric | Value | Budget | Result |")
    w("| --- | ---: | ---: | --- |")
    for key, v, b, st in checks:
        bound = " ".join(f"{k} {fmt(x)}" for k, x in b.items() if k in ("min", "max"))
        w(f"| `{key}` | {fmt(v)} | {bound} | {st} |")
    w("")

    inapp = os.path.join(a.run_dir, "inapp.txt")
    if os.path.exists(inapp):
        w("## In-app recorder (`> perf` / `dumpsys activity`), after the benchmarks")
        w("")
        w("```")
        with open(inapp) as f:
            w(f.read().rstrip())
        w("```")
        w("")

    if a.notes and os.path.exists(a.notes):
        with open(a.notes) as f:
            text = f.read()
        # Only the part of the notes file after the marker (docs/performance.md keeps the
        # measured changes and remaining hotspots there).
        marker = "<!-- report:start -->"
        if marker in text:
            w(text.split(marker, 1)[1].strip())
        w("")

    with open(a.report, "w") as f:
        f.write("\n".join(L) + "\n")

    # ------------------------------------------------------------------ history (long format)
    new = not os.path.exists(a.history)
    with open(a.history, "a", newline="") as f:
        wr = csv.writer(f)
        if new:
            wr.writerow(["date", "sha", "target", "metric", "value", "budget_min", "budget_max", "status"])
        budgeted = {c[0]: c for c in checks}
        for k in sorted(set(metrics) | set(budgeted)):
            if k.endswith(".n") or k.endswith(".minimum") or k.endswith(".maximum"):
                continue
            v = metrics.get(k)
            b = budgets.get(k, {})
            st = budgeted[k][3] if k in budgeted else ""
            wr.writerow([a.date, a.sha, a.target, k, "" if v is None else f"{v:.4g}",
                         b.get("min", ""), b.get("max", ""), st])

    print(f"report: {a.report}")
    for key, v, b, st in checks:
        if st not in ("ok", "skipped"):
            print(f"  VIOLATION {key} = {fmt(v)} (budget {b})")
    for s in failed_steps:
        print(f"  STEP FAILED {s[0]}: {s[2] if len(s) > 2 else ''}")
    print(f"{verdict}: {violations} budget violation(s), {len(failed_steps)} failed step(s)")
    return 0 if verdict == "PASS" else 1


if __name__ == "__main__":
    sys.exit(main())
