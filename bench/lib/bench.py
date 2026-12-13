"""launcher-bench runner. Use bench.sh (it calls this with python3 -I)."""
import argparse
import json
import math
import os
import platform
import re
import subprocess
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import hostmem  # noqa: E402
import metrics as M  # noqa: E402
import provenance  # noqa: E402
import systrace  # noqa: E402
from common import ADB_BIN, ROOT, SDK, Adb, GuardError, harness_revision, load_json, log, sha256_file  # noqa: E402
from device import Dev, redact_serial  # noqa: E402

DEFAULT_N = {"cold": 30, "warm": 30, "hot": 30, "home": 30, "search": 20, "scroll": 10, "memory": 1, "footprint": 1}
ALL_METRICS = ["cold", "warm", "hot", "home", "search", "scroll", "memory", "footprint"]
TACHYON = "io.github.akonan.tachyon/.LauncherActivity"


class Cfg:
    pass


def parse_args(argv):
    ap = argparse.ArgumentParser(prog="bench.sh", description="Reproducible Android HOME launcher speed benchmark")
    ap.add_argument("--serial", required=True, help="adb serial (emulator-NNNN unless --real-device)")
    ap.add_argument("--real-device", action="store_true", help="allow a non-emulator serial (needs a devices/<profile>.sh)")
    ap.add_argument("--device-profile", help="devices/<name>.sh hooks (default: emulator for emulator-* serials)")
    ap.add_argument("--boot-avd", help="cold-boot this AVD on the serial's port first (and shut it down at the end)")
    ap.add_argument("--keep-emulator", action="store_true", help="with --boot-avd: leave the emulator running")
    ap.add_argument("--launchers", default="all", help="'all' (include=true in launchers.json) or comma-separated ids")
    ap.add_argument("--runs", type=int, help="n per timing metric (default: cold/warm/hot/home 30, search 20, scroll 10)")
    ap.add_argument("--rounds", type=int, help="interleaved rounds (default min(n, 5)); each block runs ceil(n/rounds)")
    ap.add_argument("--metrics", default=",".join(ALL_METRICS), help=f"subset of {','.join(ALL_METRICS)}")
    ap.add_argument("--anim", default="0,1", help="animation scales for animation-sensitive metrics")
    ap.add_argument("--mem-idle", type=int, default=300, help="seconds idle on Home before memory is read")
    ap.add_argument("--mem-runs", type=int, default=1, help="memory samples per launcher (interleaved; other launchers force-stopped first)")
    ap.add_argument("--gap-ms", type=int, default=150, help="inter-key gap when typing the search query")
    ap.add_argument("--queries", default="q1,q2,q3", help="search targets/queries from the stub manifest (q1 zeni, q2 sumo, "
                                                          "q3 orre, q4 jasm, q5 vk, q6 mqrlin), each optionally with a variant: "
                                                          "q1:soft (tap the real soft keyboard; also times open -> keyboard ready), "
                                                          "q1:warm (target process and activity alive)")
    ap.add_argument("--search-n-extra", type=int, default=10, help="n per scale for every query after the first (first: --runs/20)")
    ap.add_argument("--scroll-anim", default="1", help="animation scales for the scroll metric (default 1: at 0x the fling "
                                                           "physics change, so 0x scroll is not 'raw speed')")
    ap.add_argument("--load-gate", type=float, default=10.0, help="before each block wait while host load1 is above this (0 = off)")
    ap.add_argument("--load-gate-wait", type=int, default=300, help="max seconds to wait at the load gate (then run and flag)")
    ap.add_argument("--home-load-gate", type=float, default=4.0, help="stricter gate before each block's HOME series "
                                                                       "(0 = off); HOME rows above it are flagged in the summary")
    ap.add_argument("--warmup-cycles", type=int, default=4, help="warm-up journeys per launcher before compiling")
    ap.add_argument("--compile", default="speed-profile", help="compiler filter forced after warm-up ('none' to skip)")
    ap.add_argument("--skip-setup", action="store_true", help="skip install/onboarding/warm-up/compile (reuse device state)")
    ap.add_argument("--uninstall-after", action="store_true", help="uninstall non-Tachyons at the end")
    ap.add_argument("--session", help="session name (default: UTC timestamp)")
    ap.add_argument("--stub-exclude", default="", help="comma-separated stub packages to keep OFF the device (uninstalled if "
                                                       "present; for A/B checks of an app-set change; recorded in the session row)")
    ap.add_argument("--install-settle", type=int, default=600, help="seconds to let the device settle after the last APK "
                                                                   "install of the session start (stubs or launchers) before "
                                                                   "round 1 (changes.md item 7: the B arm installed 7 apps and "
                                                                   "ran ~40 ms slower; 0 = off)")
    ap.add_argument("--keep-home-traces", type=float, default=0, help="save the raw system trace of every HOME return "
                                                                        "slower than this many ms (key to first frame), plus "
                                                                        f"the first {M.FAST_TRACES} faster ones per launcher and "
                                                                        "scale, to logs/<session>-home-traces/ (0 = off; "
                                                                        "diagnostics only; the row's extra.trace_file names it)")
    ap.add_argument("--trace-categories", default="", help="extra atrace categories appended to the default "
                                                            f"'{systrace.CATEGORIES}' ('diag' = '{systrace.DIAG_CATEGORIES}'); "
                                                            f"any value raises the per-CPU buffer to {systrace.DIAG_BUF_KB} KB. "
                                                            "Diagnostic sessions only (home-tail E0): decision sessions keep the "
                                                            "default so timings stay comparable")
    ap.add_argument("--sf-buffers", action="store_true", help="after each block's HOME warm-up return, save `dumpsys "
                                                              "SurfaceFlinger` to logs/<session>-sf-buffers/ and record the "
                                                              "parsed buffer list on the warm-up rows (extra.sf_buffers; E0 only)")
    ap.add_argument("--host-regime", choices=["H", "P"], help="declare the host memory regime (home-tail plan section 2) "
                                                              "and refuse to start unless it holds: H = healthy (needs "
                                                              "--boot-avd; MemAvailable >= 16 GiB, emulator VmSwap < 100 MB, "
                                                              "PSI memory some avg60 < 0.1, PSI io some avg60 < 1, host load1 "
                                                              "<= 2 for 5 minutes before round 1; VmSwap re-checked and "
                                                              "flagged at every block); P = pressured (guest up > 10 h, "
                                                              "emulator VmSwap > 1 GB). Recorded in the session row either way")
    ap.add_argument("--regime-wait", type=int, default=3600, help="with --host-regime H: max seconds to wait for the "
                                                                   "5-minute idle-host window before refusing")
    ap.add_argument("--dry-run", action="store_true", help="print what would happen; change nothing")
    return ap.parse_args(argv)


