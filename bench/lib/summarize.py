"""Summarize one session: results/<session>.jsonl -> summary-<session>.md, .csv, .html (self-contained).

Statistics per (launcher, metric, animation scale) over rows with status ok: n, median, IQR
(q1..q3), p90, min/max, and a bootstrap 95% CI for the median (5000 resamples, fixed seed).
Rows with status invalid/failed/wrong_app are never dropped silently: they are counted and listed.

Re-classification on load (so old sessions are cut the same way as new ones; research action plan
section 6): a HOME row whose system launch kind is not `hot` is `invalid` (full-1 recorded 130 warm
returns as ok); a search row that failed with another app on top (not the launcher, not the target)
is `wrong_app` (full-1/full-2 recorded MinimalSF's launch of `bench.stub.s053` on q3 as a plain failure).
A `wrong_app` row whose wrong launch followed a scripted submit (Enter / IME action / result tap: `wrong_after_input`
`submit:N`) becomes `wrong_on_submit`: the harness pressed Enter on a row that was not the target because the launcher
did not offer it, the same situation a tap adapter records as "no launch"; only a wrong launch after a typed key (the
launcher auto-launched by itself) stays `wrong_app` and is ranked below no launch.
Derived on load: `search_open_input_to_ready_ms` (finger-down of the first open input to the keyboard at rest; the
headline open metric; multi-input opens are `na`: scripted pauses between their inputs are harness time).
The summary leads with a headline (search steps and decisive input to frame, outcome counts with wrong
launches as a cost; HOME tie groups), then a HOME report (median [CI], p90, tie groups, rows above the
HOME load gate) and within-round paired differences (session drift cancels inside a round).
Usage: python3 -I lib/summarize.py results/<session>.jsonl
"""
import csv
import html
import json
import random
import re
import statistics
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from common import percentile  # noqa: E402

HIGHER_IS_BETTER = {"scroll_frames", "scroll_frames_per_fling"}
REPORTABLE_MIN_SUCCESS = 0.8
WRONG_RATE_RANK = 0.10  # headline: a launcher with WRONG APP (auto-launch) on >= this share of attempts sorts below the rest  # a cell with fewer ok rows than this share of its attempts is shown, but marked not reportable
HIGH_LOAD = 10.0  # host load1 above this marks a row as "high host load" for the sensitivity check
# metrics that get a pairwise "difference to tachyon" table (bootstrap CI of the median difference)
PAIRWISE = ["home_first_frame_ms", "home_settled_ms", "cold_start_total_ms", "warm_start_total_ms", "hot_start_total_ms",
            "search_input_to_intent_ms", "search_decisive_input_to_frame_ms", "search_open_input_to_ready_ms",
            "search_open_to_ready_ms", "mem_pss_kb",
            "mem_pss_plus_swap_kb"]
REFERENCE = "tachyon"
# wrong launches re-classified from the top activity (older harness revisions recorded no wrong_after_input):
# the cause where other evidence settles it
RECLASS_CAUSE = {("kvaesitso", "q1"): ("submit:?", "adapter artifact: the old Kvaesitso adapter typed the query twice "
                                                   "('zenizeni') and pressed Enter (changes.md item 3)"),
                 ("minimalsf", "q3"): ("key:2", "auto-launch at key 2, confirmed with a trace in changes-1")}
SLOW_HOME_MS = 40.0  # home-tail plan: a HOME return with first frame over 40 ms is a tail row (host-memory columns split on it)
HOME_GATE_DEFAULT = 4.0  # HOME rows above this host load1 are flagged (sessions before --home-load-gate: this value)
QUERY_TITLES = {"q1": "q1 'zeni' -> Zenith Journal (unique first letter; collides with Tachyon's 'zen' alias)",
                "q2": "q2 'sumo' -> Sumo Scores (shared prefix)", "q3": "q3 'orre' -> Quiet Orrery (second word)",
                "q4": "q4 'jasm' -> Jasmine Ledger (clean shared prefix)", "q5": "q5 'vk' -> Viking Kettle (acronym)",
                "q6": "q6 'mqrlin' -> Marlin Ferry (one typo)"}
MODE_TITLES = {"soft": "soft keyboard", "warm": "warm target"}


def query_title(v):
    base, _, mode = v.partition("-")
    return QUERY_TITLES.get(base, base) + (f", {MODE_TITLES.get(mode, mode)}" if mode else "")
METRIC_ORDER = [
    ("home_first_frame_ms", "HOME from app: key to launcher first frame", "ms"),
    ("home_settled_ms", "HOME from app: key to transition finished", "ms"),
    ("cold_start_total_ms", "Cold start (am start -W TotalTime)", "ms"),
    ("cold_start_wait_ms", "Cold start (am start -W WaitTime)", "ms"),
    ("warm_start_total_ms", "Warm start, activity re-created (TotalTime)", "ms"),
    ("warm_start_wait_ms", "Warm start, activity re-created (WaitTime)", "ms"),
    ("hot_start_total_ms", "Hot start, HOME intent (TotalTime)", "ms"),
    ("hot_start_wait_ms", "Hot start, HOME intent (WaitTime)", "ms"),
    ("search_user_steps", "Search: user steps until launch", "steps"),
    ("search_decisive_input_to_frame_ms", "Search: decisive input (last key/tap) to target first frame", "ms"),
    ("search_input_to_intent_ms", "Search: decisive input to launch intent (the launcher's own latency)", "ms"),
    ("search_open_input_to_ready_ms", "Search: finger-down of the open input to soft keyboard at rest (single-input opens)", "ms"),
    ("search_open_to_ready_ms", "Search: end of the open gesture to soft keyboard at rest (signed: negative = keyboard "
     "requested during the swipe; depends on the scripted swipe length, not comparable across launchers)", "ms"),
    ("search_to_app_ms", "Search: first key to target first frame (derived: includes ~160 ms/key typing and scripted pauses)", "ms"),
    ("search_to_app_ex_wait_ms", "Search: first key to target first frame, scripted pauses removed (derived)", "ms"),
    ("search_key_to_intent_ms", "Search: first key to launch intent (derived: includes typing cadence)", "ms"),
    ("scroll_deadline_missed_pct", "App list fling: frames that missed their deadline (framestats)", "%"),
    ("scroll_janky_pct", "App list fling: janky frames (gfxinfo 'Janky frames')", "%"),
    ("scroll_janky_legacy_pct", "App list fling: janky frames, legacy heuristic", "%"),
    ("scroll_frames_per_fling", "App list fling: frames rendered per fling (higher = longer/smoother fling)", "frames"),
    ("scroll_frame_p50_ms", "App list fling: p50 frame time", "ms"),
    ("scroll_frame_p90_ms", "App list fling: p90 frame time", "ms"),
    ("scroll_frame_p99_ms", "App list fling: p99 frame time", "ms"),
    ("scroll_frames", "App list fling: frames rendered (more = smoother/longer fling)", "frames"),
    ("mem_pss_kb", "Memory after idle on Home: PSS", "kB"),
    ("mem_rss_kb", "Memory after idle on Home: RSS", "kB"),
    ("mem_swap_pss_kb", "Memory after idle on Home: swapped PSS (zram)", "kB"),
    ("mem_pss_plus_swap_kb", "Memory after idle on Home: PSS + swapped PSS", "kB"),
    ("mem_java_heap_kb", "Memory after idle: Java heap (App Summary)", "kB"),
    ("mem_native_heap_kb", "Memory after idle: native heap (App Summary)", "kB"),
    ("mem_gpu_mtrack_kb", "Memory after idle: EGL + GL mtrack + Gfx dev", "kB"),
    ("mem_so_mmap_kb", "Memory after idle: .so mappings PSS", "kB"),
    ("bg_running_services", "Background: running services", "count"),
    ("bg_alarms", "Background: alarms registered", "count"),
    ("bg_jobs", "Background: jobs scheduled", "count"),
    ("bg_open_sockets", "Background: open sockets", "count"),
    ("apk_bytes", "APK size", "bytes"),
    ("install_code_kb", "Installed code incl. compiled (du)", "kB"),
    ("install_data_kb", "App data after the run (du)", "kB"),
]


