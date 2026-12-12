"""The metrics. Each function performs ONE measurement and returns a list of result dicts
{metric, value, unit, status, reason, extra}. status: ok | invalid (measured, but the state
check failed: kept and flagged) | failed (no value) | na (not applicable to this launcher)."""
import re
import time

import hostmem
import systrace as trace
from device import HEAVY_PKG, HOME_Q

FAST_TRACES = 10  # --keep-home-traces: fast returns saved per launcher and scale (home-tail plan change 2; was 3)


def row(metric, value, unit="ms", status="ok", reason=None, **extra):
    return {"metric": metric, "value": value, "unit": unit, "status": status, "reason": reason, "extra": extra}


def _amw(out):
    g = lambda k: (re.search(rf"^{k}: (\S+)", out, re.M) or [None, None])[1]
    return g("TotalTime"), g("WaitTime"), g("LaunchState")


def _same_component(got, want):
    """am start -W 'Activity:' (pkg/.Act or pkg/full.Act) against the launcher's component."""
    if not got or not want:
        return None
    full = lambda c: (lambda p, a: f"{p}/{p}{a}" if a.startswith(".") else c)(*c.split("/", 1))
    return full(got) == full(want)


def failed_rows(metrics, reason, status="failed", **extra):
    """One failed row for EVERY metric a measurement would have produced, so a derived metric
    never shows fewer attempts than its parent (review finding: failures vanished from them)."""
    return [row(m, None, unit=u, status=status, reason=reason, **extra) for m, u in metrics]


def _am_rows(prefix, out, want_state, component=None):
    total, wait, state = _amw(out)
    # The activity that reported drawn: a launcher that shows a welcome or settings page instead of
    # its home screen (Pie's PreferencesActivity on the Palma) would otherwise be timed as "home".
    shown = (re.search(r"^Activity: (\S+)", out, re.M) or [None, None])[1]
    if total is None:
        return failed_rows([(f"{prefix}_total_ms", "ms"), (f"{prefix}_wait_ms", "ms")],
                           "no TotalTime: " + out.strip()[-200:], launch_state=state, activity=shown)
    st, rs = ("ok", None) if state == want_state else ("invalid", f"LaunchState={state}, expected {want_state}")
    if st == "ok" and _same_component(shown, component) is False:
        st, rs = "invalid", f"showed {shown}, expected {component}"
    return [row(f"{prefix}_total_ms", int(total), status=st, reason=rs, launch_state=state, activity=shown),
            row(f"{prefix}_wait_ms", int(wait) if wait else None, status=st, reason=rs, launch_state=state, activity=shown)]


# ---------------------------------------------------------------------------- 1-2. start times
def reset_home(dev, cfg):
    """Untimed HOME press before every start measurement: the launcher is then in the system's home
    task, as after any normal use. Without it, a NEW_TASK|CLEAR_TASK warm start leaves the launcher in
    a *standard* task: the next warm start alternated between two states (Olauncher ~28 / ~95 ms on
    every other repetition in full-1) and the first HOME press after the start blocks re-created the
    activity (a WARM launch inside the HOT HOME series)."""
    dev.key("KEYCODE_HOME")
    time.sleep(cfg.home_reset_s)


def cold_start(dev, L, cfg):
    """am start -S -W through the HOME intent, from the heavy app (launcher process killed)."""
    reset_home(dev, cfg)
    dev.heavy(1.0)
    out = dev.adb.sh(f"am start -S -W {HOME_Q} -n {L['component']}")
    time.sleep(cfg.settle)
    return _am_rows("cold_start", out, "COLD", L["component"])


def warm_start(dev, L, cfg):
    """Process alive, activity destroyed and re-created (NEW_TASK|CLEAR_TASK)."""
    reset_home(dev, cfg)
    dev.heavy(1.0)
    if not dev.adb.dry_run and not dev.pidof(L["package"]):
        dev.adb.sh(f"am start -W {HOME_Q} -n {L['component']}")  # bring the process up first
        dev.heavy(1.0)
    out = dev.adb.sh(f"am start -W -f 0x10008000 {HOME_Q} -n {L['component']}")
    time.sleep(cfg.settle)
    return _am_rows("warm_start", out, "WARM", L["component"])


def hot_start(dev, L, cfg):
    """Process and activity alive; the HOME intent brings it to the front (same path as HOME)."""
    reset_home(dev, cfg)
    dev.heavy(1.0)
    out = dev.adb.sh(f"am start -W {HOME_Q} -n {L['component']}")
    time.sleep(cfg.settle)
    return _am_rows("hot_start", out, "HOT", L["component"])


# ---------------------------------------------------------------------------- renderer probe (Tachyon)
TACHYON_PKG = "io.github.akonan.tachyon"


def expected_renderer(L):
    """home.renderer the adapter's block_prep puts in config.json ('window' when it deletes the file);
    None for launchers that are not Tachyon or whose adapter does not say."""
    if L.get("package") != TACHYON_PKG:
        return None
    for st in L["adapter"].get("block_prep") or []:
        cmd = st.get("cmd") or ""
        m = re.search(r'renderer\\?"?:\s*\\?"(\w+)', cmd)
        if m:
            return m.group(1)
        if "rm -f" in cmd and "config.json" in cmd:
            return "window"
    return None


