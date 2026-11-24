"""Host-side memory and pressure readings for the emulator process (home-tail experiment plan, section 2,
harness changes 1 and the two host regimes). Read-only: only /proc on THIS host is read; nothing on the
device, nothing written. Standard library only.

Per HOME return (`return_snapshot` before and after, `return_delta`): the emulator process's major and minor
page faults (/proc/<pid>/stat fields 12 and 10, whole process) and the host's PSI `total` counters
(/proc/pressure/memory and /proc/pressure/io, `some` and `full`, microseconds), as deltas.
Per block (`block_snapshot`): the emulator's VmRSS / VmSwap (/proc/<pid>/status), host MemAvailable and swap,
PSI averages and load.
"""
import os
import re
import time
from pathlib import Path

PROC = Path("/proc")

# Host regimes (experiment plan, section 2). H = healthy: required for guard metrics; P = pressured.
REGIMES = {
    "H": {"mem_available_min_kb": 16 * 1024 * 1024, "emu_vmswap_max_kb": 100 * 1024, "psi_mem_some_avg60_max": 0.1,
          "psi_io_some_avg60_max": 1.0, "idle_load1_max": 2.0, "idle_s": 300},
    "P": {"emu_vmswap_min_kb": 1024 * 1024, "guest_uptime_min_s": 10 * 3600},
}


def _read(path):
    try:
        return Path(path).read_text()
    except OSError:
        return None


def emulator_pid(serial):
    """Host pid of the emulator (qemu) process that serves `serial` (emulator-NNNN = console port NNNN).
    Matches `-port NNNN` or `-ports NNNN,MMMM` on the command line; a qemu-system process wins over the
    `emulator` wrapper. Port 5554 also matches an emulator started without -port/-ports. None if not found."""
    m = re.fullmatch(r"emulator-(\d+)", serial or "")
    if not m:
        return None
    port = m.group(1)
    found = []
    for d in PROC.iterdir():
        if not d.name.isdigit():
            continue
        raw = None
        try:
            raw = (d / "cmdline").read_bytes()
        except OSError:
            continue
        args = [x.decode("utf-8", "replace") for x in raw.split(b"\0") if x]
        if not args:
            continue
        exe = os.path.basename(args[0])
        if "qemu-system" not in exe and exe not in ("emulator", "emulator64-x86", "emulator-headless"):
            continue
        ok = False
        for i, x in enumerate(args[:-1]):
            if x == "-port" and args[i + 1] == port:
                ok = True
            elif x == "-ports" and args[i + 1].split(",")[0] == port:
                ok = True
        if not ok and port == "5554" and "-port" not in args and "-ports" not in args and any(x == "-avd" or x.startswith("@") for x in args):
            ok = True
        if ok:
            found.append((0 if "qemu-system" in exe else 1, int(d.name)))
    return min(found)[1] if found else None


def proc_faults(pid):
    """(minflt, majflt) of a whole process from /proc/<pid>/stat (fields 10 and 12, 1-based), or (None, None)."""
    s = _read(PROC / str(pid) / "stat") if pid else None
    if not s:
        return None, None
    rest = s[s.rfind(")") + 2:].split()  # field 3 (state) is rest[0]
    try:
        return int(rest[10 - 3]), int(rest[12 - 3])
    except (IndexError, ValueError):
        return None, None


def proc_status(pid):
    """VmRSS, VmSwap, VmHWM in kB from /proc/<pid>/status."""
    s = _read(PROC / str(pid) / "status") if pid else None
    out = {}
    for k in ("VmRSS", "VmSwap", "VmHWM"):
        m = re.search(rf"^{k}:\s+(\d+) kB", s or "", re.M)
        out[k] = int(m.group(1)) if m else None
    return out


def meminfo():
    s = _read(PROC / "meminfo") or ""
    out = {}
    for k in ("MemTotal", "MemAvailable", "SwapTotal", "SwapFree"):
        m = re.search(rf"^{k}:\s+(\d+) kB", s, re.M)
        out[k] = int(m.group(1)) if m else None
    return out


def psi(resource):
    """{'some': {'avg10', 'avg60', 'avg300', 'total'}, 'full': {...}} from /proc/pressure/<resource>, or {}."""
    s = _read(PROC / "pressure" / resource)
    out = {}
    for line in (s or "").splitlines():
        p = line.split()
        if p and p[0] in ("some", "full"):
            kv = dict(x.split("=", 1) for x in p[1:] if "=" in x)
            try:
                out[p[0]] = {"avg10": float(kv["avg10"]), "avg60": float(kv["avg60"]), "avg300": float(kv["avg300"]),
                             "total": int(kv["total"])}
            except (KeyError, ValueError):
                pass
    return out


def _total(p, kind):
    return (p.get(kind) or {}).get("total")


def return_snapshot(pid):
    """Counters read just before and just after one HOME return (cheap: three small /proc reads)."""
    mn, mj = proc_faults(pid)
    pm, pio = psi("memory"), psi("io")
    return {"t": time.monotonic(), "minflt": mn, "majflt": mj,
            "mem_some": _total(pm, "some"), "mem_full": _total(pm, "full"),
            "io_some": _total(pio, "some"), "io_full": _total(pio, "full")}