def boot_ci(vals, iters=5000, seed=1):
    if len(vals) < 2:
        return (None, None)
    rnd = random.Random(seed)
    meds = sorted(statistics.median(rnd.choices(vals, k=len(vals))) for _ in range(iters))
    return meds[int(0.025 * iters)], meds[int(0.975 * iters) - 1]


def mkey(r):
    """Metric key: search rows of queries other than q1 get a suffix (q1 keeps the plain name, as before v4)."""
    v = r.get("variant")
    return r["metric"] + (f"@{v}" if v and v != "q1" else "")


def load(path):
    rows, meta, launchers, sessions = [], {}, {}, []
    for line in open(path):
        r = json.loads(line)
        if r["type"] == "result":
            rows.append(r)
        elif r["type"] == "session":
            if not meta:
                meta = r
            sessions.append(r)
        elif r["type"] == "launcher":
            launchers.setdefault(r["id"], r)
        elif r["type"] == "end":
            meta.setdefault("end", r)
        elif r["type"] == "host_regime":
            meta.setdefault("host_regime_checks", []).append(r)
    meta["all_sessions"] = sessions
    reclassify(rows, meta)
    return rows, meta, launchers


def reclassify(rows, meta):
    """Apply today's status rules to rows written by older harness revisions (counted in meta["reclassified"])."""
    tpk = {}
    for x in meta.get("all_sessions", []) or [meta]:
        for t in (x.get("search") or {}).get("targets") or []:
            tpk[t["id"]] = t["package"]
    n_home = n_wrong = 0
    # older HOME rows carry the launch kind only on home_first_frame_ms: the other metrics of the same attempt
    # (same session, launcher, scale, round and run number) inherit it
    akey = lambda r: (r["session"], r["launcher"]["id"], r["anim_scale"], r.get("round"), r.get("run"))
    kinds = {akey(r): (r.get("extra") or {}).get("launch_kind") for r in rows if r["metric"] == "home_first_frame_ms"}
    for r in rows:
        e = r.get("extra") or {}
        kind = e.get("launch_kind") or (kinds.get(akey(r)) if r["metric"].startswith("home_") else None)
        if r["metric"].startswith("home_") and r["status"] == "ok" and kind not in (None, "hot"):
            r["status"] = "invalid"
            r["reason"] = f"launch kind {kind}, expected hot (re-classified by the summarizer)"
            n_home += 1
        elif r.get("group") == "search" and r["status"] == "failed" and (r.get("reason") or "").startswith("target not launched"):
            m = re.search(r"top=([\w.]+)", r["reason"])
            top = m.group(1) if m else None
            own = r["launcher"].get("package")
            if top and top not in (own, tpk.get(e.get("query_id") or "q1"), "None") and "start=False" in r["reason"]:
                r["status"] = "wrong_app"
                e["wrong_package"] = top
                r["reason"] = f"wrong app launched: {top} (re-classified from the top activity after the run)"
                n_wrong += 1
    n_sub = 0
    for r in rows:
        e = r.get("extra") or {}
        if r["status"] != "wrong_app":
            continue
        cause = e.get("wrong_after_input")
        if cause is None:  # re-classified from the top activity: the cause was not recorded; known cases
            cause = RECLASS_CAUSE.get((r["launcher"]["id"], e.get("query_id") or r.get("variant") or "q1"))
            e["wrong_cause_note"] = "cause not recorded by that harness revision" if cause is None else cause[1]
            r["reason"] = (r.get("reason") or "") + f" [{e['wrong_cause_note']}]"
            cause = cause[0] if cause else None
        if cause and cause.startswith("submit"):
            r["status"] = "wrong_on_submit"
            n_sub += 1
    derived = []
    for r in rows:
        if r["metric"] != "search_open_to_ready_ms":
            continue
        e = r.get("extra") or {}
        d = dict(r, metric="search_open_input_to_ready_ms", extra=e)
        if r["status"] == "ok":
            if e.get("open_inputs") == 1 and e.get("from_first_open_input_ms") is not None:
                d["value"] = e["from_first_open_input_ms"]
            else:
                d.update(value=None, status="na", reason=f"multi-input open ({e.get('open_inputs')} inputs, scripted pauses "
                                                         "between them): not comparable; see the end-of-gesture metric")
        derived.append(d)
    rows += derived
    meta["reclassified"] = {"home_not_hot_to_invalid": n_home, "search_failed_to_wrong_app": n_wrong,
                            "wrong_app_to_wrong_on_submit": n_sub}


def aggregate(rows):
    groups = {}
    for r in rows:
        k = (r["launcher"]["id"], mkey(r), r["anim_scale"])
        groups.setdefault(k, []).append(r)
    stats = []
    for (lid, m, anim), allrs in groups.items():
        warm = [r for r in allrs if r["status"] == "warmup"]
        rs = [r for r in allrs if r["status"] != "warmup"]
        if not rs:
            continue
        okr = [r for r in rs if r["status"] == "ok" and r["value"] is not None]
        ok = [r["value"] for r in okr]
        bad = [r for r in rs if r["status"] in ("invalid", "failed", "wrong_app", "wrong_on_submit")]
        na = [r for r in rs if r["status"] == "na"]
        s = {"launcher": lid, "metric": m, "anim": anim, "n": len(ok), "attempts": len(rs), "warmup": len(warm),
             "values": ok, "sessions": sorted({r["session"] for r in rs}), "revs": sorted({r.get("harness_rev", "")[:8] for r in rs}),
             "ok_low_load": [r["value"] for r in okr if (r.get("host_load1") or 0) <= HIGH_LOAD],
             "invalid": sum(r["status"] == "invalid" for r in rs), "failed": sum(r["status"] == "failed" for r in rs),
             "wrong_app": sum(r["status"] == "wrong_app" for r in rs),
             "wrong_on_submit": sum(r["status"] == "wrong_on_submit" for r in rs),
             "wrong_packages": sorted({(r.get("extra") or {}).get("wrong_package") or "?" for r in rs
                                     if r["status"] in ("wrong_app", "wrong_on_submit")}),
             "by_round": {}, "ok_rows": okr, "warm_rows": warm, "all_rows": rs,
             "na": bool(na) and not ok, "na_reason": na[0]["reason"] if na else None,
             "version": rs[0]["launcher"].get("versionName"), "unit": rs[0]["unit"],
             "fail_reasons": sorted({r["reason"] or "" for r in bad})}
        for r in okr:
            s["by_round"].setdefault((r["session"], r.get("round")), []).append(r["value"])
        inv = [r["value"] for r in rs if r["status"] == "invalid" and r["value"] is not None]
        s["invalid_median"] = statistics.median(inv) if inv else None
        if ok:
            s.update(median=statistics.median(ok), q1=percentile(ok, 25), q3=percentile(ok, 75), p90=percentile(ok, 90),
                     min=min(ok), max=max(ok))
            s["iqr"] = s["q3"] - s["q1"]
            s["ci_lo"], s["ci_hi"] = boot_ci(ok)
            # outliers (Tukey fences) are logged, never removed
            lo, hi = s["q1"] - 1.5 * s["iqr"], s["q3"] + 1.5 * s["iqr"]
            s["outliers"] = [v for v in ok if v < lo or v > hi]
        s["reportable"] = bool(ok) and (s["n"] / s["attempts"] >= REPORTABLE_MIN_SUCCESS)
        stats.append(s)
    return stats


