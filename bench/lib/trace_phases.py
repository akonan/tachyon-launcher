"""Phase breakdown and class of saved HOME-return traces (--keep-home-traces), for ANY launcher.

Extended copy of launcher/docs/research/home-tail/trace_phases.py (home-tail experiment plan, harness change 6;
that file is left as it was). Read-only, host only:

    python3 -I lib/trace_phases.py [--csv] [--pkg <package>] logs/<session>-home-traces/*.txt

The package comes from --pkg or from the file name (`<launcher id>-slow|fast-...`, looked up in launchers.json).
Per trace: the software-window phases of the original (relayout, dequeue, allocateHelper, lock, onDraw, unlock),
the hardware-window phases on RenderThread (`setSurface`, the first `eglSwapBuffersWithDamageKHR`), every
`allocateHelper` in the launcher process from the HOME intent to 200 ms after the first frame (count, thread,
duration), the BLAST consumer id, `buffer reallocation`, the `setProcessGroup` duration, the longest hardware-vsync
gap, and an automatic class (`auto_class`, rules below; the hand classes A-G of findings.md were assigned by reading
the traces, so compare before relying on it). With the diagnostic categories (--trace-categories diag) it also
reports what the thread of the longest critical step was doing (running / runnable / sleeping / uninterruptible ms
from sched_switch + sched_wakeup), its binder transactions, and guest direct-reclaim time in the window.

auto_class, first match (fast median about 22 ms; `slow` = total > 40 ms):
  fast  total <= 40
  G     total > 120 (everything slow)
  F     key down -> intent > 20 ms or key down -> key up > 20 ms (before the intent)
  A     a critical-path allocateHelper (before the first frame) > 10 ms
  B     lock or unlock > 10 ms (software window)
  H     setSurface or the first eglSwapBuffers > 10 ms without a slow allocation (hardware window)
  C     app-side relayoutWindow > 15 ms
  D     performRestart -> first doFrame > 25 ms
  E     the first traversal relayouts before MSG_DISPATCH_APP_VISIBILITY and the draw starts > 10 ms after it
  other anything else
"""
import csv
import json
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LINE = re.compile(r"^\s*(.+?)-(\d+)\s+\(\s*([\d-]+)\)\s+\[(\d+)\]\s+\S+\s+(\d+\.\d+):\s+(\w+):\s?(.*)$")
KV = re.compile(r"(\w+)=(\S+)")
SLOW_MS, FAST_MEDIAN_MS = 40.0, 22.0


def load(path):
    """-> (slices, instants, counters, sched, other) with times in ms."""
    st, S, I, C, sched, other = {}, [], [], [], [], []
    for line in open(path, errors="replace"):
        m = LINE.match(line)
        if not m:
            continue
        tname, tid, t, fn, p = m.group(1).strip(), int(m.group(2)), float(m.group(5)) * 1000.0, m.group(6), m.group(7)
        if fn == "tracing_mark_write":
            parts = p.split("|", 3)
            ty = parts[0]
            pid = int(parts[1]) if len(parts) > 1 and parts[1].lstrip("-").isdigit() else None
            if ty == "B":
                name = "|".join(parts[2:]) if len(parts) > 2 else ""
                st.setdefault(tid, []).append((t, name, pid, tname))
            elif ty == "E":
                s = st.get(tid)
                if s:
                    t0, name, pid0, tn = s.pop()
                    S.append(dict(ts=t0, dur=t - t0, name=name, pid=pid0, tid=tid, tname=tn, depth=len(s)))
            elif ty == "C":
                C.append(dict(ts=t, pid=pid, name=parts[2] if len(parts) > 2 else "", tid=tid))
            elif ty in ("I", "S", "F", "N", "G", "H"):
                I.append(dict(ts=t, ty=ty, pid=pid or 0, tid=tid, name="|".join(parts[2:])))
        elif fn in ("sched_switch", "sched_wakeup", "sched_waking", "sched_wakeup_new"):
            sched.append((t, fn, dict(KV.findall(p))))
        else:
            other.append((t, fn, tid, tname, p))
    S.sort(key=lambda x: x["ts"])
    I.sort(key=lambda x: x["ts"])
    return S, I, C, sched, other


def first(lst, pred, after=-1e18, before=1e18):
    for x in lst:
        if after <= x["ts"] <= before and pred(x):
            return x
    return None


def thread_states(sched, tid, t0, t1):
    """ms the thread spent running / runnable / sleeping (S) / uninterruptible (D) / unknown in [t0, t1]."""
    tid = str(tid)
    ev = []
    for t, fn, kv in sched:
        if fn == "sched_switch":
            if kv.get("next_pid") == tid:
                ev.append((t, "running"))
            elif kv.get("prev_pid") == tid:
                ps = kv.get("prev_state", "?")
                ev.append((t, "runnable" if ps.startswith("R") else "uninterruptible" if ps.startswith("D") else
                           "sleeping" if ps.startswith("S") else "other"))
        elif fn in ("sched_wakeup", "sched_waking", "sched_wakeup_new") and kv.get("pid") == tid:
            ev.append((t, "wakeup"))
    out = {"running": 0.0, "runnable": 0.0, "sleeping": 0.0, "uninterruptible": 0.0, "other": 0.0, "unknown": 0.0}
    state, last = "unknown", t0
    for t, s in ev:
        if t > t1:
            break
        if s == "wakeup":
            s = "runnable" if state != "running" else "running"
        if t > t0:
            out[state] += t - max(last, t0)
            last = t
        state = s
    out[state] += max(0.0, t1 - max(last, t0))
    return {k: round(v, 2) for k, v in out.items() if v}