def tachyon_renderer(dev, L):
    """Read-only probe after a measured repetition (outside its timed interval): the renderer that
    actually draws Tachyon's window (`dumpsys activity`, line `renderer config=.. hwWindow=.. vri=hw|sw
    layer=none|software|hardware`, from LauncherActivity.dump), plus the process id. `ok` = config,
    ViewRootImpl renderer and root layer type all match what the adapter configured. APKs without the
    line give `vri: None` and `ok: None` (not verifiable)."""
    exp = expected_renderer(L)
    out = dev.adb.q(f"dumpsys activity {L['component']} 2>/dev/null | grep -E '^ *renderer config='")
    pid = dev.pidof(L["package"])
    lines = [ln.strip() for ln in out.splitlines() if ln.strip()]
    live = [ln for ln in lines if "finishing=false" in ln] or lines
    rec = {"expected": exp, "pid": pid or None, "instances": len(lines), "config": None, "vri": None, "layer": None, "ok": None}
    if live:
        kv = dict(t.split("=", 1) for t in live[-1].split()[1:] if "=" in t)
        rec.update(config=kv.get("config"), vri=kv.get("vri"), layer=kv.get("layer"), hw_window=kv.get("hwWindow") == "true")
        if exp:
            want_vri = "sw" if exp == "window" else "hw"
            want_layer = "software" if exp == "layer" else "none"
            rec["ok"] = rec["config"] == exp and rec["vri"] == want_vri and rec["layer"] == want_layer
    return rec


# ---------------------------------------------------------------------------- 3. HOME return
HOME_METRICS = [("home_first_frame_ms", "ms"), ("home_settled_ms", "ms")]


def home_window_info(dev, pkg):
    """Window attributes of the launcher's main window that decide which WM transition the system
    plays on HOME (a home window that shows the wallpaper gets the wallpaper-open animation; an
    opaque one without SHOW_WALLPAPER gets the plain activity-open animation with an
    `animation-background`). Recorded per block on every HOME row.
    `fmt`: the window's pixel format from the LayoutParams dump (home-tail plan change 3: an RGB_565 variant must
    read `RGB_565` here). LayoutParams.toString omits `fmt=` for PixelFormat.OPAQUE, so an attributes line
    (`ty=`) without it is recorded as `OPAQUE` with fmt_printed false; None = no attributes line found."""
    out = dev.adb.q(f"dumpsys window windows | grep -A6 'Window{{.* {pkg}/'")
    fl = (re.search(r"\bfl=([^\n]*)", out) or [None, ""])[1]
    fm = re.search(r"\bfmt=(\S+)", out)
    fmt = fm.group(1) if fm else ("OPAQUE" if re.search(r"\bty=", out) else None)
    return {"show_wallpaper": "SHOW_WALLPAPER" in fl, "hw_accelerated_flag": "HARDWARE_ACCELERATED" in fl,
            "translucent_fmt": "fmt=TRANSPARENT" in out or "fmt=TRANSLUCENT" in out,
            "fmt": fmt, "fmt_printed": bool(fm),
            "window_anim_res": (re.search(r"wanim=(0x[0-9a-f]+)", out) or [None, None])[1], "flags": fl.strip()[:200]}


# gralloc / PixelFormat codes seen in the SurfaceFlinger buffer list
PIXEL_FORMATS = {"1": "RGBA_8888", "2": "RGBX_8888", "3": "RGB_888", "4": "RGB_565", "22": "RGBA_F16", "0x16": "RGBA_F16",
                 "43": "RGBA_1010102", "0x2b": "RGBA_1010102", "34": "YCBCR_420_888", "0x22": "YCBCR_420_888"}


def parse_sf_buffers(text, pkg, component):
    """The 'Allocated buffers' / 'GraphicBufferAllocator buffers' section of `dumpsys SurfaceFlinger`:
    [{handle, size_kib, w, stride, h, layers, format, format_name, usage, requestor}], the launcher's entries
    (requestor `VRI[<Activity>]...` or containing the package), and the launcher's layer lines. Lenient: the
    section layout differs between releases, so the raw dump is always saved next to it.
    Caveat: SurfaceFlinger's allocator list holds the buffers allocated in SurfaceFlinger's own process; a
    BLAST queue's buffers are allocated in the app, so they may only show up in the layer lines."""
    lines = text.splitlines()
    start = next((i for i, l in enumerate(lines) if "Allocated buffers" in l or "GraphicBufferAllocator buffers" in l), None)
    entries, total = [], None
    if start is not None:
        for l in lines[start + 1:]:
            if l.strip().startswith("Total allocated"):
                total = l.strip()
                break
            f = [x.strip() for x in l.replace(": ", " | ", 1).split("|")] if "|" in l else []
            dims = re.search(r"(\d+) \(\s*(\d+)\) x (\d+)", l)
            size = re.search(r"([\d.]+) Ki?B", l)
            if len(f) < 6 or not dims or not size:
                continue
            fmt = f[-3].lower()
            entries.append({"handle": f[0], "size_kib": float(size.group(1)), "w": int(dims.group(1)),
                            "stride": int(dims.group(2)), "h": int(dims.group(3)), "layers": f[-4], "format": f[-3],
                            "format_name": PIXEL_FORMATS.get(fmt, PIXEL_FORMATS.get(fmt.lstrip("0") or "0")),
                            "usage": "0x" + f[-2].lower().replace("0x", "").replace(" ", ""), "requestor": f[-1]})
    short = component.split("/", 1)[-1].rsplit(".", 1)[-1] if component else None
    mine = [e for e in entries if (short and f"VRI[{short}]" in e["requestor"]) or pkg in e["requestor"]]
    layer_lines = []
    for l in lines:
        if (pkg in l or (short and f"VRI[{short}]" in l)) and l.strip() not in layer_lines:
            layer_lines.append(l.strip()[:300])
            if len(layer_lines) >= 40:
                break
    return {"section_found": start is not None, "n_entries": len(entries), "total_line": total,
            "launcher_entries": mine[:12], "n_launcher_entries": len(mine), "layer_lines": layer_lines}