def diff_ci(a, b, iters=5000, seed=7):
    """Bootstrap 95% CI of median(a) - median(b) (independent resamples)."""
    if len(a) < 2 or len(b) < 2:
        return None, None, None
    rnd = random.Random(seed)
    d = sorted(statistics.median(rnd.choices(a, k=len(a))) - statistics.median(rnd.choices(b, k=len(b))) for _ in range(iters))
    return statistics.median(a) - statistics.median(b), d[int(0.025 * iters)], d[int(0.975 * iters) - 1]


def diff_ci_rounds(sa, sb, iters=5000, seed=11):
    """Round-clustered, paired bootstrap 95% CI of median(a) - median(b): resample whole rounds (the
    (session, round) blocks both launchers ran), pool each launcher's rows of the drawn rounds, take the
    difference of medians. Rows of one block are not independent (block-level drift: home-n200 Tachyon rounds
    1-3 against 4-10), so resampling rows gives CIs that are too narrow. Falls back to rows when fewer than
    3 shared rounds exist."""
    keys = sorted(set(sa["by_round"]) & set(sb["by_round"]), key=lambda k: (k[0], k[1] or 0))
    if len(keys) < 3:
        return diff_ci(sa["values"], sb["values"])
    rnd = random.Random(seed)
    d = []
    for _ in range(iters):
        pick = rnd.choices(keys, k=len(keys))
        a = [v for k in pick for v in sa["by_round"][k]]
        b = [v for k in pick for v in sb["by_round"][k]]
        d.append(statistics.median(a) - statistics.median(b))
    d.sort()
    return statistics.median(sa["values"]) - statistics.median(sb["values"]), d[int(0.025 * iters)], d[int(0.975 * iters) - 1]


def tie_groups(cells, anim):
    """Tie groups instead of a rank: sort by median; a group's leader is the fastest launcher not yet
    grouped, and the group holds every remaining launcher whose round-clustered bootstrap 95% CI of the
    median difference to that leader (diff_ci_rounds) includes 0. "Tied" means not separable at this
    design's resolution (the CI half-width, shown per row), not equal. Returns [(letter, leader, [(lid, s, d, lo, hi)])]."""
    order = sorted([(lid, s) for lid, s in cells if s and s["n"] >= 2 and s["reportable"]], key=lambda x: x[1]["median"])
    groups, left, k = [], list(order), 0
    while left:
        lead_id, lead = left[0]
        mem, rest = [(lead_id, lead, 0.0, 0.0, 0.0)], []
        for lid, s in left[1:]:
            d, lo, hi = diff_ci_rounds(s, lead)
            (mem if lo <= 0 <= hi else rest).append((lid, s, d, lo, hi) if lo <= 0 <= hi else (lid, s))
        groups.append((chr(ord("A") + k), lead_id, mem))
        left, k = rest, k + 1
    return groups


def home_gate_of(meta):
    return ((meta.get("load_gate") or {}).get("home_threshold")) or HOME_GATE_DEFAULT


def home_report(ids, anims, by, meta):
    gate = home_gate_of(meta)
    md = ["", "## HOME report: medians with 95% CIs, tie groups, p90 (hot returns only)", "",
          "Launchers are grouped, not ranked: group A holds the fastest launcher and every launcher whose round-clustered "
          "bootstrap 95% CI of the median difference to it includes 0 (whole rounds are resampled, so block-to-block drift "
          "counts); group B starts at the fastest launcher left, and so on. A group means *not separable at this resolution*: "
          "`resolution` is the CI half-width, and a true difference of about 1.4x that is what this design would detect "
          "80 % of the time. Only rows with "
          "system launch kind `hot` count (a warm or cold return is `invalid`). "
          f"Rows recorded with host load1 above the HOME load gate ({gate:g}) are flagged; `median <= gate` repeats the median "
          "without them.", ""]
    for m in ("home_first_frame_ms", "home_settled_ms"):
        for a in anims:
            cells = [(lid, by.get((lid, m, a))) for lid in ids]
            if not any(c for _, c in cells):
                continue
            md += [f"**`{m}`, anim {a}x**", "",
                   "| group | launcher | median [95% CI] | diff to group leader [CI] | resolution (+/-) | p90 | n | not hot (invalid) | rows above gate | median <= gate (n) |",
                   "| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |"]
            for letter, lead, mem in tie_groups(cells, a):
                for i, (lid, s, d, lo, hi) in enumerate(mem):
                    lowv = [r["value"] for r in s["ok_rows"] if (r.get("host_load1") or 0) <= gate]
                    above = s["n"] - len(lowv)
                    md.append(f"| {letter if i == 0 else ''} | {lid} | **{fmt(s['median'])}** [{fmt(s['ci_lo'])}-{fmt(s['ci_hi'])}] | "
                              + ("leader" if i == 0 else f"{d:+.1f} [{lo:+.1f}, {hi:+.1f}]")
                              + (" | -" if i == 0 else f" | {(hi - lo) / 2:.1f}")
                              + f" | {fmt(s['p90'])} | {s['n']} | {s['invalid']} | {above} | "
                              + (f"{fmt(statistics.median(lowv))} ({len(lowv)})" if lowv else "-") + " |")
            md.append("")
    return md


def _med(v):
    v = [x for x in v if x is not None]
    return statistics.median(v) if v else None


def host_columns(s):
    """Summary columns for the home-tail measurement fields (all None for rows without them, e.g. older sessions):
    window format, SurfaceFlinger buffers of the launcher, per-return host deltas (extra.host) and per-block host
    state (extra.host.block). The slow/fast split (first frame > SLOW_HOME_MS) applies to home_first_frame_ms."""
    out = {}
    allr = s.get("all_rows", []) + s.get("warm_rows", [])
    fm = sorted({str(((r.get("extra") or {}).get("window") or {}).get("fmt")) for r in allr
                 if ((r.get("extra") or {}).get("window") or {}).get("fmt")})
    out["window_fmt"] = fm
    sf = set()
    for r in allr:
        for e in (((r.get("extra") or {}).get("sf_buffers") or {}).get("launcher_entries") or []):
            sf.add(f"{e.get('w')}x{e.get('h')} {e.get('format_name') or e.get('format')} usage {e.get('usage')}")
    out["sf_launcher_buffers"] = sorted(sf)
    out["n_traces_saved"] = sum(1 for r in allr if (r.get("extra") or {}).get("trace_file"))
    hr = [r for r in s.get("ok_rows", []) if ((r.get("extra") or {}).get("host") or {}).get("emu_majflt") is not None]
    out["n_host"] = len(hr)
    if not hr:
        return out
    H = lambda r: r["extra"]["host"]
    B = lambda r: H(r).get("block") or {}
    mj = [H(r)["emu_majflt"] for r in hr]
    out.update(host_majflt_median=statistics.median(mj), host_majflt_p90=percentile(mj, 90), host_majflt_max=max(mj),
               host_minflt_median=_med([H(r).get("emu_minflt") for r in hr]),
               host_psi_mem_some_ms_median=_med([H(r).get("psi_mem_some_ms") for r in hr]),
               host_psi_mem_some_ms_max=max([H(r).get("psi_mem_some_ms") or 0 for r in hr]),
               host_psi_io_some_ms_median=_med([H(r).get("psi_io_some_ms") for r in hr]),
               host_psi_io_some_ms_max=max([H(r).get("psi_io_some_ms") or 0 for r in hr]))
    if s["metric"].split("@")[0] == "home_first_frame_ms":
        slow = [r for r in hr if r["value"] > SLOW_HOME_MS]
        fast = [r for r in hr if r["value"] <= SLOW_HOME_MS]
        out.update(n_slow_host=len(slow), host_majflt_median_slow=_med([H(r)["emu_majflt"] for r in slow]),
                   host_majflt_median_fast=_med([H(r)["emu_majflt"] for r in fast]),
                   host_psi_mem_some_ms_median_slow=_med([H(r).get("psi_mem_some_ms") for r in slow]),
                   host_psi_mem_some_ms_median_fast=_med([H(r).get("psi_mem_some_ms") for r in fast]))
    sw = [B(r).get("emu_vmswap_kb") for r in hr if B(r).get("emu_vmswap_kb") is not None]
    rss = [B(r).get("emu_vmrss_kb") for r in hr if B(r).get("emu_vmrss_kb") is not None]
    av = [B(r).get("mem_available_kb") for r in hr if B(r).get("mem_available_kb") is not None]
    out.update(emu_vmswap_mb_median=round(statistics.median(sw) / 1024, 1) if sw else None,
               emu_vmswap_mb_max=round(max(sw) / 1024, 1) if sw else None,
               emu_vmrss_mb_median=round(statistics.median(rss) / 1024, 1) if rss else None,
               host_memavail_mb_min=round(min(av) / 1024, 1) if av else None,
               n_regime_violation=sum(1 for r in hr if B(r).get("regime_ok") is False))
    return out