def host_info():
    load = os.getloadavg()
    cpu = ""
    try:
        cpu = next((l.split(":", 1)[1].strip() for l in open("/proc/cpuinfo") if l.startswith("model name")), "")
    except OSError:
        pass
    mi = hostmem.meminfo()
    pm, pio = hostmem.psi("memory"), hostmem.psi("io")
    return {"load1": load[0], "load5": load[1], "load15": load[2], "cpus": os.cpu_count(), "cpu": cpu,
            "kernel": platform.release(), "python": platform.python_version(),
            "mem_total_kb": mi.get("MemTotal"), "mem_available_kb": mi.get("MemAvailable"),
            "swap_used_kb": (mi["SwapTotal"] - mi["SwapFree"]) if mi.get("SwapTotal") is not None and mi.get("SwapFree") is not None else None,
            "psi_memory": pm or None, "psi_io": pio or None}


def regime_check(a, adb, cfg, final):
    """--host-regime: the static checks (host memory, PSI, emulator VmSwap; for P also guest uptime) and, for H
    before round 1 (final=True), the idle-host window. Returns the record written to the session file; the caller
    refuses the session when it did not pass."""
    reg = a.host_regime
    idle, snap_before = None, None
    if reg == "H" and final and not a.dry_run:
        # idle window first, then the static checks: the session's own setup (boot, installs, calibration) leaves
        # transient host IO pressure (avg60 1.4 with avg10 0.01 in the first home-tail-e0h attempt)
        snap_before = hostmem.block_snapshot(cfg.emu_pid)
        lim = hostmem.REGIMES["H"]
        log(f"host regime H: waiting for host load1 <= {lim['idle_load1_max']:g} for {lim['idle_s']} s (max {a.regime_wait} s)")
        idle = hostmem.wait_idle(lim["idle_load1_max"], lim["idle_s"], a.regime_wait)
    snap = hostmem.block_snapshot(cfg.emu_pid)
    up = None
    if reg == "P" and final:
        up = float((adb.q("cat /proc/uptime").split() or ["0"])[0] or 0) if not a.dry_run else None
    ok, failed, checks = hostmem.check_regime(reg, snap, guest_uptime_s=up)
    if not final:  # fail fast before booting / installing: host-only conditions
        failed = [k for k in failed if not k.startswith("emu_") and not k.startswith("guest_")]
        ok = not failed
    rec = {"type": "host_regime", "session": None, "regime": reg, "final": final, "snapshot": snap, "checks": checks,
           "guest_uptime_s": up, "failed": failed}
    if idle is not None:
        lim = hostmem.REGIMES["H"]
        rec["idle"] = idle
        rec["snapshot_before_idle"] = snap_before
        rec["snapshot_after_idle"] = snap
        if not idle["passed"]:
            rec["failed"].append("idle host: load1 <= %g for %d s" % (lim["idle_load1_max"], lim["idle_s"]))
    rec["passed"] = not rec["failed"]
    return rec


def boot_avd(serial, avd, logdir):
    port = serial.split("-")[1]
    r = subprocess.run([ADB_BIN, "devices"], capture_output=True, text=True).stdout
    if re.search(rf"^{re.escape(serial)}\s", r, re.M):
        raise GuardError(f"{serial} is already running; --boot-avd only cold-boots a free port")
    logf = open(Path(logdir) / f"emulator-{port}.log", "w")
    p = subprocess.Popen([str(SDK / "emulator/emulator"), "-avd", avd, "-port", port, "-no-window", "-no-audio",
                          "-no-boot-anim", "-no-snapshot-load", "-no-snapshot-save"], stdout=logf, stderr=subprocess.STDOUT,
                         start_new_session=True)
    log(f"cold-booting {avd} on {serial} (pid {p.pid})")
    for _ in range(240):
        time.sleep(2)
        o = subprocess.run([ADB_BIN, "-s", serial, "shell", "getprop", "sys.boot_completed"], capture_output=True, text=True).stdout
        if o.strip() == "1":
            time.sleep(20)  # let boot-time jobs settle
            return p
    raise RuntimeError("emulator did not boot in 8 minutes")


def load_launchers(sel, adb, dry):
    data = load_json(ROOT / "launchers.json")
    if not data:
        raise SystemExit("launchers.json missing")
    entries = data["launchers"] if isinstance(data, dict) else data
    norm = [provenance.normalize(e) for e in entries]
    if sel == "all":
        chosen = [L for L in norm if L["include"]]
    else:
        ids = [s.strip() for s in sel.split(",") if s.strip()]
        byid = {L["id"]: L for L in norm}
        missing = [i for i in ids if i not in byid]
        if missing:
            raise SystemExit(f"unknown launcher ids: {missing}")
        chosen = [byid[i] for i in ids]
    out = []
    for L in chosen:
        ad_path = ROOT / "adapters" / f"{L['id']}.json"
        L["adapter"] = load_json(ad_path) or {"generic": True, "search": {"supported": False, "na_reason": f"no adapter file adapters/{L['id']}.json"},
                                               "app_list": {"supported": False, "na_reason": f"no adapter file adapters/{L['id']}.json"}}
        L["adapter_sha256"] = sha256_file(ad_path) if ad_path.exists() else None
        if not L["component"]:
            raise SystemExit(f"{L['id']}: launchers.json has no homeActivity")
        apk, prov = provenance.acquire(L, adb=adb, dry_run=dry)
        L["apk"], L["prov"] = apk, prov
        out.append(L)
    return out


