"""Compare two sessions (e.g. emulator vs Boox Palma 2 Pro): does the emulator result transfer?

    ./bench.sh compare results/<reference>.jsonl results/<device>.jsonl [--anim 0] [--out file.md]

Reads raw `result` rows only (status ok), per launcher, metric and animation scale present in both
sessions. Read-only; standard library only. For every metric it reports:

  ratio      device median / reference median per launcher, with a bootstrap 95% CI (both sides
             resampled), and the geometric mean of the ratios ("the device is k x slower").
  spread     max ratio / min ratio. Near 1 = a constant scale factor, the ranking carries over.
  rel. Tachyon / tachyon on each side: whether "Tachyon is k x faster than X" still holds.
  rank       Spearman rho and Kendall tau-b of the medians.
  decisive   pairs whose bootstrap CIs of the median do not overlap on the reference (a real
             difference there). On the device each is kept (CIs apart, same order), reversed (CIs
             apart, opposite order) or unresolved (CIs overlap). A reversed decisive pair is the
             strongest evidence that a result does not transfer.
"""
import argparse
import json
import math
import random
import statistics
import sys
from itertools import combinations
from pathlib import Path

DEFAULT_METRICS = ["cold_start_total_ms", "warm_start_total_ms", "hot_start_total_ms", "home_first_frame_ms",
                   "home_settled_ms", "search_input_to_intent_ms", "search_to_app_ms", "search_decisive_input_to_frame_ms", "mem_pss_kb"]


def load(path):
    rows, sess = {}, None
    for line in open(path):
        r = json.loads(line)
        if r.get("type") == "session":
            sess = r
        if r.get("type") != "result" or r.get("status") != "ok" or r.get("value") is None:
            continue
        v = r.get("variant")  # search query id; q1 (or none, before v4 of the app set) is the plain metric name
        m = r["metric"] + (f"@{v}" if v and v != "q1" else "")
        rows.setdefault((r["launcher"]["id"], m, r["anim_scale"]), []).append(float(r["value"]))
    return rows, sess


def boot_median_ci(vals, rng, b=2000):
    if len(vals) < 3:
        return (None, None)
    meds = sorted(statistics.median(rng.choices(vals, k=len(vals))) for _ in range(b))
    return meds[int(0.025 * b)], meds[int(0.975 * b) - 1]


def boot_ratio_ci(dev, ref, rng, b=2000):
    if len(dev) < 3 or len(ref) < 3:
        return (None, None)
    rs = []
    for _ in range(b):
        d = statistics.median(rng.choices(dev, k=len(dev)))
        r = statistics.median(rng.choices(ref, k=len(ref)))
        if r > 0:
            rs.append(d / r)
    rs.sort()
    return (rs[int(0.025 * len(rs))], rs[int(0.975 * len(rs)) - 1]) if rs else (None, None)


def ranks(xs):
    order = sorted(range(len(xs)), key=lambda i: xs[i])
    rk = [0.0] * len(xs)
    i = 0
    while i < len(order):
        j = i
        while j + 1 < len(order) and xs[order[j + 1]] == xs[order[i]]:
            j += 1
        for k in range(i, j + 1):
            rk[order[k]] = (i + j) / 2 + 1
        i = j + 1
    return rk


def spearman(a, b):
    ra, rb = ranks(a), ranks(b)
    ma, mb = statistics.mean(ra), statistics.mean(rb)
    num = sum((x - ma) * (y - mb) for x, y in zip(ra, rb))
    den = math.sqrt(sum((x - ma) ** 2 for x in ra) * sum((y - mb) ** 2 for y in rb))
    return num / den if den else None


def kendall_tau_b(a, b):
    c = d = ta = tb = 0
    for i, j in combinations(range(len(a)), 2):
        x, y = a[i] - a[j], b[i] - b[j]
        if x == 0 and y == 0:
            continue
        if x == 0:
            ta += 1
        elif y == 0:
            tb += 1
        elif (x > 0) == (y > 0):
            c += 1
        else:
            d += 1
    den = math.sqrt((c + d + ta) * (c + d + tb))
    return (c - d) / den if den else None


def f(v, nd=2):
    return "-" if v is None else f"{v:.{nd}f}"