HOST_COLS = ["window_fmt", "sf_launcher_buffers", "n_traces_saved", "n_host", "host_majflt_median", "host_majflt_p90",
             "host_majflt_max", "host_minflt_median", "n_slow_host", "host_majflt_median_slow", "host_majflt_median_fast",
             "host_psi_mem_some_ms_median", "host_psi_mem_some_ms_max", "host_psi_mem_some_ms_median_slow",
             "host_psi_mem_some_ms_median_fast", "host_psi_io_some_ms_median", "host_psi_io_some_ms_max",
             "emu_vmswap_mb_median", "emu_vmswap_mb_max", "emu_vmrss_mb_median", "host_memavail_mb_min", "n_regime_violation"]


def host_report(ids, anims, by, meta):
    """Markdown section: host memory per HOME return (home-tail experiment plan, harness changes 1-5)."""
    md = ["", "## Host memory per HOME return (emulator process faults, host PSI; home-tail plan)", "",
          "Per return: the emulator process's major page faults and the host's PSI stall time (memory, io: `some`) "
          "between just before the HOME key and the end of the trace window (about 1.5 s). Per block: emulator VmSwap and "
          f"VmRSS, host MemAvailable. `slow` = first frame > {SLOW_HOME_MS:g} ms. Window format from `dumpsys window`.", ""]
    for x in meta.get("host_regime_checks", []):
        md.append(f"- Host regime {x.get('regime')} check ({'before round 1' if x.get('final') else 'before start'}): "
                  + ("passed" if x.get("passed") else f"FAILED {x.get('failed')}")
                  + (f"; idle window {x['idle']}" if x.get("idle") else ""))
    md += ["", "| anim | launcher | n | majflt median / p90 / max | majflt slow vs fast (n slow) | PSI mem some ms median (slow vs fast) "
           "| PSI io some ms median / max | VmSwap MB median / max | VmRSS MB | MemAvailable MB min | regime violations | window fmt | SF launcher buffers |",
           "| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |"]
    for a in anims:
        for lid in ids:
            s = by.get((lid, "home_first_frame_ms", a))
            if not s:
                continue
            h = s.get("host") or {}
            if not h.get("n_host") and not h.get("window_fmt"):
                continue
            md.append(f"| {a} | {lid} | {h.get('n_host', 0)} | {fmt(h.get('host_majflt_median'))} / {fmt(h.get('host_majflt_p90'))} / "
                      f"{fmt(h.get('host_majflt_max'))} | {fmt(h.get('host_majflt_median_slow'))} vs {fmt(h.get('host_majflt_median_fast'))} "
                      f"({h.get('n_slow_host', '-')}) | {fmt(h.get('host_psi_mem_some_ms_median'))} ({fmt(h.get('host_psi_mem_some_ms_median_slow'))} vs "
                      f"{fmt(h.get('host_psi_mem_some_ms_median_fast'))}) | {fmt(h.get('host_psi_io_some_ms_median'))} / {fmt(h.get('host_psi_io_some_ms_max'))} | "
                      f"{fmt(h.get('emu_vmswap_mb_median'))} / {fmt(h.get('emu_vmswap_mb_max'))} | {fmt(h.get('emu_vmrss_mb_median'))} | "
                      f"{fmt(h.get('host_memavail_mb_min'))} | {h.get('n_regime_violation', '-')} | {', '.join(h.get('window_fmt') or []) or '-'} | "
                      f"{'; '.join(h.get('sf_launcher_buffers') or []) or '-'} |")
    md.append("")
    return md


def round_diffs(s, r0):
    """Within-round paired differences: per (session, round) where both have ok rows, median(launcher) -
    median(reference) of that round's block. Blocks of one round run minutes apart, so slow drift cancels."""
    ds = []
    for k, v in sorted(s["by_round"].items(), key=lambda x: (x[0][0], x[0][1] or 0)):
        if k in r0["by_round"] and v and r0["by_round"][k]:
            ds.append(statistics.median(v) - statistics.median(r0["by_round"][k]))
    return ds


def paired_report(ids, anims, by, metric_defs):
    md = ["", f"## Within-round paired differences to {REFERENCE} (session drift control)", "",
          f"Per round, the median of the launcher's block minus the median of {REFERENCE}'s block at the same animation "
          "scale; then the median, range and sign count of those per-round differences. Drift between rounds or sessions "
          "(full-1 and full-2 differ by about 40 ms on one cell) moves both blocks of a round together and cancels here. "
          "`consistent` = every round has the same sign.", ""]
    for m in [d[0] for d in metric_defs if d[0].split("@")[0] in PAIRWISE]:
        m_anims = [a for a in anims if by.get((REFERENCE, m, a)) and by[(REFERENCE, m, a)]["n"] >= 2]
        lines = []
        for lid in ids:
            if lid == REFERENCE:
                continue
            cells = []
            for a in m_anims:
                s, r0 = by.get((lid, m, a)), by[(REFERENCE, m, a)]
                ds = round_diffs(s, r0) if s and s["n"] >= 2 and s["reportable"] else []
                if len(ds) < 2:
                    cells.append("")
                    continue
                pos = sum(d > 0 for d in ds)
                neg = sum(d < 0 for d in ds)
                tag = "consistent slower" if pos == len(ds) else "consistent faster" if neg == len(ds) else "mixed"
                cells.append(f"{statistics.median(ds):+.1f} ({min(ds):+.1f}..{max(ds):+.1f}; slower in {pos}/{len(ds)}) {tag}")
            if any(cells):
                lines.append(f"| {lid} | " + " | ".join(cells) + " |")
        if lines:
            md += [f"**{title_of(m)[0]}** (`{m}`)", "", "| launcher | " + " | ".join(f"anim {a}x" for a in m_anims) + " |",
                   "| --- |" + " --- |" * len(m_anims)] + lines + [""]
    return md


def outcome(s):
    if not s:
        return ""
    if s["na"]:
        return "n/a"
    bits = [f"ok {s['n']}/{s['attempts']}"]
    if s["failed"]:
        bits.append(f"no launch {s['failed']}")
    if s["wrong_app"]:
        bits.append(f"**WRONG APP {s['wrong_app']}** ({', '.join(s['wrong_packages'])})")
    if s.get("wrong_on_submit"):
        bits.append(f"wrong on Enter {s['wrong_on_submit']} ({', '.join(s['wrong_packages'])})")
    if s["invalid"]:
        bits.append(f"invalid {s['invalid']}")
    return ", ".join(bits)