def sf_buffers(dev, L, cfg):
    """--sf-buffers (home-tail plan change 5, E0 only): after the block's warm-up return, save `dumpsys
    SurfaceFlinger` to logs/<session>-sf-buffers/ and return the parsed buffer list (read-only on the device)."""
    out = dev.adb.q("dumpsys SurfaceFlinger", timeout=120)
    cfg.sf_dir.mkdir(parents=True, exist_ok=True)
    name = f"r{getattr(cfg, 'cur_round', 0)}-{getattr(dev, 'anim', None)}x-{L['id']}-{time.strftime('%H%M%S')}.txt"
    (cfg.sf_dir / name).write_text(out)
    r = parse_sf_buffers(out, L["package"], L.get("component"))
    r["file"] = name
    return r


def home_warmup(dev, L, cfg):
    """One untimed (but recorded, status `warmup`) HOME return before each block's HOME series, so
    every measured return starts from the same state. Also reads the launcher's window flags here
    (the launcher has just been on top, so its window exists), the host memory state of this block
    (extra.host.block on every HOME row) and, with --sf-buffers, the SurfaceFlinger buffer list after the
    warm-up return (extra.sf_buffers)."""
    pid = getattr(cfg, "emu_pid", None)
    if pid and not dev.adb.dry_run:
        snap = hostmem.block_snapshot(pid)
        if getattr(cfg, "host_regime", None):
            ok, failed, _ = hostmem.check_regime(cfg.host_regime, snap)
            snap.update(regime=cfg.host_regime, regime_ok=ok, regime_failed=failed)
        cfg.host_block[L["id"]] = snap
    if not dev.adb.dry_run:
        dev.key("KEYCODE_HOME")
        time.sleep(cfg.home_reset_s)
        cfg.home_window[L["id"]] = home_window_info(dev, L["package"])
    rows = home_return(dev, L, cfg)
    if getattr(cfg, "sf_buffers", False):
        if dev.adb.dry_run:
            print(f"DRY-RUN: dumpsys SurfaceFlinger (read-only) after the warm-up return -> {cfg.sf_dir}/")
        else:
            try:
                cfg.sf_last[L["id"]] = sf_buffers(dev, L, cfg)
            except Exception as e:  # diagnostics only: never fail the block
                cfg.sf_last[L["id"]] = {"error": f"{type(e).__name__}: {e}"}
            for r in rows:
                r["extra"]["sf_buffers"] = cfg.sf_last[L["id"]]
    for r in rows:
        r["extra"]["warmup_status"] = r["status"]
        r["status"] = "warmup"
        r["reason"] = "declared warm-up repetition before the HOME series (not in statistics)" + (f"; {r['reason']}" if r["reason"] else "")
    return rows


def home_return(dev, L, cfg):
    """Real HOME key from the heavy app, measured in a system trace: key -> launcher first frame
    (`launching:` slice end) and key -> WM transition finished (what you see settle at 1x).
    The launch kind reported by the system must be HOT (activity alive, brought to front); a
    WARM/COLD return is kept as `invalid` with its kind."""
    dev.heavy(1.2)
    trace.start(dev.adb)
    # host readings (home-tail plan change 1): host /proc only, outside the device-side timed interval
    pid = getattr(cfg, "emu_pid", None) if not dev.adb.dry_run else None
    h0 = hostmem.return_snapshot(pid) if pid else None
    dev.adb.sh(f"{trace.marker_cmd('home')}; input keyevent KEYCODE_HOME; sleep {cfg.home_wait:.2f}")
    h1 = hostmem.return_snapshot(pid) if pid else None
    txt = trace.stop(dev.adb)
    if dev.adb.dry_run:
        return []
    host = None
    if pid:
        host = hostmem.return_delta(pid, h0, h1)
        host["block"] = getattr(cfg, "host_block", {}).get(L["id"])
    ev = trace.parse(txt)
    t0 = trace.marker(ev, "home")
    win = getattr(cfg, "home_window", {}).get(L["id"])
    hx = {"host": host} if pid else {}
    if t0 is None:
        return failed_rows(HOME_METRICS, "trace marker missing (trace empty?)", **hx)
    tk = trace.first_key_after(ev, t0)
    s, f, kind = trace.launching(ev, L["package"], t0)
    if tk is None or s is None or f is None:
        return failed_rows(HOME_METRICS, f"key={tk is not None} launching_start={s is not None} end={f is not None}", **hx)
    te = trace.transition_end(ev, tk, f + 50)
    tinfo = trace.transition_info(ev, tk, (te or f) + 1)
    st, rs = ("ok", None) if kind == "hot" else ("invalid", f"launch kind {kind}, expected hot")
    keep = getattr(cfg, "keep_home_traces", 0)
    if keep:  # diagnostics only: after the measurement, so it cannot change the measured return
        k = (L["id"], getattr(dev, "anim", None))
        slow = f - tk > keep
        if slow or cfg.home_trace_fast.get(k, 0) < getattr(cfg, "home_trace_fast_quota", FAST_TRACES):
            if not slow:
                cfg.home_trace_fast[k] = cfg.home_trace_fast.get(k, 0) + 1
            cfg.home_trace_dir.mkdir(parents=True, exist_ok=True)
            name = f"{L['id']}-{'slow' if slow else 'fast'}-{time.strftime('%H%M%S')}-{round(f - tk)}ms.txt"
            (cfg.home_trace_dir / name).write_text(txt)
            hx["trace_file"] = name
    rows = [row("home_first_frame_ms", round(f - tk, 2), status=st, reason=rs, launch_kind=kind,
                key_to_intent_ms=round(s - tk, 2), window=win, transition=tinfo, **hx)]
    if te:
        rows.append(row("home_settled_ms", round(te - tk, 2), status=st, reason=rs, launch_kind=kind,
                        window=win, transition=tinfo, **hx))
    else:
        rows.append(row("home_settled_ms", None, status="failed", reason="no WM transition slice", launch_kind=kind, **hx))
    return rows