class Session:
    def __init__(self, a):
        self.a = a
        self.name = a.session or time.strftime("%Y%m%dT%H%M%SZ", time.gmtime())
        self.out = ROOT / "results" / f"{self.name}.jsonl"
        if self.out.exists() and not a.dry_run:
            raise SystemExit(f"{self.out} exists: sessions are never overwritten")
        self.base = {}
        self.counts = {}

    def write(self, rec):
        if self.a.dry_run:
            return
        with open(self.out, "a") as f:
            f.write(json.dumps(rec, sort_keys=True) + "\n")

    def emit(self, L, dev, anim, rnd, metric, rows, cf):
        for r in rows:
            variant = r["extra"].get("variant") or r["extra"].get("query_id")
            key = (L["id"], r["metric"], anim, variant)
            self.counts[key] = self.counts.get(key, 0) + 1
            rec = dict(self.base)
            rec.update({
                "type": "result", "ts": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "round": rnd,
                "run": self.counts[key], "group": metric, "metric": r["metric"], "variant": variant,
                "value": r["value"], "unit": r["unit"],
                "status": r["status"], "reason": r["reason"], "extra": r["extra"], "anim_scale": anim,
                "launcher": {"id": L["id"], "package": L["package"], "versionName": L["dev_version"][0],
                             "versionCode": L["dev_version"][1], "apk_sha256": L["prov"].get("apk_sha256"),
                             "installed_sha256": L.get("installed_sha256"), "adapter_sha256": L["adapter_sha256"]},
                "compiler_filter": cf, "host_load1": round(os.getloadavg()[0], 2),
            })
            self.write(rec)
            if r["status"] not in ("ok", "warmup"):
                log(f"  {L['id']} {r['metric']} anim={anim}: {r['status']} ({r['reason']})")


def setup_launcher(dev, L, cfg, a):
    """Install (verify), HOME, onboarding, grants, calibration, warm-up, compile. Returns notes."""
    adb = dev.adb
    notes = {"id": L["id"], "steps": []}
    if L["kind"] in ("fdroid", "github", "local"):
        inst_sha = dev.installed_sha256(L["package"]) if not a.dry_run else None
        if adb.real_device and adb.q(f"pm path {L['package']}").strip() and \
                dev.installed_sha256(L["package"]) != L["prov"].get("apk_sha256"):
            # A personal phone: an existing install is the owner's (other signer or version, own data).
            # Never replace it, and never take the uninstall-and-reinstall path below.
            raise RuntimeError(f"{L['package']} is already installed on this real device with a different APK; "
                               "refusing to replace or uninstall an owner install")
        if inst_sha != L["prov"]["apk_sha256"]:
            log(f"installing {L['id']} ({L['apk']})")
            out = adb.run("install", "-r", "-d", str(L["apk"]), timeout=300)
            if not a.dry_run and "Success" not in out:
                # different signer installed (e.g. a debug build of Tachyon): replace it
                adb.run("uninstall", L["package"])
                out = adb.run("install", str(L["apk"]), timeout=300)
                if "Success" not in out:
                    raise RuntimeError(f"install {L['id']} failed: {out}")
                notes["steps"].append("uninstalled a differently-signed existing install")
            notes["steps"].append("installed")
            INSTALLS["last"] = time.time()
            dev.hook("post_install", L["package"])  # e.g. Boox disables new apps (enabled=3) on install
    elif not a.dry_run and not adb.q(f"pm path {L['package']}").strip():
        raise RuntimeError(f"{L['id']} ({L['package']}) is not on this device")
    L["installed_sha256"] = dev.installed_sha256(L["package"]) if not a.dry_run else None
    for perm in L["adapter"].get("grant", []):
        adb.sh(f"pm grant {L['package']} {perm}")
        notes["steps"].append(f"granted {perm}")
    dev.set_home(L["component"])
    block_prep(dev, L, cfg)
    ctx = dict(cfg.ctx, launcher=L["id"], package=L["package"])
    dev.run_steps(L["adapter"].get("onboarding", []), ctx)
    notes["steps"].append(f"onboarding: {len(L['adapter'].get('onboarding', []))} scripted steps")
    if not a.dry_run:
        dev.key("KEYCODE_HOME"); time.sleep(2.0)
        if not dev.top_is(L["component"]):
            raise RuntimeError(f"{L['id']}: after onboarding the top activity is {'/'.join(map(str, dev.top()))}, "
                               f"not {L['component']} (a first-run page was not dismissed?)")
    # Warm-up session: the journeys the benchmark exercises, a few times (simulates daily use).
    for i in range(a.warmup_cycles):
        dev.heavy(0.8)
        dev.key("KEYCODE_HOME"); time.sleep(1.0)
        if L["adapter"].get("search", {}).get("supported"):
            dev.run_steps(L["adapter"]["search"]["open"], ctx); time.sleep(0.8)
            adb.sh(dev.typing_script(cfg.query[:2], 120)); time.sleep(0.8)
            dev.key("KEYCODE_BACK"); time.sleep(0.5)
        if L["adapter"].get("app_list", {}).get("supported"):
            dev.heavy(0.8); dev.key("KEYCODE_HOME"); time.sleep(1.0)
            dev.run_steps(L["adapter"]["app_list"]["open"], ctx); time.sleep(0.5)
            ya, yb = (int(dev.h * .78), int(dev.h * .3))
            if L["adapter"]["app_list"].get("reverse"):
                ya, yb = yb, ya
            adb.sh(f"input swipe {dev.w // 2} {ya} {dev.w // 2} {yb} 90; sleep 0.6; "
                   f"input swipe {dev.w // 2} {yb} {dev.w // 2} {ya} 90; sleep 0.6")
        if i == 0:
            adb.sh(f"am force-stop {L['package']}")
            adb.sh(f"am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n {L['component']}")
    dev.key("KEYCODE_HOME")
    time.sleep(0 if a.dry_run else 25)  # ART ProfileSaver writes the JIT profile a few seconds after activity
    if a.compile != "none":
        # Ask ART to write the current JIT profile now (what Macrobenchmark does: SIGUSR1), so the
        # speed-profile compile sees the warm-up for every launcher, not only those that saved one.
        adb.sh(f"su 0 killall -s SIGUSR1 {L['package']} 2>/dev/null || true")
        time.sleep(0 if a.dry_run else 3)
        prof = adb.q(f"su 0 stat -c %s /data/misc/profiles/cur/0/{L['package']}/primary.prof 2>/dev/null").strip()
        notes["cur_profile_bytes"] = int(prof) if prof.isdigit() else None
        out = adb.sh(f"cmd package compile -m {a.compile} -f {L['package']}", timeout=600)
        notes["compile"] = {"filter": a.compile, "result": out.strip()}
        adb.sh(f"am force-stop {L['package']}")
    if L["adapter"].get("calibration"):
        notes["calibration"] = calibrate_all(dev, L, cfg)
    notes["compiler_filter_after"] = dev.compiler_filter(L["package"]) if not a.dry_run else None
    L["dev_version"] = dev.version(L["package"]) if not a.dry_run else (None, None)
    return notes