def headline(ids, anims, by, stats, meta):
    md = ["## Headline", "",
          "Search is ranked by **user steps** and **decisive input to target first frame** (the last key or tap before the "
          "launch to the target's first frame: the launcher's latency plus the stub's own start). `first key to frame` is "
          "derived and mostly the harness's ~160 ms per key; it is shown last. Outcome counts every attempt: `no launch` = "
          "the target was never launched; **WRONG APP** = the launcher itself launched another app while the query was typed "
          "(auto-launch), which costs the user an app start, a HOME press and a retry (about 3 panel updates on e-ink), so it "
          "is worse than no launch; `wrong on Enter` = the target was not offered and the harness's scripted Enter / IME "
          "action ran the selected row (often a web search): ranked like no launch, because a tap adapter in the same "
          "situation records no launch. Sorted by: has ok runs, steps, WRONG APP rate >= 10 %, decisive input to frame. "
          "Soft variant: `open: finger-down to keyboard ready` is the open metric (single-input opens; multi-input opens "
          "are n/a); `from end of gesture` is signed and shown only to make the mid-swipe trigger visible. Cells: median [95% CI].", ""]
    variants = sorted({s["metric"].partition("@")[2] or "q1" for s in stats if s["metric"].startswith("search_user_steps")},
                      key=lambda v: (v.partition("-")[0], v))
    for v in variants:
        sfx = "" if v == "q1" else f"@{v}"
        md += [f"**{query_title(v)}**", "",
               "| launcher | " + " | ".join(f"steps {a}x" for a in anims) + " | " +
               " | ".join(f"decisive input to frame {a}x" for a in anims) + " | " +
               (" | ".join(f"open: finger-down to keyboard ready {a}x" for a in anims) + " | " +
                " | ".join(f"open: from end of gesture {a}x" for a in anims) + " | " if v.endswith("-soft") else "") +
               " | ".join(f"outcome {a}x" for a in anims) + " | " + " | ".join(f"first key to frame {a}x (derived)" for a in anims) + " |"]
        ncol = len(anims) * (4 + (2 if v.endswith("-soft") else 0))
        md.append("| --- |" + " --- |" * ncol)

        def key(lid):
            st = [by.get((lid, "search_user_steps" + sfx, a)) for a in anims]
            dd = [by.get((lid, "search_decisive_input_to_frame_ms" + sfx, a)) for a in anims]
            okc = [x for x in st if x and x["n"] and x["reportable"]]
            att = sum(x["attempts"] for x in st if x)
            wrong = sum(x["wrong_app"] for x in st if x)
            return (0 if okc else 1, min((x["median"] for x in okc), default=99),
                    1 if att and wrong / att >= WRONG_RATE_RANK else 0,
                    min((x["median"] for x in dd if x and x["n"]), default=1e9))
        for lid in sorted(ids, key=key):
            if not any(by.get((lid, "search_user_steps" + sfx, a)) for a in anims):
                continue

            def c(mname, a, ci=True):
                x = by.get((lid, mname + sfx, a))
                if not x or not x["n"]:
                    return "-"
                t = f"{fmt(x['median'])}" + (f" [{fmt(x['ci_lo'])}-{fmt(x['ci_hi'])}]" if ci else "")
                return t if x["reportable"] else f"({t}, not reportable)"
            cells = [c("search_user_steps", a, ci=False) for a in anims] + [c("search_decisive_input_to_frame_ms", a) for a in anims]
            if v.endswith("-soft"):
                cells += [c("search_open_input_to_ready_ms", a) if (by.get((lid, "search_open_input_to_ready_ms" + sfx, a)) or {}).get("n")
                          else ("n/a (multi-input open)" if (by.get((lid, "search_open_input_to_ready_ms" + sfx, a)) or {}).get("na") else "-")
                          for a in anims]
                cells += [c("search_open_to_ready_ms", a, ci=False) for a in anims]
            cells += [outcome(by.get((lid, "search_user_steps" + sfx, a))) for a in anims]
            cells += [c("search_to_app_ms", a, ci=False) for a in anims]
            md.append(f"| {lid} | " + " | ".join(cells) + " |")
        md.append("")
    if any(s["metric"] == "home_first_frame_ms" for s in stats):
        md += ["**HOME first frame (hot returns only): tie groups**", ""]
        for a in anims:
            cells = [(lid, by.get((lid, "home_first_frame_ms", a))) for lid in ids]
            gs = tie_groups(cells, a)
            if gs:
                md.append(f"- anim {a}x: " + "; ".join(
                    f"**{L}**: " + ", ".join(f"{lid} {fmt(s['median'])} (p90 {fmt(s['p90'])})" for lid, s, *_ in mem)
                    for L, _, mem in gs))
        md.append("")
    return md



def title_of(m):
    base, _, q = m.partition("@")
    for k, t, u in METRIC_ORDER:
        if k == base:
            return (t + (f" [{query_title(q)}]" if q else (" [q1 'zeni']" if base.startswith("search_") else ""))), u
    return m, ""


def fmt(v, unit=None):
    if v is None:
        return "-"
    if isinstance(v, float) and not v.is_integer():
        return f"{v:.1f}"
    return f"{int(v)}"