# ---------------------------------------------------------------------------- 4. search -> app
SEARCH_METRICS = [("search_input_to_intent_ms", "ms"), ("search_decisive_input_to_frame_ms", "ms"),
                  ("search_user_steps", "steps"), ("search_to_app_ms", "ms"), ("search_to_app_ex_wait_ms", "ms"),
                  ("search_key_to_intent_ms", "ms")]
OPEN_METRICS = [("search_open_to_ready_ms", "ms")]
# Search variants (cfg.targets entries carry "mode"; the row variant is "<qid>" for hw, "<qid>-<mode>" otherwise):
#   hw    hardware key events (`input keyevent`) with the device's default IME; target force-stopped (as in full-1/2)
#   soft  the real soft keyboard (cfg.ime: Gboard on the emulator) is tapped key by key; Enter in the adapter's
#         submit becomes a tap on the IME action key; the untimed open settle is replaced by a timed window in
#         which `search_open_to_ready_ms` is measured
#   warm  as hw, but the target is NOT force-stopped: it is started (untimed) before the journey, so the
#         launch from search finds its process and activity alive
MODES = ("hw", "soft", "warm")


def variant_id(tgt):
    m = tgt.get("mode", "hw")
    return tgt.get("id", "q1") if m == "hw" else f"{tgt.get('id', 'q1')}-{m}"


def _qx(tgt):
    return dict(query_id=tgt.get("id"), variant=variant_id(tgt), query=tgt["query"], input_mode=tgt.get("mode", "hw"))


def soft_typing_script(cfg, query, gap_ms):
    """Taps on the soft keyboard, one per character, each preceded by a trace marker (bench:key:i)."""
    keys = cfg.ime["keys"]
    parts = []
    for i, ch in enumerate(query.lower(), 1):
        if ch not in keys:
            raise ValueError(f"no soft-keyboard position for {ch!r}")
        x, y = keys[ch]
        parts.append(f"echo 'I|0|bench:key:{i}' > /sys/kernel/tracing/trace_marker")
        parts.append(f"input tap {x} {y}")
        parts.append(f"sleep {gap_ms / 1000:.3f}")
    return "; ".join(parts)


def _open_soft(dev, L, cfg, s_ad, ctx, tgt):
    """Open search with the soft keyboard and time it: from the END of the timed open input (its last system-side
    input interception: the finger lifting after a swipe or tap, or the HOME key's up event) to the keyboard at rest
    (systrace.ime_ready). Signed: negative = the keyboard was at rest before the gesture ended (a launcher that
    opens search during the swipe). The timed input is the adapter's `search.soft_open_timed` step (1-based; default
    the last `soft_open`/`open` step); adapters without open steps (field focused on Home, e.g. MinimalSF) are timed
    from the HOME key. The keyboard must still be shown at the end of the window (`mInputShown=true`).
    Replaces the untimed open settle for this variant. Returns (rows, ok)."""
    steps = s_ad.get("soft_open", s_ad.get("open", []))
    trace.start(dev.adb)
    if not steps:
        dev.adb.sh(f"{trace.marker_cmd('open:1')}; input keyevent KEYCODE_HOME")
    else:
        for i, st in enumerate(steps, 1):
            dev.adb.sh(trace.marker_cmd(f"open:{i}"))
            dev.run_steps([st], ctx)
    time.sleep(cfg.open_window_s)
    txt = trace.stop(dev.adb)
    shown = "mInputShown=true" in dev.adb.q("dumpsys input_method | grep -m1 mInputShown")
    if dev.adb.dry_run:
        return [], True
    ev = trace.parse(txt)
    marks = trace.markers(ev, "open:")
    q = _qx(tgt)
    if not marks:
        return failed_rows(OPEN_METRICS, "trace marker missing (open)", **q), False
    timed = min(s_ad.get("soft_open_timed", len(marks)), len(marks))
    t_first = trace.first_input_after(ev, marks[0][1])
    t_mark = marks[timed - 1][1]
    t_next = marks[timed][1] if timed < len(marks) else float("inf")
    t_in = trace.first_input_after(ev, t_mark)
    if t_in is None or t_in >= t_next:
        return failed_rows(OPEN_METRICS, "no input interception after the timed open marker", **q), False
    ready, sig, det = trace.ime_ready(ev, t_in)
    if ready is None or not shown:
        why = "did not appear" if ready is None else "appeared but was hidden again"
        return failed_rows(OPEN_METRICS, f"keyboard {why} within {cfg.open_window_s:.1f} s of the timed open input "
                                         f"(step {timed}; {det})", **q), False
    ins = [t for t, ty, _, p in ev if t_in <= t < t_next and ty == "B" and
           (p.startswith("interceptKeyBeforeQueueing") or p.startswith("interceptMotionBeforeQueueing"))]
    t_end = ins[-1] if ins else t_in
    return [row("search_open_to_ready_ms", round(ready - t_end, 2), ready_signal=sig, open_inputs=len(marks), timed_step=timed,
                from_input_start_ms=round(ready - t_in, 2), gesture_ms=round(t_end - t_in, 2),
                from_first_open_input_ms=round(ready - t_first, 2) if t_first is not None else None,
                open_from="HOME key" if not steps else f"open step {timed}", ime=cfg.ime.get("component"), **det, **q)], True