def return_delta(pid, before, after):
    """extra.host of a HOME row: deltas over the return's window (after - before). PSI totals are microseconds
    of stall summed over the window; the `*_ms` fields are those divided by 1000."""
    def d(k):
        a, b = after.get(k), before.get(k)
        return a - b if a is not None and b is not None else None

    def ms(k):
        v = d(k)
        return round(v / 1000.0, 3) if v is not None else None
    return {"emu_pid": pid, "window_ms": round((after["t"] - before["t"]) * 1000.0, 1),
            "emu_majflt": d("majflt"), "emu_minflt": d("minflt"),
            "psi_mem_some_ms": ms("mem_some"), "psi_mem_full_ms": ms("mem_full"),
            "psi_io_some_ms": ms("io_some"), "psi_io_full_ms": ms("io_full")}


def block_snapshot(pid):
    """Per-block state: emulator VmRSS/VmSwap, host MemAvailable/swap, PSI averages, load (all kB / %)."""
    st = proc_status(pid) if pid else {}
    mi = meminfo()
    pm, pio = psi("memory"), psi("io")
    swap_used = (mi["SwapTotal"] - mi["SwapFree"]) if mi.get("SwapTotal") is not None and mi.get("SwapFree") is not None else None
    mn, mj = proc_faults(pid)
    return {"emu_pid": pid, "emu_alive": bool(pid and (PROC / str(pid)).exists()),
            "emu_vmrss_kb": st.get("VmRSS"), "emu_vmswap_kb": st.get("VmSwap"), "emu_majflt_total": mj,
            "mem_available_kb": mi.get("MemAvailable"), "mem_total_kb": mi.get("MemTotal"), "swap_used_kb": swap_used,
            "psi_mem_some_avg10": (pm.get("some") or {}).get("avg10"), "psi_mem_some_avg60": (pm.get("some") or {}).get("avg60"),
            "psi_mem_full_avg60": (pm.get("full") or {}).get("avg60"),
            "psi_io_some_avg10": (pio.get("some") or {}).get("avg10"), "psi_io_some_avg60": (pio.get("some") or {}).get("avg60"),
            "psi_io_full_avg60": (pio.get("full") or {}).get("avg60"),
            "load1": round(os.getloadavg()[0], 2)}


def check_regime(regime, snap, guest_uptime_s=None):
    """Static conditions of a host regime against one block snapshot. Returns (passed, [failed checks], checks)."""
    lim = REGIMES[regime]
    checks = {}
    if regime == "H":
        checks["mem_available_kb >= %d" % lim["mem_available_min_kb"]] = (snap.get("mem_available_kb") or 0) >= lim["mem_available_min_kb"]
        checks["emu_vmswap_kb < %d" % lim["emu_vmswap_max_kb"]] = snap.get("emu_vmswap_kb") is not None and snap["emu_vmswap_kb"] < lim["emu_vmswap_max_kb"]
        checks["psi_mem_some_avg60 < %g" % lim["psi_mem_some_avg60_max"]] = snap.get("psi_mem_some_avg60") is not None and snap["psi_mem_some_avg60"] < lim["psi_mem_some_avg60_max"]
        checks["psi_io_some_avg60 < %g" % lim["psi_io_some_avg60_max"]] = snap.get("psi_io_some_avg60") is not None and snap["psi_io_some_avg60"] < lim["psi_io_some_avg60_max"]
    elif regime == "P":
        checks["emu_vmswap_kb > %d" % lim["emu_vmswap_min_kb"]] = (snap.get("emu_vmswap_kb") or 0) > lim["emu_vmswap_min_kb"]
        if guest_uptime_s is not None:
            checks["guest_uptime_s > %d" % lim["guest_uptime_min_s"]] = guest_uptime_s > lim["guest_uptime_min_s"]
    failed = [k for k, v in checks.items() if not v]
    return not failed, failed, checks


def wait_idle(load_max, need_s, max_wait_s, sample_s=10, sleep=time.sleep):
    """Idle-host check: wait until host load1 has stayed <= load_max for need_s seconds in a row (sampled every
    sample_s), giving up after max_wait_s. Returns {passed, waited_s, samples (last window), max_load1}."""
    t0 = time.monotonic()
    run_start, window = None, []
    while True:
        now = time.monotonic()
        l1 = os.getloadavg()[0]
        if l1 <= load_max:
            if run_start is None:
                run_start, window = now, []
            window.append(round(l1, 2))
            if now - run_start >= need_s:
                return {"passed": True, "waited_s": round(now - t0), "load1_max_in_window": max(window),
                        "samples": len(window), "load_max": load_max, "need_s": need_s}
        else:
            run_start, window = None, []
        if now - t0 > max_wait_s:
            return {"passed": False, "waited_s": round(now - t0), "last_load1": round(l1, 2), "load_max": load_max,
                    "need_s": need_s}
        sleep(sample_s)