def main(argv):
    path = Path(argv[0])
    rows, meta, launchers = load(path)
    stats = aggregate(rows)
    sess = meta.get("session", path.stem)
    out = path.parent
    ids = list(launchers) or sorted({s["launcher"] for s in stats})
    anims = sorted({s["anim"] for s in stats})
    by = {(s["launcher"], s["metric"], s["anim"]): s for s in stats}
    present = {s["metric"] for s in stats}
    metric_defs = []
    for k, _, _ in METRIC_ORDER:
        for m in sorted(x for x in present if x == k or x.startswith(k + "@")):
            metric_defs.append((m, *title_of(m)))
    metric_defs += [(m, m, "") for m in sorted(present - {d[0] for d in metric_defs})]

    # ---- CSV
    cols = ["launcher", "version", "metric", "anim", "n", "attempts", "invalid", "failed", "warmup", "reportable", "median", "q1",
            "q3", "iqr", "p90", "min", "max", "ci_lo", "ci_hi", "median_low_load", "n_low_load", "unit", "na", "na_reason",
            "fail_reasons", "outliers", "sessions", "revs", "wrong_app", "wrong_on_submit", "wrong_packages", "n_above_home_gate",
            "median_home_gate"] + HOST_COLS
    hg = home_gate_of(meta)
    for s in stats:
        s["n_low_load"] = len(s["ok_low_load"])
        s["median_low_load"] = statistics.median(s["ok_low_load"]) if s["ok_low_load"] else None
        if s["metric"].startswith("home_"):
            low = [r["value"] for r in s["ok_rows"] if (r.get("host_load1") or 0) <= hg]
            s["n_above_home_gate"] = s["n"] - len(low)
            s["median_home_gate"] = statistics.median(low) if low else None
            s["host"] = host_columns(s)
            s.update(s["host"])
    with open(out / f"summary-{sess}.csv", "w", newline="") as f:
        w = csv.writer(f)
        w.writerow(cols)
        for s in sorted(stats, key=lambda s: (s["metric"], s["anim"], s["launcher"])):
            w.writerow([("; ".join(s.get(c) or []) if c in ("fail_reasons", "sessions", "revs", "wrong_packages", "window_fmt",
                                                             "sf_launcher_buffers") else
                         " ".join(fmt(v) for v in s.get(c) or []) if c == "outliers" else s.get(c)) for c in cols])

    # ---- Markdown
    dev = meta.get("device", {})
    hook = dev.get("hook", {})
    host = meta.get("host", {})
    md = [f"# Launcher benchmark: session {sess}", ""]
    md.append(f"- Device: {dev.get('model')} API {dev.get('api')} `{dev.get('fingerprint')}`")
    if hook.get("kind") == "emulator":
        md.append(f"- AVD: {hook.get('avd')}, {hook.get('cores')} cores, {hook.get('ram_mb')} MB, GPU `{hook.get('gpu_mode_cli') or hook.get('gpu_mode_config')}`, uptime at start {dev.get('uptime_s', 0) / 60:.1f} min")
    elif hook.get("kind") == "device":
        eink = hook.get("eink") or {}
        md.append(f"- Real device ({hook.get('profile')}, {hook.get('display', '')}): {dev.get('cpus')} CPUs, SoC {hook.get('soc_model') or hook.get('board_platform')}, "
                  f"battery {(hook.get('battery') or {}).get('level')}%, uptime at start {dev.get('uptime_s', 0) / 60:.1f} min; "
                  f"e-ink note: {eink.get('owner_note') or 'none'}. Timings end at the Android frame, not the EPD panel update.")
    md.append(f"- Host: {host.get('cpu')} ({host.get('cpus')} threads), load at start {host.get('load1', 0):.2f}, at end {meta.get('end', {}).get('host_end', {}).get('load1', float('nan')):.2f}")
    md.append(f"- Harness revision `{meta.get('harness_rev', '')[:16]}`, app set v{meta.get('app_set', {}).get('version')} ({meta.get('app_set', {}).get('count')} apps), plan {json.dumps(meta.get('plan'))}")
    # every session / harness revision / boot the rows actually come from (a combined file has several)
    srcs = {}
    for r in rows:
        k = (r["session"], r.get("harness_rev", "")[:16])
        srcs[k] = srcs.get(k, 0) + 1
    boots = {x["session"]: (x.get("device") or {}).get("boot_id") for x in meta.get("all_sessions", [])}
    if len(srcs) > 1 or len(meta.get("all_sessions", [])) > 1:
        md.append("- **Rows come from several sessions:** " + "; ".join(
            f"`{k[0]}` rev `{k[1]}` boot `{(boots.get(k[0]) or '?')[:8]}`: {v} rows" for k, v in sorted(srcs.items())))
    else:
        md.append(f"- All {len(rows)} result rows from session `{sess}` (one boot `{(dev.get('boot_id') or '?')[:8]}`, one harness revision)")
    loads = [r.get("host_load1") for r in rows if r.get("host_load1") is not None]
    if loads:
        ls = sorted(loads)
        md.append(f"- Host load1 on result rows: median {statistics.median(ls):.1f}, p90 {percentile(ls, 90):.1f}, max {ls[-1]:.1f}; "
                  f"{sum(x > HIGH_LOAD for x in ls)} of {len(ls)} rows above {HIGH_LOAD:g} (see the sensitivity table)")
    tr = meta.get("trace") or {}
    if tr.get("extra") or meta.get("host_regime") or meta.get("sf_buffers"):
        md.append(f"- Diagnostics: atrace `{tr.get('categories')}` -b {tr.get('buf_kb')} KB"
                  + (" (extra categories: timings NOT comparable with default-category sessions)" if tr.get("extra") else "")
                  + f"; host regime {meta.get('host_regime') or 'not declared'}"
                  + ("; SurfaceFlinger buffer list per block" if meta.get("sf_buffers") else ""))
    md.append(f"- Search: query `{meta.get('search', {}).get('query')}` -> {meta.get('search', {}).get('target', {}).get('label')}, {meta.get('search', {}).get('gap_ms')} ms between keys; heavy app: {meta.get('heavy_app')}")
    if meta.get("search_variants"):
        ime = meta.get("ime") or {}
        md.append(f"- Search variants: {', '.join(meta['search_variants'])}; default IME `{ime.get('default')}`"
                  + (f"; soft variant IME `{(ime.get('soft_variant') or {}).get('component')}`" if ime.get("soft_variant") else ""))
    if (meta.get("app_set") or {}).get("excluded") or (meta.get("argv") and "--stub-exclude" in meta.get("argv")):
        md.append(f"- App set: stubs excluded on purpose (A/B check): {meta.get('argv')[meta['argv'].index('--stub-exclude') + 1]}")
    rc = meta.get("reclassified") or {}
    if any(rc.values()):
        md.append(f"- Re-classified on load by today's rules: {rc.get('home_not_hot_to_invalid', 0)} HOME rows with a non-hot launch "
                  f"kind -> `invalid`; {rc.get('search_failed_to_wrong_app', 0)} failed search rows (one per metric, 6 per attempt) with "
                  "another app on top -> `wrong_app`; "
                  f"{rc.get('wrong_app_to_wrong_on_submit', 0)} wrong-app rows caused by the scripted Enter / IME action / result "
                  "tap -> `wrong_on_submit`")
    md.append("")
    md += headline(ids, anims, by, stats, meta)
    if any(s["metric"].startswith("home_") for s in stats):
        md += home_report(ids, anims, by, meta)
        if any((s.get("host") or {}).get("n_host") or (s.get("host") or {}).get("window_fmt") for s in stats):
            md += host_report(ids, anims, by, meta)
    md.append("## Launchers")
    md.append("")
    md.append("| id | package | version | APK sha256 | signer check | baseline.prof (B) | compiler filter after setup |")
    md.append("| --- | --- | --- | --- | --- | --- | --- |")
    for lid in ids:
        L = launchers.get(lid, {})
        p = L.get("provenance", {})
        cf = (L.get("setup") or {}).get("compiler_filter_after") or {}
        if p.get("source_type") == "local":
            sig = f"self-attested ({', '.join(p.get('signer', {}).get('cert_dn') or [])})"
        elif p.get("source_type") == "system":
            sig = f"system image, no published reference (cert `{((p.get('signer') or {}).get('cert_sha256') or ['?'])[0][:16]}`)"
        else:
            sig = {True: "matches published", False: "MISMATCH", None: "not checked"}[p.get("signer_matches_published")]
        md.append(f"| {lid} | `{p.get('package')}` | {p.get('versionName') or (L.get('device_version') or [None])[0]} | "
                  f"`{(p.get('apk_sha256') or '')[:16]}` | {sig} | {p.get('baseline_prof_bytes', '?')} | {cf.get('filter')} |")
    md.append("")
    md.append("Values: median [bootstrap 95% CI] (IQR, p90, n). Lower is better except where noted. "
              "`n/a` = not applicable to that launcher; failures and invalid runs are counted, never dropped. "
              f"A cell marked **NOT REPORTABLE** had fewer than {REPORTABLE_MIN_SUCCESS:.0%} successful attempts: "
              "its median describes only the runs that worked and must not be quoted. Declared warm-up repetitions are "
              "recorded with status `warmup` and are not in the statistics.")
    for m, title, unit in metric_defs:
        md += ["", f"## {title} (`{m}`, {unit})", ""]
        md.append("| launcher | " + " | ".join(f"anim {a}x" for a in anims) + " |")
        md.append("| --- |" + " --- |" * len(anims))
        for lid in ids:
            cells = []
            for a in anims:
                s = by.get((lid, m, a))
                if not s:
                    cells.append("")
                elif s["na"]:
                    cells.append(f"n/a ({s['na_reason']})")
                elif not s["n"]:
                    c = (f"no valid runs: {s['invalid']} invalid, {s['failed']} failed"
                         + (f", **{s['wrong_app']} WRONG APP**" if s["wrong_app"] else "")
                         + (f", {s['wrong_on_submit']} wrong on Enter" if s.get("wrong_on_submit") else "") + f" ({'; '.join(s['fail_reasons'])[:120]})")
                    if s.get("invalid_median") is not None:
                        c += f"; median of the invalid runs {fmt(s['invalid_median'])}"
                    cells.append(c)
                else:
                    c = f"**{fmt(s['median'])}** [{fmt(s['ci_lo'])}-{fmt(s['ci_hi'])}] (IQR {fmt(s['iqr'])}, p90 {fmt(s['p90'])}, n={s['n']})"
                    if s["invalid"] or s["failed"]:
                        c += f" +{s['invalid']} invalid/{s['failed']} failed"
                    if s["wrong_app"]:
                        c += f" +{s['wrong_app']} WRONG APP"
                    if s.get("wrong_on_submit"):
                        c += f" +{s['wrong_on_submit']} wrong on Enter"
                    if not s["reportable"]:
                        c = f"NOT REPORTABLE ({s['n']}/{s['attempts']} ok): " + c
                    cells.append(c)
            if any(cells):
                md.append(f"| {lid} | " + " | ".join(cells) + " |")
    # ---- pairwise differences to the reference launcher
    if REFERENCE in ids:
        md += ["", f"## Difference to {REFERENCE} (median of launcher minus median of {REFERENCE}, bootstrap 95% CI)", "",
               f"Negative = faster/smaller than {REFERENCE}. `same` = the CI includes 0 (not distinguishable at this n). "
               "Cells with too few runs are left out.", ""]
        for m in [d[0] for d in metric_defs if d[0].split("@")[0] in PAIRWISE]:
            m_anims = [a for a in anims if by.get((REFERENCE, m, a)) and by[(REFERENCE, m, a)]["n"] >= 2]
            if not m_anims:
                continue
            md += [f"**{title_of(m)[0]}** (`{m}`)", "", "| launcher | " + " | ".join(f"anim {a}x" for a in m_anims) + " |",
                   "| --- |" + " --- |" * len(m_anims)]
            for lid in ids:
                if lid == REFERENCE:
                    continue
                cells = []
                for a in m_anims:
                    s, r0 = by.get((lid, m, a)), by[(REFERENCE, m, a)]
                    if not s or s["n"] < 2 or not s["reportable"]:
                        cells.append("")
                        continue
                    d, lo, hi = diff_ci(s["values"], r0["values"])
                    verdict = "same" if lo <= 0 <= hi else ("worse" if lo > 0 else "better")
                    cells.append(f"{d:+.1f} [{lo:+.1f}, {hi:+.1f}] {verdict}")
                if any(cells):
                    md.append(f"| {lid} | " + " | ".join(cells) + " |")
            md.append("")
    if REFERENCE in ids:
        md += paired_report(ids, anims, by, metric_defs)
    # ---- host-load sensitivity
    md += ["", f"## Host-load sensitivity (median of all ok rows vs rows with host load1 <= {HIGH_LOAD:g})", "",
           "| metric | anim | launcher | median all (n) | median low-load (n) | shift |", "| --- | --- | --- | --- | --- | --- |"]
    shown = 0
    for s in sorted(stats, key=lambda s: (s["metric"], s["anim"], s["launcher"])):
        if s["n"] and s["n_low_load"] and s["n_low_load"] < s["n"] and s["metric"].split("@")[0] in PAIRWISE:
            sh = s["median_low_load"] - s["median"]
            md.append(f"| `{s['metric']}` | {s['anim']} | {s['launcher']} | {fmt(s['median'])} ({s['n']}) | "
                      f"{fmt(s['median_low_load'])} ({s['n_low_load']}) | {sh:+.1f} |")
            shown += 1
    if not shown:
        md.append(f"| (no headline cell had rows above load {HIGH_LOAD:g}) | | | | | |")
    probs = [s for s in stats if s["invalid"] or s["failed"] or s["wrong_app"] or s.get("wrong_on_submit") or s.get("outliers")]
    if probs:
        md += ["", "## Failed, invalid and outlier runs (kept in the raw data)", ""]
        for s in sorted(probs, key=lambda s: (s["launcher"], s["metric"], s["anim"])):
            bits = []
            if s["invalid"] or s["failed"] or s["wrong_app"] or s.get("wrong_on_submit"):
                bits.append(f"{s['invalid']} invalid, {s['failed']} failed, {s['wrong_app']} wrong app, {s.get('wrong_on_submit', 0)} wrong on Enter: {'; '.join(s['fail_reasons'])}")
            if s.get("outliers"):
                bits.append(f"outliers (Tukey) {', '.join(fmt(v) for v in s['outliers'])}")
            md.append(f"- {s['launcher']} `{s['metric']}` anim {s['anim']}: " + " | ".join(bits))
    (out / f"summary-{sess}.md").write_text("\n".join(md) + "\n")

    # ---- HTML
    (out / f"summary-{sess}.html").write_text(render_html(sess, meta, ids, anims, by, metric_defs, md))
    print(f"wrote {out}/summary-{sess}.md, .csv, .html", file=sys.stderr)


