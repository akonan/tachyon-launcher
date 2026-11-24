"""System-side tracing with the device's own `atrace` (text output, parsed on the host).

Everything measured here comes from system_server / InputDispatcher trace points that exist
for EVERY app, so the method is identical for every launcher (no in-app sections, no
profileable/debuggable requirement):

  key time      first `interceptKeyBeforeQueueing` (system_server) after our trace marker
  launch start  `S|<pid>|launching: <pkg>` (ActivityMetricsLogger; the HOME intent / app start)
  first frame   `F|<pid>|launching: <pkg>` (all windows of the launched activity drawn)
  settled       end of the WM shell `Transition|animating` slice of that transition
  keyboard ready  end of the framework's IME insets animation (`InsetsAsyncAnimation: ime` /
                `InsetsAnimation: ime`, run by InsetsController in the focused app for every app);
                fallback: the first IME window buffer latched by SurfaceFlinger after `IMS.showSoftInput`
"""
import re

CATEGORIES = "am wm gfx view input"
BUF_KB = 8192
# --trace-categories diag (home-tail experiment plan, harness change 4; E0 only): scheduler, binder and reclaim
# events so a stalled return shows what the stalled thread was doing. Decision sessions keep CATEGORIES as is,
# so their timings stay comparable with home-n200.
DIAG_CATEGORIES = "sched binder_driver memreclaim"
DIAG_BUF_KB = 16384
LINE = re.compile(r"\s(\d+\.\d+): tracing_mark_write: (.)\|(\d+)\|(.*)$")
_active = {"categories": CATEGORIES, "buf_kb": BUF_KB, "extra": ""}


def configure(extra=""):
    """Append extra atrace categories ('diag' = DIAG_CATEGORIES) for this process; any extra raises the per-CPU
    buffer to DIAG_BUF_KB. Returns the active {categories, buf_kb, extra}."""
    ex = DIAG_CATEGORIES if extra.strip() == "diag" else " ".join(extra.replace(",", " ").split())
    if ex and not re.fullmatch(r"[a-z0-9_ ]+", ex):
        raise ValueError(f"bad atrace categories {extra!r}")
    _active.update(categories=(CATEGORIES + (" " + ex if ex else "")), buf_kb=DIAG_BUF_KB if ex else BUF_KB, extra=ex)
    return dict(_active)


def active():
    return dict(_active)


def start(adb, buf_kb=None):
    adb.sh(f"atrace --async_start -c -b {buf_kb or _active['buf_kb']} {_active['categories']} >/dev/null 2>&1")


def stop(adb):
    return adb.sh("atrace --async_stop 2>/dev/null", timeout=120)


def marker_cmd(name):
    """Shell snippet that writes an instant marker into the trace (trace_marker is world-writable)."""
    return f"echo 'I|0|bench:{name}' > /sys/kernel/tracing/trace_marker"


def parse(text):
    ev = []
    for line in text.splitlines():
        m = LINE.search(line)
        if m:
            ev.append((float(m.group(1)) * 1000.0, m.group(2), int(m.group(3)), m.group(4)))
    return ev


def marker(ev, name):
    for t, ty, _, p in ev:
        if ty == "I" and p == f"bench:{name}":
            return t
    return None


def markers(ev, prefix):
    return [(p[len("bench:"):], t) for t, ty, _, p in ev if ty == "I" and p.startswith(f"bench:{prefix}")]


def first_key_after(ev, t0):
    for t, ty, _, p in ev:
        if t >= t0 and ty == "B" and p.startswith("interceptKeyBeforeQueueing"):
            return t
    return None


def first_input_after(ev, t0):
    """First key OR motion interception in system_server after t0 (keys and taps alike)."""
    for t, ty, _, p in ev:
        if t >= t0 and ty == "B" and (p.startswith("interceptKeyBeforeQueueing") or p.startswith("interceptMotionBeforeQueueing")):
            return t
    return None