def compare(ref_path, dev_path, anim, metrics, seed=1):
    rng = random.Random(seed)
    ref, rs = load(ref_path)
    dev, ds = load(dev_path)
    out = [f"# Transfer check: `{Path(dev_path).stem}` vs reference `{Path(ref_path).stem}` (anim {anim})", ""]
    for name, s in (("reference", rs), ("device", ds)):
        d = (s or {}).get("device", {})
        out.append(f"- {name}: {d.get('model')} API {d.get('api')} `{d.get('fingerprint')}`, harness `{(s or {}).get('harness_rev', '')[:16]}`")
    out += ["", "Thresholds (decided before the device run, docs/real-device-plan.md): a metric *transfers* when "
            "Kendall tau-b >= 0.71 (with 7 launchers: p < 0.05) and no decisive pair is reversed (CIs apart on both "
            "sides, opposite order); ratios are reported either way.", ""]
    verdicts = []
    for m in metrics:
        if not any(k[1] == m and k[2] == anim for k in ref):  # memory rows are taken once, at scale 1
            anim_m = 1
        else:
            anim_m = anim
        ids = sorted({k[0] for k in ref if k[1] == m and k[2] == anim_m} & {k[0] for k in dev if k[1] == m and k[2] == anim_m})
        if len(ids) < 2:
            continue
        R = {i: ref[(i, m, anim_m)] for i in ids}
        D = {i: dev[(i, m, anim_m)] for i in ids}
        rmed = {i: statistics.median(R[i]) for i in ids}
        dmed = {i: statistics.median(D[i]) for i in ids}
        rci = {i: boot_median_ci(R[i], rng) for i in ids}
        ratios = {i: (dmed[i] / rmed[i] if rmed[i] else None) for i in ids}
        good = [r for r in ratios.values() if r and r > 0]
        gm = math.exp(statistics.mean(math.log(r) for r in good)) if good else None
        spread = max(good) / min(good) if good else None
        rho = spearman([rmed[i] for i in ids], [dmed[i] for i in ids])
        tau = kendall_tau_b([rmed[i] for i in ids], [dmed[i] for i in ids])
        dci = {i: boot_median_ci(D[i], rng) for i in ids}

        def apart(ci, i, j):
            (lo_i, hi_i), (lo_j, hi_j) = ci[i], ci[j]
            return None not in (lo_i, hi_i, lo_j, hi_j) and (hi_i < lo_j or hi_j < lo_i)
        dec = kept = 0
        reversed_pairs, unresolved = [], []
        for i, j in combinations(ids, 2):
            if not apart(rci, i, j):
                continue
            dec += 1
            if not apart(dci, i, j):
                unresolved.append(f"{i}/{j}")  # a real difference on the reference, within noise on the device
            elif (rmed[i] < rmed[j]) == (dmed[i] < dmed[j]):
                kept += 1
            else:
                reversed_pairs.append(f"{i}/{j}")  # separated on both sides, opposite order
        transfers = tau is not None and tau >= 0.71 and not reversed_pairs
        verdicts.append((m, transfers))
        out += [f"## `{m}` (anim {anim_m})", "",
                f"geometric-mean ratio device/reference **{f(gm)}x**, spread (max/min ratio) {f(spread)}, "
                f"Spearman rho {f(rho)}, Kendall tau-b {f(tau)}, decisive pairs kept {kept}/{dec}, "
                f"reversed {len(reversed_pairs)}, unresolved on the device {len(unresolved)}"
                + (f" (reversed: {', '.join(reversed_pairs)})" if reversed_pairs else "")
                + f" -> **{'transfers' if transfers else 'does not transfer'}**", "",
                "| launcher | ref median (n) | device median (n) | ratio [95% CI] | rel. Tachyon ref | rel. Palma device | rank ref | rank device |",
                "| --- | --- | --- | --- | --- | --- | --- | --- |"]
        rr, dr = ranks([rmed[i] for i in ids]), ranks([dmed[i] for i in ids])
        for k, i in enumerate(sorted(ids, key=lambda x: rmed[x])):
            lo, hi = boot_ratio_ci(D[i], R[i], rng)
            idx = ids.index(i)
            relr = rmed[i] / rmed["tachyon"] if "tachyon" in ids and rmed["tachyon"] else None
            reld = dmed[i] / dmed["tachyon"] if "tachyon" in ids and dmed["tachyon"] else None
            out.append(f"| {i} | {f(rmed[i], 1)} ({len(R[i])}) | {f(dmed[i], 1)} ({len(D[i])}) | {f(ratios[i])} [{f(lo)}-{f(hi)}] "
                       f"| {f(relr)} | {f(reld)} | {rr[idx]:g} | {dr[idx]:g} |")
        out.append("")
    out.insert(4, "Summary: " + (", ".join(f"`{m}` {'yes' if t else 'no'}" for m, t in verdicts) or "no metric in common") + "")
    return "\n".join(out) + "\n"


def main(argv):
    ap = argparse.ArgumentParser(prog="bench.sh compare")
    ap.add_argument("reference", help="results/<session>.jsonl (e.g. the emulator session)")
    ap.add_argument("device", help="results/<session>.jsonl (e.g. the Boox session)")
    ap.add_argument("--anim", type=float, default=0)
    ap.add_argument("--metrics", default=",".join(DEFAULT_METRICS))
    ap.add_argument("--out", help="write the Markdown here instead of stdout")
    a = ap.parse_args(argv)
    anim = int(a.anim) if a.anim == int(a.anim) else a.anim
    md = compare(a.reference, a.device, anim, [m for m in a.metrics.split(",") if m])
    if a.out:
        Path(a.out).write_text(md)
        print(a.out)
    else:
        sys.stdout.write(md)


if __name__ == "__main__":
    main(sys.argv[1:])