def chart(m, title, unit, ids, anims, by):
    present = [lid for lid in ids if any(by.get((lid, m, a)) for a in anims)]
    if not present:
        return ""
    vals = [v for lid in present for a in anims if (s := by.get((lid, m, a))) and s["n"]
            for v in (s.get("ci_hi") or s["median"], s.get("max"), s["median"]) if v is not None]
    vmax = max(vals) if vals else 1
    vmax = vmax * 1.08 or 1
    W, lab, right = 760, 120, 24
    rowh, band = 18, len(anims) * 18 + 10
    H = len(present) * band + 34
    sx = lambda v: lab + (W - lab - right) * v / vmax
    g = []
    for i in range(5):
        v = vmax * i / 4
        x = sx(v)
        g.append(f'<line x1="{x:.1f}" x2="{x:.1f}" y1="4" y2="{H - 24}" class="grid"/>'
                 f'<text x="{x:.1f}" y="{H - 8}" class="tick" text-anchor="middle">{fmt(v)}</text>')
    for li, lid in enumerate(present):
        y0 = 6 + li * band
        cls = "lab"  # every launcher drawn the same way (the author's launcher is not highlighted)
        g.append(f'<text x="{lab - 8}" y="{y0 + band / 2}" class="{cls}" text-anchor="end" dominant-baseline="middle">{html.escape(lid)}</text>')
        for ai, a in enumerate(anims):
            s = by.get((lid, m, a))
            y = y0 + 8 + ai * rowh
            if not s:
                continue
            if not s["n"]:
                txt = "n/a" if s["na"] else f"no valid runs ({s['invalid']} invalid, {s['failed']} failed)"
                tip = s["na_reason"] if s["na"] else "; ".join(s["fail_reasons"])
                g.append(f'<text x="{lab + 4}" y="{y + 4}" class="tick" dominant-baseline="middle" data-tip="{html.escape(f"{lid} anim {a}x: {txt} - {tip}")}">{txt} (anim {a}x)</text>')
                continue
            tip = (f"{lid} anim {a}x: median {fmt(s['median'])} {unit}, 95% CI {fmt(s['ci_lo'])}-{fmt(s['ci_hi'])}, "
                   f"IQR {fmt(s['q1'])}-{fmt(s['q3'])}, p90 {fmt(s['p90'])}, n={s['n']}"
                   + (f", {s['invalid']} invalid, {s['failed']} failed" if s['invalid'] or s['failed'] else "")
                   + ("" if s["reportable"] else " - NOT REPORTABLE (too few successful runs)"))
            if s.get("ci_lo") is not None:
                g.append(f'<line x1="{sx(s["ci_lo"]):.1f}" x2="{sx(s["ci_hi"]):.1f}" y1="{y + 4}" y2="{y + 4}" class="ci s{ai}"/>')
            g.append(f'<line x1="{sx(s["q1"]):.1f}" x2="{sx(s["q3"]):.1f}" y1="{y + 4}" y2="{y + 4}" class="iqr s{ai}"/>')
            g.append(f'<circle cx="{sx(s["median"]):.1f}" cy="{y + 4}" r="4.5" class="dot s{ai}"/>')
            g.append(f'<rect x="{lab}" y="{y - 4}" width="{W - lab - right}" height="16" class="hit" data-tip="{html.escape(tip)}"/>')
            g.append(f'<text x="{min(sx(s["ci_hi"] or s["median"]) + 8, W - 2):.1f}" y="{y + 4}" class="val" dominant-baseline="middle">{fmt(s["median"])}{"" if s["reportable"] else " (not reportable)"}</text>')
    better = "higher is better" if m.split("@")[0] in HIGHER_IS_BETTER else "lower is better"
    return (f'<section class="card"><h2>{html.escape(title)}</h2><p class="sub"><code>{m}</code> · {unit} · <b>{better}</b> · dot = median, '
            f'thick bar = IQR, thin bar = bootstrap 95% CI of the median</p>'
            f'<svg viewBox="0 0 {W} {H}" role="img" aria-label="{html.escape(title)}">{"".join(g)}</svg></section>')