def analyse(path, pkg):
    S, I, C, sched, other = load(path)
    r = {"file": os.path.basename(path), "package": pkg}
    mk = first(I, lambda x: x["name"] == "bench:home")
    if not mk:
        r["error"] = "no bench:home marker"
        return r
    mk = mk["ts"]
    keys = [x for x in S if x["ts"] >= mk and x["name"].startswith("interceptKeyBeforeQueueing")]
    tk = keys[0]["ts"] if keys else None
    tku = keys[1]["ts"] if len(keys) > 1 else None
    ls = first(I, lambda x: x["ty"] == "S" and x["name"].startswith("launching: " + pkg), mk)
    lf = first(I, lambda x: x["ty"] == "F" and x["name"].startswith("launching: " + pkg), mk)
    app = first(S, lambda x: x["name"] == "performRestart", mk)
    apid = app["pid"] if app else None
    if apid is None:  # main thread comm = last 15 characters of the package
        m = first(S, lambda x: x["tname"] == pkg[-15:] and x["tid"] == x["pid"], mk)
        apid = m["pid"] if m else None
    A = lambda pred, after=mk, before=1e18: first(S, lambda x: x["pid"] == apid and pred(x), after, before)
    t_end = lf["ts"] if lf else 1e18
    vis = A(lambda x: x["name"] == "MSG_DISPATCH_APP_VISIBILITY")
    rel = A(lambda x: "relayoutWindow#" in x["name"])
    srel = first(S, lambda x: x["pid"] != apid and x["name"] == "relayoutWindow: " + pkg, mk)
    csc = first(S, lambda x: x["name"] == "createSurfaceControl", srel["ts"] if srel else mk)
    after_rel = rel["ts"] if rel else mk
    draw = A(lambda x: x["name"].startswith("draw-VRI["), after_rel)
    dq = A(lambda x: x["name"].startswith("dequeueBuffer - "), after_rel)
    al = A(lambda x: x["name"] == "allocateHelper", dq["ts"] if dq else after_rel, t_end)
    lk = A(lambda x: x["name"] == "lock", dq["ts"] if dq else after_rel, t_end)
    ul = A(lambda x: x["name"] == "unlock", lk["ts"] if lk else after_rel, t_end) if lk else None
    qb = A(lambda x: x["name"] == "queueBuffer", ul["ts"] if ul else after_rel)
    ss = A(lambda x: x["name"] == "setSurface", after_rel, t_end)
    egl = A(lambda x: x["name"].startswith("eglSwapBuffers"), after_rel)
    rdf = first(I, lambda x: x["pid"] == apid and "reportDrawFinished" in x["name"], mk)
    fd = first(S, lambda x: x["name"] == "finishDrawing: " + pkg, mk)
    realloc = first(I, lambda x: x["pid"] == apid and "buffer reallocation" in x["name"], mk)
    df = A(lambda x: x["name"].startswith("Choreographer#doFrame"), app["ts"] if app else mk)
    spg = first(S, lambda x: x["name"].startswith("setProcessGroup " + pkg), mk)
    blast = re.search(r"#(\d+)\(BLAST Consumer\)", dq["name"]) if dq else None
    d = lambda a, b: round(a - b, 2) if a is not None and b is not None else None
    D = lambda x: round(x["dur"], 2) if x else None
    T = lambda x: x["ts"] if x else None
    r.update(total=d(T(lf), tk), key_down_up=d(tku, tk), key_to_intent=d(T(ls), tk),
             intent_to_restart=d(T(app), T(ls)), restart_to_doframe=d(T(df), T(app)),
             doframe_to_relayout=d(T(rel), T(df)), relayout_app=D(rel), relayout_sys=D(srel),
             relayout_queue=d(T(srel), T(rel)), createSC=D(csc),
             relayout_to_draw=d(T(draw), (rel["ts"] + rel["dur"]) if rel else None), draw_total=D(draw),
             dequeue=D(dq), alloc=D(al), alloc_thread=al["tname"] if al else None, lock=D(lk),
             ondraw=d(T(ul), (lk["ts"] + lk["dur"]) if lk else None), unlock=D(ul), queue=D(qb),
             set_surface=D(ss), egl_swap=D(egl), egl_swap_thread=egl["tname"] if egl else None,
             report_to_finish=d(T(fd), T(rdf)), finish_to_F=d(T(lf), T(fd)),
             draw_end_to_F=d(T(lf), (draw["ts"] + draw["dur"]) if draw else None),
             blast_queue=("#" + blast.group(1)) if blast else None, realloc=realloc["name"] if realloc else None,
             set_process_group=D(spg), visibility_after_relayout=(vis["ts"] > rel["ts"]) if vis and rel else None,
             renderer="hardware" if ss or egl else ("software" if lk else None))
    # every allocation of the launcher process from the intent to 200 ms after the first frame
    if ls:
        hi = (lf["ts"] + 200) if lf else ls["ts"] + 1000
        allocs = [x for x in S if x["pid"] == apid and x["name"] == "allocateHelper" and ls["ts"] <= x["ts"] <= hi]
        r["allocs_n"] = len(allocs)
        r["allocs_before_frame"] = sum(1 for x in allocs if lf and x["ts"] < lf["ts"])
        r["allocs"] = "; ".join(f"{x['ts'] - ls['ts']:.1f}+{x['dur']:.1f}@{x['tname']}" for x in allocs)
        r["allocs_ms"] = round(sum(x["dur"] for x in allocs), 2)
        hv = [c["ts"] for c in C if c["name"].startswith("HW_VSYNC") and ls["ts"] - 50 <= c["ts"] <= hi]
        r["hw_vsync_max_gap"] = round(max((b - a for a, b in zip(hv, hv[1:])), default=0), 2) if hv else None
    # scheduler view of the longest critical step (diagnostic categories only)
    r["has_sched"] = bool(sched)
    crit = [(n, x) for n, x in (("alloc", al), ("lock", lk), ("unlock", ul), ("set_surface", ss), ("egl_swap", egl),
                                ("dequeue", dq), ("relayout_app", rel)) if x]
    if crit:
        name, x = max(crit, key=lambda nx: nx[1]["dur"])
        r["longest_step"] = name
        r["longest_step_ms"] = round(x["dur"], 2)
        r["longest_step_thread"] = x["tname"]
        if sched:
            r["longest_step_states"] = json.dumps(thread_states(sched, x["tid"], x["ts"], x["ts"] + x["dur"]), sort_keys=True)
            b = [p for t, fn, tid, _, p in other if fn == "binder_transaction" and tid == x["tid"] and x["ts"] <= t <= x["ts"] + x["dur"]]
            r["longest_step_binder"] = len(b)
            r["longest_step_binder_dest"] = "; ".join(sorted({(re.search(r"dest_proc=(\d+)", p) or [None, "?"])[1] for p in b}))
    if ls and other:
        lo, hi = ls["ts"], (lf["ts"] if lf else ls["ts"] + 1000)
        beg = {}
        rec_ms, rec_n = 0.0, 0
        for t, fn, tid, _, _ in other:
            if fn == "mm_vmscan_direct_reclaim_begin":
                beg[tid] = t
            elif fn == "mm_vmscan_direct_reclaim_end" and tid in beg:
                t0 = beg.pop(tid)
                if t >= lo and t0 <= hi:
                    rec_n += 1
                    rec_ms += min(t, hi) - max(t0, lo)
        r["direct_reclaim_n"], r["direct_reclaim_ms"] = rec_n, round(rec_ms, 2)
    r["auto_class"] = classify(r)
    return r