def run_calibration(dev, steps, ctx, attempts=3):
    """Run an adapter's calibration steps; retry when the node is not where the adapter says
    (e.g. the search page had not opened yet). Returns the attempt count that succeeded."""
    for i in range(1, attempts + 1):
        try:
            dev.run_steps(steps, ctx)
            return i
        except RuntimeError as e:
            log(f"calibration {ctx['launcher']} attempt {i}/{attempts} failed: {e}")
            if i == attempts:
                raise
            dev.adb.sh("input keyevent KEYCODE_BACK; input keyevent KEYCODE_HOME")
            time.sleep(2)


def ensure_apk(dev, L, cfg, a, live):
    """Two launcher ids can share one package with different APKs (e.g. tachyon and tachyon-pre: the current
    build against an older one). Before such a launcher's block, if another APK of its package is installed,
    run its full setup again (install, warm-up, compile), so both APKs get the same treatment at every switch.
    Returns True when it reinstalled."""
    if a.dry_run or L["kind"] != "local":
        return False
    want = L["prov"].get("apk_sha256")
    if not any(o is not L and o["package"] == L["package"] and o["prov"].get("apk_sha256") != want for o in live):
        return False
    if dev.installed_sha256(L["package"]) == want:
        return False
    log(f"{L['id']}: another APK of {L['package']} is installed; re-running its setup")
    setup_launcher(dev, L, cfg, a)
    return True


def block_prep(dev, L, cfg):
    """Adapter steps that put a launcher into its benchmarked configuration before every block (tachyon vs
    tachyon-gpu share one package and differ only in config.json)."""
    steps = L["adapter"].get("block_prep")
    if steps:
        dev.run_steps(steps, dict(cfg.ctx, launcher=L["id"], package=L["package"]))


def load_gate(a, threshold=None, what="load gate"):
    """Wait (bounded) while the host is busy, so fewer blocks run under load; returns what happened."""
    thr = a.load_gate if threshold is None else threshold
    t0 = time.time()
    l0 = os.getloadavg()[0]
    if not thr or a.dry_run:
        return {"threshold": thr, "load1_before": round(l0, 2), "waited_s": 0, "passed": True}
    l = l0
    while l > thr and time.time() - t0 < a.load_gate_wait:
        time.sleep(10)
        l = os.getloadavg()[0]
    waited = round(time.time() - t0)
    if waited:
        log(f"{what}: load1 {l0:.1f} -> {l:.1f} after {waited}s" + ("" if l <= thr else " (still high; running, flagged)"))
    return {"threshold": thr, "load1_before": round(l0, 2), "load1_after": round(l, 2), "waited_s": waited, "passed": l <= thr}


def home_gate(dev, cfg, a):
    """Stricter host-load gate before a block's HOME series (--home-load-gate; research action plan item 9:
    full-1 HOME ran at load1 median 5.4, full-2 at 7.2). Rows keep host_load1; the summary flags rows above it."""
    cfg.home_gate = load_gate(a, a.home_load_gate, "HOME load gate")
    return []


def soft_begin(dev, L, cfg):
    """Before a block's soft-keyboard jobs: select the soft keyboard and show it once, untimed (the IME
    process is bound and its views inflated before the first measured open)."""
    dev.set_ime(cfg.ime["component"])
    s_ad = L["adapter"]["search"]
    ctx = dict(cfg.ctx, launcher=L["id"], package=L["package"])
    dev.heavy(0.8)
    dev.key("KEYCODE_HOME")
    time.sleep(1.2)
    dev.run_steps(s_ad.get("soft_open", s_ad.get("open", [])), ctx)
    time.sleep(1.2)
    dev.adb.sh("input keyevent KEYCODE_BACK; sleep 0.4; input keyevent KEYCODE_HOME")
    time.sleep(1.0)
    return []


def soft_end(dev, cfg):
    dev.set_ime(cfg.ime_default)
    return []


def calibrate_all(dev, L, cfg):
    """Run the adapter's calibration once per search target. A target a launcher cannot find is recorded
    (its searches then fail with that reason) instead of breaking the launcher's whole setup."""
    out = {"points": {}, "candidates": {}, "attempts": {}, "errors": {}}
    cal = L["adapter"].get("calibration")
    if not cal:
        return None
    seen = set()
    for t in cfg.targets:
        soft = t.get("mode") == "soft"
        qid = M.variant_id(t) if soft else t["id"]  # hw and warm share one calibration per query
        if qid in seen:
            continue
        seen.add(qid)
        ctx = dict(cfg.ctx, launcher=L["id"], package=L["package"], query=t["query"], target_label=t["label"], qid=qid)
        steps = cal
        if soft:  # with the soft keyboard on screen and typed through it, as in the measured runs
            dev.set_ime(cfg.ime["component"])
            ctx["type_script"] = M.soft_typing_script(cfg, t["query"], cfg.gap_ms)
            so = L["adapter"]["search"].get("soft_open")
            if any(st["op"] == "type_query" for st in cal):
                # open the way the soft variant does, then wait until the keyboard is shown and has slid in
                # (taps during the IME insets animation land one row too high: 'z' became 's' in a test)
                k = next(i for i, st in enumerate(cal) if st["op"] == "type_query")
                head = ([st for st in cal[:1] if st["op"] == "home"] + so) if so else cal[:k]
                steps = head + [{"op": "wait_ime", "max_ms": 4000}, {"op": "sleep", "ms": 1200}] + cal[k:]
        try:
            out["attempts"][qid] = run_calibration(dev, steps, ctx)
        except RuntimeError as e:
            out["errors"][qid] = str(e)
            log(f"calibration {L['id']} {qid} gave up: {e}")
            dev.adb.sh("input keyevent KEYCODE_BACK; input keyevent KEYCODE_HOME")
        finally:
            if soft:
                dev.set_ime(cfg.ime_default)
    cfg.calib_errors[L["id"]] = dict(out["errors"])
    out["points"] = {k: list(v) for k, v in dev.calib.get(L["id"], {}).items()}
    out["candidates"] = dev.calib_candidates.get(L["id"], {})
    return out


INSTALLS = {"last": None}  # time of the last APK install (install settle before round 1)


def install_settle(a):
    """Wait until --install-settle seconds have passed since the session's last install (package scans,
    dexopt and background jobs after an install slowed the first rounds of ab-appset-B)."""
    t = INSTALLS["last"]
    if a.dry_run or not a.install_settle or t is None:
        return {"seconds": a.install_settle, "waited_s": 0, "last_install_ago_s": None if t is None else round(time.time() - t)}
    left = a.install_settle - (time.time() - t)
    if left > 0:
        log(f"install settle: waiting {left:.0f} s after the last install")
        time.sleep(left)
    return {"seconds": a.install_settle, "waited_s": round(max(left, 0))}