def launching(ev, pkg, after):
    """(start, end, completed_kind) of the first `launching: <pkg>` async slice starting after `after`."""
    name = f"launching: {pkg}"
    start = cookie = None
    kind = None
    for t, ty, pid, p in ev:
        if start is None and ty == "S" and t >= after:
            parts = p.rsplit("|", 1)
            if parts[0] == name:
                start, cookie = t, (pid, parts[1] if len(parts) > 1 else "")
        elif start is not None and ty == "F":
            parts = p.rsplit("|", 1)
            if parts[0] == name and (pid, parts[1] if len(parts) > 1 else "") == cookie:
                return start, t, kind
        elif start is not None and ty == "I" and ":completed-" in p and pkg in p:
            kind = p.split(":completed-", 1)[1].split(":", 1)[0]
    return (start, None, kind) if start is not None else (None, None, None)


def transition_end(ev, t_from, t_until):
    """Latest end of a WM `Transition|animating` slice that began in [t_from, t_until]."""
    open_ = {}
    end = None
    for t, ty, pid, p in ev:
        if ty == "G" and p.startswith("Transition|animating|"):
            if t_from <= t <= t_until:
                open_[(pid, p.rsplit("|", 1)[1])] = t
        elif ty == "H" and p.startswith("Transition|"):
            key = (pid, p.rsplit("|", 1)[1])
            if key in open_:
                end = max(end or 0, t)
                del open_[key]
    return end


def transition_info(ev, t_from, t_until):
    """What the WM shell played for this HOME transition (review finding: home_settled clusters
    at ~266 vs ~530 ms at 1x and the rows could not say why): the committed transition type/id,
    the handler that animated it, and whether the wallpaper layer or a plain animation background
    was drawn (a home window without SHOW_WALLPAPER gets the opaque activity-open animation)."""
    info = {"committed": None, "handler": None, "wallpaper_drawn": False, "animation_background": False}
    for t, ty, _, p in ev:
        if not (t_from <= t <= t_until):
            continue
        if ty == "I" and p.startswith("Transition-") and p.endswith("-committed") and not info["committed"]:
            info["committed"] = p[len("Transition-"):-len("-committed")]
        elif ty == "I" and "#startAnimation" in p and not info["handler"]:
            info["handler"] = p
        elif ty == "B" and p.startswith("DrawLayer: Wallpaper"):
            info["wallpaper_drawn"] = True
        elif ty == "B" and p.startswith("DrawLayer: animation-background"):
            info["animation_background"] = True
    return info


IME_ANIM = re.compile(r"^Insets\w*Animation: ime$")


def launches_after(ev, after):
    """Every `launching: <pkg>` async slice that starts after `after`: [(start, pkg)] in time order."""
    out = []
    for t, ty, _, p in ev:
        if ty == "S" and t >= after and p.startswith("launching: "):
            out.append((t, p[len("launching: "):].rsplit("|", 1)[0]))
    return out


def ime_ready(ev, t0, t_until=None):
    """Keyboard ready after t0: (time, signal, details). The end of the LAST IME insets animation that
    started after t0 (the keyboard has come to rest), or, when no insets animation ran, the first
    IME window buffer SurfaceFlinger latched after the IME's `IMS.showSoftInput`. (None, None, {}) if
    the keyboard did not appear after t0."""
    open_, ends, shows = {}, [], []
    first_show = first_buf = None
    for t, ty, pid, p in ev:
        if t < t0 or (t_until is not None and t > t_until):
            continue
        if ty in ("S", "F"):
            name, _, cookie = p.rpartition("|")
            if IME_ANIM.match(name):
                if ty == "S":
                    open_[(pid, cookie)] = t
                elif (pid, cookie) in open_:
                    ends.append((open_.pop((pid, cookie)), t))
        elif ty == "B" and p.startswith("IMS.showSoftInput"):
            shows.append(t)
            if first_show is None:
                first_show = t
        elif ty == "B" and p.startswith("setBuffer InputMethod") and first_show is not None and first_buf is None:
            first_buf = t
    det = {"show_soft_input_calls": len(shows), "ime_insets_animations": len(ends),
           "first_show_ms": round(first_show - t0, 2) if first_show is not None else None,
           "first_ime_buffer_ms": round(first_buf - t0, 2) if first_buf is not None else None}
    if ends:
        return max(e for _, e in ends), "ime_insets_animation_end", det
    if first_buf is not None:
        return first_buf, "ime_first_buffer", det
    return None, None, det