def search_to_app(dev, L, cfg, target=None):
    """One search journey for one query and variant (cfg.targets: q1 zeni, q2 sumo, q3 orre, q4 jasm,
    q5 vk, q6 mqrlin; modes hw / soft / warm, see MODES).
    Primary results (review finding: the first-key metric mostly measured the harness's typing
    cadence): `search_user_steps` and `search_decisive_input_to_frame_ms`, with
    `search_input_to_intent_ms` (decisive input -> launch intent: the launcher's own latency).
    `search_to_app_ms` (first key -> target first frame, at the scripted ~160 ms per key) is kept as a
    derived figure; `search_to_app_ex_wait_ms` subtracts the adapter's fixed scripted pauses (e.g. 300 ms
    before tapping a result), which are harness time, not launcher time.
    Statuses: ok; failed (the target was not launched and nothing else was: "no launch"); wrong_app
    (another app was launched first: its package is in extra.wrong_package, and it costs the user an app
    start, a HOME press and a retry)."""
    ad = L["adapter"]
    tgt = target or cfg.target
    mode = tgt.get("mode", "hw")
    q = _qx(tgt)
    metrics_list = SEARCH_METRICS + (OPEN_METRICS if mode == "soft" else [])
    if not ad.get("search", {}).get("supported", False):
        return failed_rows(metrics_list, ad.get("search", {}).get("na_reason", "no search"), status="na", **q)
    s_ad = ad["search"]
    ctx = dict(cfg.ctx, launcher=L["id"], package=L["package"], query=tgt["query"], target_label=tgt["label"],
               qid=tgt.get("id", "q1"))
    out = []
    if mode == "warm":
        # process and activity of the target alive before the journey (started untimed, then left)
        dev.adb.sh(f"am start -W -n {tgt['package']}/android.app.Activity >/dev/null")
    else:
        dev.adb.sh(f"am force-stop {tgt['package']}")
    dev.heavy(1.0)
    if mode == "soft":
        ctx["qid"] = variant_id(tgt)  # calibrated result positions are per soft variant (keyboard on screen)
        if s_ad.get("soft_open", s_ad.get("open")):  # without open steps the HOME key is the timed open input
            dev.key("KEYCODE_HOME")
            time.sleep(1.2)
        orows, ok = _open_soft(dev, L, cfg, s_ad, ctx, tgt)
        if not ok:
            dev.adb.sh("input keyevent KEYCODE_BACK; input keyevent KEYCODE_HOME")
            return orows + failed_rows(SEARCH_METRICS, "soft keyboard not ready: " + (orows[0]["reason"] if orows else "?"), **q)
        out += orows
        script = [soft_typing_script(cfg, tgt["query"], cfg.gap_ms)]
    else:
        dev.key("KEYCODE_HOME")
        time.sleep(1.2)
        dev.run_steps(s_ad.get("open", []), ctx)
        time.sleep(s_ad.get("open_settle_ms", 1000) / 1000)
        script = [dev.typing_script(tgt["query"], cfg.gap_ms, markers=True)]
    scripted_wait = sum(st.get("ms", 0) for st in s_ad.get("submit", []) if st["op"] == "sleep")
    for st in s_ad.get("submit", []):
        if st["op"] == "tap_calibrated" and not dev.adb.dry_run and \
                not dev.calib.get(L["id"], {}).get(f"{st['key']}@{ctx['qid']}"):
            err = (cfg.calib_errors.get(L["id"], {}) or {}).get(ctx["qid"], "no calibration")
            dev.adb.sh("input keyevent KEYCODE_BACK; input keyevent KEYCODE_HOME")
            return out + failed_rows(SEARCH_METRICS, f"target not launched (no launch): the target was not among the "
                                                     f"results when the result tap was calibrated ({err[:160]})", **q)
    for i, st in enumerate(s_ad.get("submit", []), 1):
        if mode == "soft" and st["op"] == "key" and st.get("code") == "KEYCODE_ENTER":
            ax, ay = cfg.ime["keys"]["action"]
            c = f"input tap {ax} {ay}"  # the IME action key (editor action), not a hardware Enter
        else:
            c = dev.step_cmd(st, ctx)
        if c and st["op"] == "sleep":
            script.append(c)
        elif c:
            script.append(f"echo 'I|0|bench:submit:{i}' > /sys/kernel/tracing/trace_marker; {c}")
    script.append(f"sleep {cfg.search_wait:.2f}")
    trace.start(dev.adb)
    dev.adb.sh("; ".join(script))
    txt = trace.stop(dev.adb)
    if dev.adb.dry_run:
        return []
    ev = trace.parse(txt)
    first_in = trace.first_input_after if mode == "soft" else trace.first_key_after
    t1 = trace.marker(ev, "key:1")
    tk = first_in(ev, t1) if t1 is not None else None
    s, f, kind = trace.launching(ev, tgt["package"], t1 or 0)
    open_steps = (s_ad.get("soft_open_steps", s_ad.get("open_steps", len(s_ad.get("open", [])))) if mode == "soft"
                  else s_ad.get("open_steps", len(s_ad.get("open", []))))
    marks = sorted(trace.markers(ev, "key:") + trace.markers(ev, "submit:"), key=lambda x: x[1])
    # wrong app: another app's launch started before the target's (or instead of it)
    others = [(t, p) for t, p in trace.launches_after(ev, t1 or 0)
              if p not in (tgt["package"], L["package"]) and (s is None or t < s)]
    if others:
        tw, wpkg = others[0]
        before = [(n, t) for n, t in marks if t < tw]
        dname, dmark = before[-1] if before else (None, None)
        tdw = trace.first_input_after(ev, dmark) if dmark is not None else None
        wkeys = sum(1 for n, _ in before if n.startswith("key:"))
        wtaps = sum(1 for n, _ in before if n.startswith("submit:"))
        lab = (cfg.labels or {}).get(wpkg)
        reason = (f"wrong app launched: {wpkg}" + (f" ({lab})" if lab else "") + f" after {dname}"
                  + ("; the target was launched later" if s is not None else ""))
        return out + failed_rows(SEARCH_METRICS, reason, status="wrong_app", wrong_package=wpkg,
                                 wrong_label=lab, wrong_after_input=dname, wrong_keys=wkeys, wrong_submit_steps=wtaps,
                                 wrong_user_steps=open_steps + wkeys + wtaps,
                                 wrong_input_to_intent_ms=round(tw - tdw, 2) if tdw is not None and tdw <= tw else None, **q)
    if tk is None or s is None or f is None:
        top = dev.top()
        return out + failed_rows(SEARCH_METRICS, f"target not launched (no launch; key={tk is not None} start={s is not None} "
                                                 f"end={f is not None}; top={top[0]})", **q)
    inputs_before = [(n, t) for n, t in marks if t < s]
    keys = sum(1 for n, _ in inputs_before if n.startswith("key:"))
    taps = sum(1 for n, _ in inputs_before if n.startswith("submit:"))
    steps = open_steps + keys + taps
    # The decisive input: the last scripted input (key or submit tap) injected before the launch
    # intent; its time is the first system-side input interception after that input's marker.
    # decisive -> first frame removes the typing cadence and isolates the launcher's own latency.
    dname, dmark = inputs_before[-1] if inputs_before else (None, None)
    td = trace.first_input_after(ev, dmark) if dmark is not None else None
    key_times = [first_in(ev, t) for n, t in marks if n.startswith("key:")]
    gaps = [round(b - a, 1) for a, b in zip(key_times, key_times[1:]) if a is not None and b is not None]
    # the scripted pause only counts if it happened before the launch (it sits before the submit tap)
    wait_in = scripted_wait if any(n.startswith("submit:") for n, _ in inputs_before) else 0
    st_, rs_ = "ok", None
    if mode == "warm" and kind not in ("hot", "warm"):
        st_, rs_ = "invalid", f"target launch kind {kind}, expected hot or warm (warm-target variant)"
    kw = dict(status=st_, reason=rs_, target_launch_kind=kind, **q)
    rows = [row("search_to_app_ms", round(f - tk, 2), keys=keys, submit_steps=taps, open_steps=open_steps,
                user_steps=steps, launch_kind=kind, key_to_intent_ms=round(s - tk, 2), decisive_input=dname,
                observed_key_gaps_ms=gaps, scripted_wait_ms=wait_in, **kw),
            row("search_to_app_ex_wait_ms", round(f - tk - wait_in, 2), scripted_wait_ms=wait_in, **kw),
            row("search_key_to_intent_ms", round(s - tk, 2), **kw),
            row("search_user_steps", steps, unit="steps", keys=keys, submit_steps=taps, open_steps=open_steps, **kw)]
    if td is not None and td <= s:
        rows.append(row("search_decisive_input_to_frame_ms", round(f - td, 2), decisive_input=dname,
                        input_to_intent_ms=round(s - td, 2), **kw))
        rows.append(row("search_input_to_intent_ms", round(s - td, 2), decisive_input=dname, **kw))
    else:
        for m in ("search_decisive_input_to_frame_ms", "search_input_to_intent_ms"):
            rows.append(row(m, None, status="failed", reason=f"no input interception found after marker {dname}", **q))
    return out + rows