def md_section_html(md, title):
    """The lines of one '## title' section of the Markdown summary as simple HTML (tables, bold paragraphs, lists)."""
    out, on, table = [], False, []

    def inline(t):
        t = html.escape(t)
        t = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", t)
        return re.sub(r"`(.+?)`", r"<code>\1</code>", t)

    def flush():
        if table:
            head, body = table[0], [r for r in table[2:]]
            out.append('<div class="tw"><table><thead><tr>' + "".join(f"<th>{inline(c)}</th>" for c in head) + "</tr></thead><tbody>"
                       + "".join("<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>" for r in body) + "</tbody></table></div>")
            table.clear()
    for line in md:
        if line.startswith("## "):
            if on:
                break
            on = line[3:].startswith(title)
            if on:
                out.append(f"<h2>{inline(line[3:])}</h2>")
            continue
        if not on:
            continue
        if line.startswith("|"):
            table.append([c.strip() for c in line.strip().strip("|").split("|")])
            continue
        flush()
        if line.startswith("- "):
            out.append(f"<p class=\"li\">{inline(line[2:])}</p>")
        elif line.strip():
            out.append(f"<p>{inline(line)}</p>")
    flush()
    return "\n".join(out)


def render_html(sess, meta, ids, anims, by, metric_defs, md):
    head = md_section_html(md, "Headline") + md_section_html(md, "HOME report") + md_section_html(md, "Host memory")
    legend = "".join(f'<span class="key"><i class="sw s{i}"></i>animations {a}x</span>' for i, a in enumerate(anims))
    charts = "".join(chart(m, t, u, ids, anims, by) for m, t, u in metric_defs)
    mdtxt = html.escape("\n".join(md))
    return f"""<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Launcher Bench Results</title>
<style>
:root {{ color-scheme: light; --bg:#fcfcfb; --card:#ffffff; --ink:#0b0b0b; --ink2:#52514e; --muted:#8a8984; --grid:#e6e5e0;
  --s0:#2a78d6; --s1:#eb6834; }}
@media (prefers-color-scheme: dark) {{ :root:not([data-theme="light"]) {{ color-scheme: dark; --bg:#141413; --card:#1a1a19;
  --ink:#f0efec; --ink2:#c3c2b7; --muted:#8f8e86; --grid:#2c2b29; --s0:#3987e5; --s1:#d95926; }} }}
:root[data-theme="dark"] {{ color-scheme: dark; --bg:#141413; --card:#1a1a19; --ink:#f0efec; --ink2:#c3c2b7; --muted:#8f8e86;
  --grid:#2c2b29; --s0:#3987e5; --s1:#d95926; }}
body {{ margin:0; background:var(--bg); color:var(--ink); font:15px/1.45 system-ui, sans-serif; }}
main {{ max-width:820px; margin:0 auto; padding:24px 16px 64px; }}
h1 {{ font-size:22px; margin:0 0 4px; }} h2 {{ font-size:16px; margin:0 0 2px; }}
.sub, .meta {{ color:var(--ink2); font-size:13px; margin:0 0 8px; }}
.card {{ background:var(--card); border:1px solid var(--grid); border-radius:10px; padding:14px 14px 6px; margin:14px 0; }}
svg {{ width:100%; height:auto; display:block; overflow:visible; }}
.grid {{ stroke:var(--grid); stroke-width:1; }} .tick {{ fill:var(--muted); font-size:11px; }}
.lab {{ fill:var(--ink2); font-size:12px; }} .strong {{ fill:var(--ink); font-weight:700; }}
.val {{ fill:var(--ink2); font-size:11px; }}
.ci {{ stroke-width:2; stroke-linecap:round; opacity:.55; }} .iqr {{ stroke-width:6; stroke-linecap:round; opacity:.35; }}
.s0 {{ stroke:var(--s0); fill:var(--s0); }} .s1 {{ stroke:var(--s1); fill:var(--s1); }}
.dot {{ stroke:var(--card); stroke-width:2; }} .hit {{ fill:transparent; cursor:default; }}
.key {{ margin-right:16px; font-size:13px; color:var(--ink2); }} .sw {{ display:inline-block; width:10px; height:10px; border-radius:50%; margin-right:6px; vertical-align:middle; background:var(--s0); }}
.sw.s1 {{ background:var(--s1); }}
#tip {{ position:fixed; pointer-events:none; background:var(--card); color:var(--ink); border:1px solid var(--grid); border-radius:6px;
  padding:6px 8px; font-size:12px; max-width:320px; display:none; box-shadow:0 2px 8px rgba(0,0,0,.15); }}
details pre {{ white-space:pre-wrap; font-size:12px; color:var(--ink2); }}
.tw {{ overflow-x:auto; margin:6px 0 14px; }} table {{ border-collapse:collapse; font-size:12px; }}
th, td {{ border-bottom:1px solid var(--grid); padding:3px 6px; text-align:left; white-space:nowrap; }}
th {{ color:var(--ink2); font-weight:600; }} p.li {{ margin:4px 0 4px 12px; font-size:13px; }}
</style></head><body><main>
<h1>Launcher benchmark</h1>
<p class="meta">Session {html.escape(sess)} · {html.escape(str(meta.get('device', {}).get('model')))} API {meta.get('device', {}).get('api')} ·
harness {html.escape(meta.get('harness_rev', '')[:12])}</p>
<section class="card">{head}</section>
<div>{legend}</div>
{charts}
<details><summary>Full summary (tables, provenance, failures)</summary><pre>{mdtxt}</pre></details>
</main><div id="tip"></div>
<script>
const tip = document.getElementById('tip');
document.addEventListener('mousemove', e => {{
  const t = e.target.closest('[data-tip]');
  if (!t) {{ tip.style.display = 'none'; return; }}
  tip.textContent = t.getAttribute('data-tip'); tip.style.display = 'block';
  tip.style.left = Math.min(e.clientX + 12, innerWidth - 330) + 'px'; tip.style.top = (e.clientY + 12) + 'px';
}});
</script></body></html>
"""


if __name__ == "__main__":
    main(sys.argv[1:])