def install_stubs(dev, a):
    gen = ROOT / "stubs" / "generate.py"
    if not a.dry_run:
        subprocess.run([sys.executable, "-I", str(gen)], check=True)
    man = load_json(ROOT / "stubs" / "build" / "manifest.json") or {"apps": [], "version": None}
    excl = {x.strip() for x in a.stub_exclude.split(",") if x.strip()}
    if excl:
        if a.dry_run is False and getattr(dev.adb, "real_device", False):
            raise SystemExit("--stub-exclude is for emulator A/B checks only")
        bad = excl - {x["package"] for x in man["apps"]}
        if bad:
            raise SystemExit(f"--stub-exclude: not in the stub manifest: {sorted(bad)}")
        man = dict(man, apps=[x for x in man["apps"] if x["package"] not in excl], excluded=sorted(excl))
    have = set(x[8:] for x in dev.adb.q("pm list packages bench.stub").split() if x.startswith("package:"))
    for pkg in sorted(excl & have):
        log(f"--stub-exclude: uninstalling {pkg}")
        dev.adb.run("uninstall", pkg)
    todo = [x for x in man["apps"] if x["package"] not in have]
    if todo:
        log(f"installing {len(todo)} stub apps")
    for x in todo:
        dev.adb.run("install", "-r", str(ROOT / "stubs" / "build" / "apks" / f"{x['package']}.apk"))
        INSTALLS["last"] = time.time()
    if todo:
        dev.hook("post_install", *[x["package"] for x in todo])
    stale = [x["package"] for x in man["apps"] if x["package"] in have]
    if stale and not a.dry_run:  # verify version of what is installed
        vc = dev.version(man["apps"][0]["package"])[1]
        if vc is not None and vc != man["version"]:
            for x in man["apps"]:
                dev.adb.run("install", "-r", str(ROOT / "stubs" / "build" / "apks" / f"{x['package']}.apk"))
                INSTALLS["last"] = time.time()
    return man


def plan(a, launchers):
    mets = [m.strip() for m in a.metrics.split(",") if m.strip()]
    bad = [m for m in mets if m not in ALL_METRICS]
    if bad:
        raise SystemExit(f"unknown metrics {bad}")
    anims = [float(x) if "." in x else int(x) for x in a.anim.split(",")]
    n = {m: (a.runs if a.runs and m in M.ANIM_METRICS else DEFAULT_N[m]) for m in mets}
    if "memory" in n:
        n["memory"] = a.mem_runs
    rounds = a.rounds or max(1, min(5, max([n[m] for m in mets if m in M.ANIM_METRICS] or [1])))
    return mets, anims, n, rounds