# ---------------------------------------------------------------------------- 5. scroll jank
SCROLL_METRICS = [("scroll_janky_pct", "%"), ("scroll_deadline_missed_pct", "%"), ("scroll_janky_legacy_pct", "%"),
                  ("scroll_frames_per_fling", "frames"), ("scroll_frame_p50_ms", "ms"), ("scroll_frame_p90_ms", "ms"),
                  ("scroll_frame_p99_ms", "ms"), ("scroll_frames", "frames")]
GFX = {
    "frames": r"Total frames rendered: (\d+)",
    "janky": r"Janky frames: (\d+) \(([\d.]+)%\)",
    "janky_legacy": r"Janky frames \(legacy\): (\d+) \(([\d.]+)%\)",
    "deadline_missed": r"Number Frame deadline missed: (\d+)",
    "missed_vsync": r"Number Missed Vsync: (\d+)",
    "slow_ui": r"Number Slow UI thread: (\d+)",
    "slow_draw": r"Number Slow issue draw commands: (\d+)",
    "p50": r"50th percentile: (\d+)ms",
    "p90": r"90th percentile: (\d+)ms",
    "p95": r"95th percentile: (\d+)ms",
    "p99": r"99th percentile: (\d+)ms",
}


def parse_gfx(out):
    r = {}
    for k, rx in GFX.items():
        m = re.search(rx, out)
        if m:
            r[k] = float(m.group(2)) if k in ("janky", "janky_legacy") else int(m.group(1))
    hist = re.search(r"HISTOGRAM: (.*)", out)
    if hist:
        r["histogram"] = hist.group(1).strip()
    return r