def classify(r):
    tot = r.get("total")
    g = lambda k: r.get(k) or 0
    if tot is None:
        return "?"
    if tot <= SLOW_MS:
        return "fast"
    if tot > 120:
        return "G"
    if g("key_to_intent") > 20 or g("key_down_up") > 20:
        return "F"
    if g("alloc") > 10:
        return "A"
    if g("lock") > 10 or g("unlock") > 10:
        return "B"
    if g("set_surface") > 10 or g("egl_swap") > 10:
        return "H"
    if g("relayout_app") > 15:
        return "C"
    if g("restart_to_doframe") > 25:
        return "D"
    if r.get("visibility_after_relayout") and g("relayout_to_draw") > 10:
        return "E"
    return "other"


def package_for(path, override=None):
    if override:
        return override
    base = os.path.basename(path)
    try:
        ls = json.loads((ROOT / "launchers.json").read_text())["launchers"]
    except (OSError, ValueError, KeyError):
        ls = []
    best = None
    for L in ls:
        if re.match(re.escape(L["id"]) + r"-(slow|fast)-", base) and (best is None or len(L["id"]) > len(best["id"])):
            best = L
    return best["pkg"] if best else "io.github.akonan.tachyon"


def main(argv):
    as_csv = "--csv" in argv
    pkg = None
    files = []
    it = iter(argv)
    for x in it:
        if x == "--pkg":
            pkg = next(it)
        elif x != "--csv":
            files.append(x)
    rows = [analyse(f, package_for(f, pkg)) for f in sorted(files)]
    if as_csv:
        cols = []
        for r in rows:
            cols += [k for k in r if k not in cols]
        w = csv.DictWriter(sys.stdout, fieldnames=cols)
        w.writeheader()
        w.writerows(rows)
    else:
        print(json.dumps(rows, indent=1))


if __name__ == "__main__":
    main(sys.argv[1:])