def main(argv):
    a = parse_args(argv)
    sys.stdout.reconfigure(line_buffering=True)
    if a.dry_run:
        time.sleep = lambda s: None  # nothing to wait for
    try:
        adb = Adb(a.serial, real_device=a.real_device, dry_run=a.dry_run)
    except GuardError as e:
        raise SystemExit(f"guard: {e}")
    profile = a.device_profile or ("emulator" if a.serial.startswith("emulator-") else None)
    if not profile:
        raise SystemExit("--device-profile is required for a real device")
    if profile == "emulator" and not a.serial.startswith("emulator-"):
        raise SystemExit("emulator profile with a non-emulator serial")
    if a.host_regime == "H" and not a.boot_avd:
        raise SystemExit("--host-regime H needs --boot-avd (regime H is a cold-booted guest)")
    if a.host_regime and a.real_device:
        raise SystemExit("--host-regime is for emulator sessions")
    try:
        trace_cfg = systrace.configure(a.trace_categories)
    except ValueError as e:
        raise SystemExit(f"--trace-categories: {e}")
    if a.host_regime and not a.dry_run:
        pre = regime_check(a, adb, type("C", (), {"emu_pid": None})(), final=False)
        if not pre["passed"]:
            raise SystemExit(f"host regime {a.host_regime} refused before start: {pre['failed']}")
    emu_proc = None
    if a.boot_avd:
        if a.dry_run:
            print(f"DRY-RUN: cold-boot AVD {a.boot_avd} on {a.serial} (-no-snapshot-load)")
        else:
            emu_proc = boot_avd(a.serial, a.boot_avd, ROOT / "logs")
    dev = Dev(adb, profile)
    S = Session(a)
    emu_pid = hostmem.emulator_pid(a.serial) if not a.real_device else None
    if a.dry_run:
        print(f"DRY-RUN: host emulator process for {a.serial}: pid {emu_pid} (per-return host deltas "
              + ("on" if emu_pid else "off: not found") + f"); atrace '{trace_cfg['categories']}' -b {trace_cfg['buf_kb']}"
              + (f"; host regime {a.host_regime}" if a.host_regime else "") + ("; SurfaceFlinger buffer list per block" if a.sf_buffers else ""))
    elif not emu_pid and not a.real_device:
        if a.host_regime:
            raise SystemExit(f"--host-regime: no emulator process found for {a.serial} on this host")
        log(f"WARNING: no host emulator process found for {a.serial}: HOME rows get no extra.host")
    # Real device: no adb command reaches the serial before the profile's pre-flight accepted it
    # (launchers that would need a read from the device, i.e. kind "system", are loaded after it).
    launchers = load_launchers(a.launchers, adb if not a.real_device else None, a.dry_run)
    mets, anims, n, rounds = plan(a, launchers)
    dev.hook_env = {"BENCH_SESSION": S.name,
                    "BENCH_LAUNCHER_PKGS": " ".join(L["package"] for L in launchers),
                    "BENCH_LAUNCHER_APKS": " ".join(f"{L['package']}={L['prov']['apk_sha256']}" for L in launchers
                                                    if L["kind"] in ("fdroid", "github", "local") and L["prov"].get("apk_sha256"))}
    # Pre-flight: read-only checks by the device profile (identity, battery, screen, ...). A refusal
    # exits here, before anything on the device has been changed.
    try:
        dev.hook("preflight")
    except RuntimeError as e:
        raise SystemExit(f"pre-flight refused: {e}")
    if not a.dry_run and adb.state() != "device":
        raise SystemExit(f"{a.serial} is not connected (adb get-state != device)")
    if adb.getprop("sys.boot_completed") != "1" and not a.dry_run:
        raise SystemExit(f"{a.serial} has not finished booting")
    if a.real_device:  # now allowed to read the device: provenance of on-device (system) launchers
        for L in launchers:
            if L["kind"] == "system":
                L["apk"], L["prov"] = provenance.acquire(L, adb=adb, dry_run=a.dry_run)

    man = load_json(ROOT / "stubs" / "build" / "manifest.json") or {}
    cfg = Cfg()
    cfg.target = (man.get("search_target") or {"id": "q1", "package": "bench.stub.target", "label": "Zenith Journal", "query": "zeni"})
    cfg.target.setdefault("id", "q1")
    allt = {t["id"]: t for t in (man.get("search_targets") or [cfg.target])}
    want = [q.strip() for q in a.queries.split(",") if q.strip()]
    bad = [q for q in want if q.split(":")[0] not in allt or (q.split(":") + ["hw"])[1] not in M.MODES]
    if bad:
        raise SystemExit(f"unknown --queries {bad} (stub manifest has {list(allt)}, variants {M.MODES})")
    cfg.targets = [dict(allt[q.split(":")[0]], mode=(q.split(":") + ["hw"])[1]) for q in want]
    cfg.target = cfg.targets[0]
    cfg.query = cfg.target["query"]
    cfg.home_reset_s = 1.2
    cfg.home_gate = None
    cfg.home_window = {}
    cfg.gap_ms = a.gap_ms
    cfg.settle = 0.6
    cfg.home_wait = 1.5
    cfg.keep_home_traces = a.keep_home_traces
    cfg.home_trace_dir = ROOT / "logs" / f"{a.session or 'session'}-home-traces"
    cfg.home_trace_fast = {}
    cfg.home_trace_fast_quota = M.FAST_TRACES
    cfg.emu_pid = emu_pid
    cfg.host_block = {}
    cfg.host_regime = a.host_regime
    cfg.sf_buffers = a.sf_buffers
    cfg.sf_dir = ROOT / "logs" / f"{a.session or 'session'}-sf-buffers"
    cfg.sf_last = {}
    cfg.cur_round = 0
    cfg.search_wait = 2.5
    cfg.mem_idle = a.mem_idle
    cfg.scroll_pattern = "uuuuddd"
    cfg.ctx = {"query": cfg.query, "target_label": cfg.target["label"], "gap_ms": a.gap_ms}
    cfg.labels = {x["package"]: x["label"] for x in man.get("apps", [])}
    cfg.calib_errors = {}
    cfg.open_window_s = 1.5  # soft variant: timed window after the last open input (replaces the untimed settle)
    cfg.ime = load_json(ROOT / "devices" / f"{profile}.ime.json") or {}
    cfg.ime_default = None
    soft_wanted = any(t.get("mode") == "soft" for t in cfg.targets) and "search" in [m.strip() for m in a.metrics.split(",")]
    if trace_cfg["extra"]:
        have = set(re.findall(r"^\s*(\w+) - ", adb.q("atrace --list_categories"), re.M))
        miss = [c for c in trace_cfg["extra"].split() if c not in have]
        if miss and not a.dry_run:
            raise SystemExit(f"--trace-categories: atrace on {a.serial} has no category {miss}")
        trace_cfg["missing_on_device"] = miss if not a.dry_run else None
    if soft_wanted and not cfg.ime.get("keys"):
        raise SystemExit(f"--queries asks for the soft variant but devices/{profile}.ime.json has no keyboard layout")

    per_block = {m: math.ceil(n[m] / rounds) for m in mets if m in M.ANIM_METRICS}
    n_q = {M.variant_id(t): (n["search"] if i == 0 else a.search_n_extra) for i, t in enumerate(cfg.targets)} if "search" in mets else {}
    scroll_anims = [float(x) if "." in x else int(x) for x in a.scroll_anim.split(",")]
    print(f"session {S.name}: launchers={[L['id'] for L in launchers]} metrics={mets} anim={anims} rounds={rounds} "
          f"per-block={per_block} n={n}", file=sys.stderr)
    if a.dry_run:
        print("DRY-RUN plan:")
        for r in range(1, rounds + 1):
            order = launchers[(r - 1) % len(launchers):] + launchers[:(r - 1) % len(launchers)]
            an = anims if r % 2 else list(reversed(anims))
            for s in an:
                print(f"  round {r} anim {s}: " + " -> ".join(L["id"] for L in order) +
                      f"  ({', '.join(f'{m} x{per_block[m]}' for m in per_block)})")
        if "memory" in mets:
            print(f"  memory: {a.mem_runs} x {a.mem_idle}s idle per launcher")

    orig_anim = dev.get_anim()
    S.base = {"session": S.name, "harness_rev": harness_revision()}
    try:
        dev.hook("prep")
        meta = dev.metadata()
        if not a.dry_run and meta["uptime_s"] > 1800 and not a.boot_avd:
            log(f"WARNING: device up {meta['uptime_s'] / 60:.0f} min (not freshly cold-booted); recorded in the session row")
        S.base["device"] = {k: meta.get(k) for k in ("fingerprint", "model", "api", "serial", "cpus", "mem_total_kb")}
        S.base["device"]["avd"] = {k: meta["hook"].get(k) for k in ("avd", "cores", "ram_mb", "gpu_mode_cli", "gpu_mode_config")} \
            if meta["hook"].get("kind") == "emulator" else meta["hook"]
        stubs = install_stubs(dev, a)
        cfg.labels = {x["package"]: x["label"] for x in stubs.get("apps", [])} or cfg.labels
        cfg.ime_default = dev.ime() if not a.dry_run else None
        if soft_wanted and not a.dry_run:
            if meta.get("screen") != cfg.ime.get("screen"):
                raise SystemExit(f"soft-keyboard layout is for {cfg.ime.get('screen')}, the device screen is {meta.get('screen')}")
            if cfg.ime_default == cfg.ime["component"] and any(t.get("mode") != "soft" for t in cfg.targets):
                raise SystemExit(f"the default IME is the soft-variant IME ({cfg.ime_default}): the hardware-key variants "
                                 "would run with the soft keyboard on screen; select the usual default IME first")
            dev.set_ime(cfg.ime["component"])  # make sure it is installed and selectable, then back
            dev.set_ime(cfg.ime_default)
        S.base["app_set"] = {"version": stubs.get("version"), "sha256": stubs.get("set_sha256"), "count": len(stubs.get("apps", []))}
        if stubs.get("excluded"):
            S.base["app_set"]["excluded"] = stubs["excluded"]
        argv_rec = [redact_serial(x, a.real_device) if x == a.serial else x for x in argv]
        session_rec = {"type": "session", "session": S.name, "harness_rev": S.base["harness_rev"], "argv": argv_rec,
                       "started": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "host": host_info(), "device": meta,
                       "anim_original": orig_anim, "plan": {"metrics": mets, "anims": anims, "n": n, "rounds": rounds,
                                                            "per_block": per_block}, "app_set": S.base["app_set"],
                       "heavy_app": "com.android.settings (am start -a android.settings.SETTINGS)",
                       "search": {"query": cfg.query, "target": cfg.target, "gap_ms": a.gap_ms, "targets": cfg.targets,
                                  "n_per_query": n_q},
                       "scroll_anims": scroll_anims, "load_gate": {"threshold": a.load_gate, "max_wait_s": a.load_gate_wait,
                                                                   "home_threshold": a.home_load_gate},
                       "ime": {"default": cfg.ime_default, "soft_variant": cfg.ime if soft_wanted else None,
                               "open_window_s": cfg.open_window_s},
                       "search_variants": [M.variant_id(t) for t in cfg.targets],
                       "home_reset": "untimed HOME press before every cold/warm/hot repetition; one declared warm-up "
                                     "HOME return (status warmup) before each block's HOME series",
                       "cold_booted_by_harness": bool(a.boot_avd),
                       "trace": trace_cfg, "keep_home_traces": {"slow_above_ms": a.keep_home_traces,
                                                                "fast_per_launcher_scale": cfg.home_trace_fast_quota},
                       "sf_buffers": bool(a.sf_buffers), "host_regime": a.host_regime,
                       "host_mem": {"emu_pid": emu_pid, "per_return": bool(emu_pid),
                                    "start": hostmem.block_snapshot(emu_pid) if emu_pid else None}}
        S.write(session_rec)
        setups = {}
        for L in launchers:
            L["dev_version"] = (None, None)
            if a.skip_setup:
                L["installed_sha256"] = dev.installed_sha256(L["package"]) if not a.dry_run else None
                L["dev_version"] = dev.version(L["package"]) if not a.dry_run else (None, None)
                setups[L["id"]] = {"id": L["id"], "skip_setup": True,
                                   "compiler_filter_after": dev.compiler_filter(L["package"]) if not a.dry_run else None}
                if L["adapter"].get("calibration"):
                    dev.set_home(L["component"])
                    block_prep(dev, L, cfg)
                    setups[L["id"]]["calibration"] = calibrate_all(dev, L, cfg)
                continue
            log(f"setup {L['id']}")
            try:
                setups[L["id"]] = setup_launcher(dev, L, cfg, a)
            except Exception as e:
                setups[L["id"]] = {"error": str(e)}
                log(f"setup {L['id']} FAILED: {e}")
                L["broken"] = str(e)
        for L in launchers:
            S.write({"type": "launcher", "session": S.name, "id": L["id"], "component": L["component"],
                     "provenance": L["prov"], "adapter": L["adapter"], "adapter_sha256": L["adapter_sha256"],
                     "setup": setups.get(L["id"]), "installed_sha256": L.get("installed_sha256"),
                     "device_version": L.get("dev_version")})
        live = [L for L in launchers if not L.get("broken")]

        S.write({"type": "install_settle", "session": S.name, **install_settle(a)})
        if a.host_regime:
            rec = regime_check(a, adb, cfg, final=True)
            rec["session"] = S.name
            S.write(rec)
            log(f"host regime {a.host_regime}: " + ("passed" if rec["passed"] else f"REFUSED {rec['failed']}"))
            if not rec["passed"] and not a.dry_run:
                raise SystemExit(f"host regime {a.host_regime} refused before round 1: {rec['failed']}")
        t_start = time.time()
        timing = [m for m in mets if m in M.ANIM_METRICS]
        for r in range(1, rounds + 1):
            k = (r - 1) % len(live) if live else 0
            order = live[k:] + live[:k]
            an = anims if r % 2 else list(reversed(anims))
            for s in an:
                dev.set_anim(s)
                for L in order:
                    if a.dry_run and r > 1:
                        continue
                    gate = load_gate(a)
                    reinstalled = ensure_apk(dev, L, cfg, a, live)
                    dev.set_anim(s)  # a re-run setup leaves the scale as it was, but keep it explicit
                    try:
                        dev.set_home(L["component"])
                    except RuntimeError as e:
                        # Skip the block instead of ending the session (Boox Palma: KISS could not be made HOME
                        # after ~20 min installed, sessions boox-smoke-1 and boox-1). The diagnostics say why.
                        diag = dev.adb.q(f"dumpsys package {L['package']} | grep -E 'enabled=|lastDisabledCaller' | head -3; "
                                     f"cmd package query-activities --brief -a android.intent.action.MAIN "
                                     f"-c android.intent.category.HOME | grep -c {L['package']}")
                        log(f"round {r}/{rounds} anim={s} {L['id']}: block SKIPPED ({e}); package state: {diag.strip()}")
                        S.write({"type": "block_skipped", "session": S.name, "round": r, "anim_scale": s,
                                 "launcher": L["id"], "reason": str(e), "diag": diag.strip(),
                                 "ts": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())})
                        continue
                    block_prep(dev, L, cfg)
                    cf = dev.compiler_filter(L["package"]) if not a.dry_run else None
                    cfg.home_window.pop(L["id"], None)  # re-read by the HOME warm-up of this block
                    cfg.host_block.pop(L["id"], None)
                    cfg.sf_last.pop(L["id"], None)
                    cfg.cur_round = r
                    S.write({"type": "block", "session": S.name, "round": r, "anim_scale": s, "launcher": L["id"],
                             "ts": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "load_gate": gate,
                             "compiler_filter": cf, "reinstalled": reinstalled,
                             "host_mem": hostmem.block_snapshot(emu_pid) if emu_pid and not a.dry_run else None})
                    log(f"round {r}/{rounds} anim={s} {L['id']}")
                    for m in timing:
                        if m == "scroll" and s not in scroll_anims:
                            continue
                        if m == "search":
                            # every query/variant gets ceil(n_q / rounds) per block, interleaved q1, q2, q3, q1, ...;
                            # soft-keyboard jobs run after the others, between an IME switch and its restore
                            def interleave(ts):
                                lists = []
                                for t in ts:
                                    vid = M.variant_id(t)
                                    pb = math.ceil(n_q[vid] / rounds)
                                    lists.append([t] * max(0, min(pb, n_q[vid] - (r - 1) * pb)))
                                return [x for i in range(max(map(len, lists), default=0)) for lst in lists if i < len(lst)
                                        for x in [lst[i]]]
                            jobs = interleave([t for t in cfg.targets if t.get("mode") != "soft"])
                            soft_jobs = interleave([t for t in cfg.targets if t.get("mode") == "soft"])
                            calls = [(lambda t=t: M.search_to_app(dev, L, cfg, target=t)) for t in jobs]
                            if soft_jobs and L["adapter"].get("search", {}).get("supported"):
                                calls.append(lambda: soft_begin(dev, L, cfg))
                                calls += [(lambda t=t: M.search_to_app(dev, L, cfg, target=t)) for t in soft_jobs]
                                calls.append(lambda: soft_end(dev, cfg))
                            elif soft_jobs:
                                calls += [(lambda t=t: M.search_to_app(dev, L, cfg, target=t)) for t in soft_jobs]
                        else:
                            reps = min(per_block[m], n[m] - (r - 1) * per_block[m])
                            calls = [(lambda: M.METRICS[m](dev, L, cfg))] * max(0, reps)
                            if m == "home" and calls:
                                calls = [lambda: home_gate(dev, cfg, a), lambda: M.home_warmup(dev, L, cfg)] + calls
                        if a.dry_run:
                            calls = calls[:1]
                        for call in calls:
                            try:
                                rows = call()
                            except Exception as e:
                                rows = [M.row(f"{m}_error", None, status="failed", reason=f"{type(e).__name__}: {e}")]
                            if m == "home":
                                for x in rows:
                                    x["extra"]["home_load_gate"] = cfg.home_gate
                            if (not a.dry_run and rows and m in ("cold", "warm", "hot", "home")
                                    and L["package"] == M.TACHYON_PKG and M.expected_renderer(L)):
                                # renderer check (read-only, after the timed interval): which renderer drew this row
                                try:
                                    rp = M.tachyon_renderer(dev, L)
                                except Exception as e:
                                    rp = {"error": f"{type(e).__name__}: {e}"}
                                for x in rows:
                                    x["extra"]["renderer"] = rp
                                if rp.get("ok") is False:
                                    log(f"  {L['id']} {m}: renderer mismatch {rp}")
                            if not a.dry_run and rows:
                                S.emit(L, dev, s, r, m, rows, cf)
            log(f"round {r} done ({(time.time() - t_start) / 60:.1f} min elapsed)")
        dev.set_anim(1)
        for m in ("footprint", "memory"):
            if m not in mets:
                continue
            for i in range(n[m]):
                k = i % len(live) if live else 0
                for L in live[k:] + live[:k]:
                    if m == "memory" and not a.dry_run:
                        # only this launcher's process alive: shared pages and PSS are not split with
                        # launchers measured earlier (review finding)
                        for o in launchers:
                            if o["package"] != L["package"]:
                                adb.sh(f"am force-stop {o['package']}")
                    gate = load_gate(a) if m == "memory" else None
                    try:
                        dev.set_home(L["component"])
                    except RuntimeError as e:  # as in the timing rounds: skip this launcher, keep the session
                        log(f"{m} {L['id']}: SKIPPED ({e})")
                        S.write({"type": "block_skipped", "session": S.name, "metric": m, "launcher": L["id"],
                                 "reason": str(e)})
                        continue
                    block_prep(dev, L, cfg)
                    log(f"{m} {L['id']} ({i + 1}/{n[m]})" + (f" load1 {gate['load1_before']}" if gate else ""))
                    try:
                        rows = M.METRICS[m](dev, L, cfg)
                    except Exception as e:
                        rows = [M.row(f"{m}_error", None, status="failed", reason=f"{type(e).__name__}: {e}")]
                    S.emit(L, dev, 1, 0, m, rows, dev.compiler_filter(L["package"]) if not a.dry_run else None)
        S.write({"type": "end", "session": S.name, "ended": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
                 "host_end": host_info(), "elapsed_s": round(time.time() - t_start)})
    finally:
        log("restoring: Tachyon as HOME, animation scales, device profile restore")

        def attempt(what, fn):  # each step on its own: one failure must not skip the device restore
            try:
                fn()
            except Exception as e:
                log(f"restore problem ({what}): {e}")

        if getattr(cfg, "ime_default", None):
            attempt("default IME", lambda: dev.set_ime(cfg.ime_default))
        attempt("animation scales", lambda: [adb.sh(f"settings put global {k} {v if v not in ('', 'null') else 1}")
                                             for k, v in orig_anim.items()])
        for L in launchers:  # a same-package control APK (tachyon-pre) may be installed last: put the reference APK back
            if L["id"] == "tachyon" and L["kind"] == "local" and not a.dry_run and \
                    any(o["package"] == L["package"] and o is not L for o in launchers):
                attempt("reinstall tachyon", lambda L=L: dev.installed_sha256(L["package"]) == L["prov"].get("apk_sha256")
                        or setup_launcher(dev, L, cfg, a))
        attempt("Tachyon HOME", lambda: dev.set_home(TACHYON) if (adb.q("pm path io.github.akonan.tachyon").strip() or a.dry_run) else None)
        for L in launchers:
            if L["adapter"].get("restore"):
                attempt(f"adapter restore {L['id']}", lambda L=L: dev.run_steps(L["adapter"]["restore"], dict(cfg.ctx, launcher=L["id"], package=L["package"])))
        for L in launchers:
            if L["package"] != "io.github.akonan.tachyon":
                attempt(f"stop {L['id']}", lambda L=L: adb.sh(f"am force-stop {L['package']}"))
                if a.uninstall_after and L["kind"] in ("fdroid", "github") and not adb.real_device:
                    attempt(f"uninstall {L['id']}", lambda L=L: adb.run("uninstall", L["package"]))
        for t in getattr(cfg, "targets", [cfg.target]):
            attempt("stop target", lambda t=t: adb.sh(f"am force-stop {t['package']}"))
        attempt("device restore hook", lambda: dev.hook("restore"))  # real devices: uninstalls what the run installed
        attempt("HOME intent", lambda: adb.sh("am start -W -a android.intent.action.MAIN -c android.intent.category.HOME"))
        if emu_proc is not None and not a.keep_emulator:
            log("shutting down the emulator this run booted")
            adb.run("emu", "kill", mutate=False)
    if not a.dry_run and S.out.exists():
        import summarize
        summarize.main([str(S.out)])


if __name__ == "__main__":
    main(sys.argv[1:])