def scroll_jank(dev, L, cfg):
    ad = L["adapter"]
    if not ad.get("app_list", {}).get("supported", False):
        return failed_rows(SCROLL_METRICS, ad.get("app_list", {}).get("na_reason", "no app list"), status="na")
    ctx = dict(cfg.ctx, launcher=L["id"], package=L["package"])
    dev.heavy(1.0)
    dev.key("KEYCODE_HOME")
    time.sleep(1.2)
    dev.run_steps(ad["app_list"]["open"], ctx)
    time.sleep(1.0)
    pkg = L["package"]
    dev.adb.sh(f"dumpsys gfxinfo {pkg} reset >/dev/null")
    x = int(dev.w * 0.5)
    y_lo, y_hi = int(dev.h * 0.78), int(dev.h * 0.30)
    flings = []
    # An adapter may declare that its list opens at the END (e.g. KISS stacks A..Z bottom-up):
    # the same fling pattern is then mirrored, so every launcher scrolls its list by the same
    # travel instead of half of the flings hitting the overscroll edge.
    # An adapter may also override the pattern (recorded on every row in extra.pattern) when the
    # default one leaves the list, e.g. Pie Launcher closes its drawer on a down-fling at the top.
    pattern = ad["app_list"].get("pattern") or cfg.scroll_pattern
    if ad["app_list"].get("reverse"):
        pattern = pattern.translate(str.maketrans("ud", "du"))
    for d in pattern:  # 'u' = content moves up (finger up), 'd' = down
        a, b = (y_lo, y_hi) if d == "u" else (y_hi, y_lo)
        flings.append(f"input swipe {x} {a} {x} {b} 90; sleep 0.8")
    dev.adb.sh("; ".join(flings) + "; sleep 0.5")
    out = dev.adb.sh(f"dumpsys gfxinfo {pkg}")
    top = dev.top()
    if dev.adb.dry_run:
        return []
    g = parse_gfx(out)
    if not g.get("frames"):
        return failed_rows(SCROLL_METRICS, "gfxinfo reported 0 frames (software-rendered window or list did not open)")
    st, rs = ("ok", None) if top[0] == pkg else ("invalid", f"top activity after flings: {top[0]}")
    ex = {"frames": g.get("frames"), "histogram": g.get("histogram"), "pattern": pattern, "flings": len(pattern),
          **{k: g.get(k) for k in ("janky_legacy", "deadline_missed", "missed_vsync", "slow_ui", "slow_draw")}}
    dm = g.get("deadline_missed")
    return [row("scroll_janky_pct", g.get("janky"), unit="%", status=st, reason=rs, **ex),
            row("scroll_deadline_missed_pct", round(100.0 * dm / g["frames"], 2) if dm is not None else None, unit="%",
                status=st if dm is not None else "failed", reason=rs if dm is not None else "no deadline-missed count"),
            row("scroll_janky_legacy_pct", g.get("janky_legacy"), unit="%", status=st, reason=rs),
            row("scroll_frames_per_fling", round(g["frames"] / len(pattern), 1), unit="frames", status=st, reason=rs),
            row("scroll_frame_p50_ms", g.get("p50"), status=st, reason=rs),
            row("scroll_frame_p90_ms", g.get("p90"), status=st, reason=rs),
            row("scroll_frame_p99_ms", g.get("p99"), status=st, reason=rs),
            row("scroll_frames", g.get("frames"), unit="frames", status=st, reason=rs)]


# ---------------------------------------------------------------------------- 6. memory + background
MEM_METRICS = [("mem_pss_kb", "kB"), ("mem_rss_kb", "kB"), ("mem_swap_pss_kb", "kB"), ("mem_pss_plus_swap_kb", "kB"), ("mem_java_heap_kb", "kB"), ("mem_native_heap_kb", "kB"),
               ("mem_gpu_mtrack_kb", "kB"), ("mem_so_mmap_kb", "kB"), ("bg_running_services", "count"),
               ("bg_alarms", "count"), ("bg_jobs", "count"), ("bg_open_sockets", "count")]
def memory(dev, L, cfg):
    pkg = L["package"]
    dev.heavy(1.0)
    dev.key("KEYCODE_HOME")
    if dev.adb.dry_run:
        print(f"DRY-RUN: idle {cfg.mem_idle}s on {pkg} home, then dumpsys meminfo/services/alarm/jobscheduler")
        return []
    time.sleep(cfg.mem_idle)
    top = dev.top()
    out = dev.adb.q(f"dumpsys meminfo {pkg}")
    g = lambda rx: int(m.group(1)) if (m := re.search(rx, out)) else None
    pss, rss = g(r"TOTAL PSS:\s+(\d+)"), g(r"TOTAL RSS:\s+(\d+)")
    # zram: the emulator swaps idle app memory; PSS alone then rewards whatever got swapped out
    swap = g(r"TOTAL SWAP(?: PSS| \(KB\)):\s+(\d+)")
    java, native, gfx = g(r"Java Heap:\s+(\d+)"), g(r"Native Heap:\s+(\d+)"), g(r"Graphics:\s+(\d+)")
    # Per-category PSS (first column of the detailed table), so GPU-path memory (EGL/GL mtrack,
    # driver .so mappings, Gfx dev) is visible instead of hidden in TOTAL PSS (review finding).
    cats = {}
    for line in out.splitlines():
        mm = re.match(r"\s*(Native Heap|Dalvik Heap|Dalvik Other|Stack|Ashmem|Gfx dev|Other dev|\.so mmap|\.jar mmap|"
                      r"\.apk mmap|\.ttf mmap|\.dex mmap|\.oat mmap|\.art mmap|Other mmap|EGL mtrack|GL mtrack|"
                      r"Other mtrack|Unknown)\s+(\d+)\s", line)
        if mm and mm.group(1) not in cats:
            cats[mm.group(1)] = int(mm.group(2))
    uid = (re.search(r"userId=(\d+)", dev.adb.q(f"dumpsys package {pkg} | grep -m1 userId")) or [0, None])[1]
    svc = dev.adb.q(f"dumpsys activity services {pkg}")
    services = sorted(set(re.findall(r"ServiceRecord\{\w+ u\d+ ([^ }]+)", svc)))
    alarms = dev.adb.q(f"dumpsys alarm | grep -c ' {pkg}'").strip()
    jobs = dev.adb.q(f"dumpsys jobscheduler | grep -cE 'JOB #u0a[0-9]+/[0-9]+: [0-9a-f]+ {pkg}/'").strip()
    sockets = 0
    if uid:
        for f in ("tcp", "tcp6", "udp", "udp6"):
            for line in dev.adb.q(f"cat /proc/net/{f}").splitlines()[1:]:
                p = line.split()
                if len(p) > 7 and p[7] == uid:
                    sockets += 1
    st, rs = ("ok", None) if top[0] == pkg else ("invalid", f"top after idle: {top[0]}")
    if pss is None:
        return failed_rows(MEM_METRICS, "no meminfo (process not running?)")
    bg = dict(services=services, alarms=int(alarms or 0), jobs=int(jobs or 0), sockets=sockets, idle_s=cfg.mem_idle)
    gpu_path = sum(cats.get(k, 0) for k in ("EGL mtrack", "GL mtrack", "Gfx dev"))
    return [row("mem_pss_kb", pss, unit="kB", status=st, reason=rs, java_heap_kb=java, native_heap_kb=native, graphics_kb=gfx,
                categories=cats, **bg),
            row("mem_java_heap_kb", java, unit="kB", status=st, reason=rs),
            row("mem_native_heap_kb", native, unit="kB", status=st, reason=rs),
            row("mem_gpu_mtrack_kb", gpu_path, unit="kB", status=st, reason=rs,
                note="EGL mtrack + GL mtrack + Gfx dev (0 with the swiftshader software GPU)"),
            row("mem_so_mmap_kb", cats.get(".so mmap"), unit="kB", status=st, reason=rs),
            row("mem_rss_kb", rss, unit="kB", status=st, reason=rs),
            row("mem_swap_pss_kb", swap, unit="kB", status=st, reason=rs),
            row("mem_pss_plus_swap_kb", pss + (swap or 0), unit="kB", status=st, reason=rs),
            row("bg_running_services", len(services), unit="count", status=st, reason=rs, services=services),
            row("bg_alarms", int(alarms or 0), unit="count", status=st, reason=rs),
            row("bg_jobs", int(jobs or 0), unit="count", status=st, reason=rs),
            row("bg_open_sockets", sockets, unit="count", status=st, reason=rs)]


# ---------------------------------------------------------------------------- 7. APK size / footprint
def footprint(dev, L, cfg):
    pkg = L["package"]
    rows = [row("apk_bytes", L["prov"].get("apk_bytes"), unit="bytes",
                status="ok" if L["prov"].get("apk_bytes") else "failed", reason=None if L["prov"].get("apk_bytes") else "no APK")]
    if dev.adb.dry_run:
        return rows
    path = [x[8:] for x in dev.adb.q(f"pm path {pkg}").splitlines() if x.startswith("package:")]
    code_dir = path[0].rsplit("/", 1)[0] if path else None
    su = dev.adb.q("su 0 id 2>/dev/null").strip()
    if code_dir and code_dir.startswith("/data/app/") and su.startswith("uid=0"):
        code = dev.adb.q(f"su 0 du -sk {code_dir}").split()
        oat = dev.adb.q(f"su 0 du -sk {code_dir}/oat 2>/dev/null").split()
        data = dev.adb.q(f"su 0 du -sk /data/data/{pkg} /data/user_de/0/{pkg} 2>/dev/null").split()
        data_kb = sum(int(v) for v in data[0::2] if v.isdigit())
        rows += [row("install_code_kb", int(code[0]) if code else None, unit="kB", oat_kb=int(oat[0]) if oat else None),
                 row("install_data_kb", data_kb, unit="kB")]
    else:
        rows.append(row("install_code_kb", None, unit="kB", status="na",
                        reason="system app (on read-only partition)" if code_dir and not code_dir.startswith("/data/app/")
                        else "needs root (su) to size /data"))
    return rows


METRICS = {
    "cold": cold_start, "warm": warm_start, "hot": hot_start, "home": home_return,
    "search": search_to_app, "scroll": scroll_jank, "memory": memory, "footprint": footprint,
}
ANIM_METRICS = ("cold", "warm", "hot", "home", "search", "scroll")
