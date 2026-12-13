"""Device-level helpers on top of Adb: HOME switching with verification, animation scales,
heavy app, adapter step execution, metadata (fingerprint, AVD config, compiler filter)."""
import hashlib
import json
import os
import re
import subprocess
import time
from pathlib import Path

from common import ROOT, log

HOME_Q = "-a android.intent.action.MAIN -c android.intent.category.HOME"
ANIM_KEYS = ("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
# The fixed "heavy app" every return-to-HOME starts from: system Settings (present on every
# image, a real multi-window AndroidX app with a list; not one of our stubs). See docs/methodology.md.
HEAVY = "am start -W -a android.settings.SETTINGS"
HEAVY_PKG = "com.android.settings"


def calib_key(key, ctx):
    """Calibrated points are per search query (search_result@q1, @q2, ...)."""
    return f"{key}@{ctx['qid']}" if ctx.get("qid") else key


def redact_serial(serial, real_device):
    """A real phone's serial never goes into results (they may be published): a short hash instead."""
    return "sha256:" + hashlib.sha256(serial.encode()).hexdigest()[:16] if real_device else serial


class Dev:
    def __init__(self, adb, profile):
        self.adb = adb
        self.profile = profile  # devices/<profile>.sh
        self.w, self.h = 1080, 1920
        self.calib = {}
        self.calib_candidates = {}
        self.hook_env = {}

    # ------------------------------------------------------------------ hooks
    def hook(self, action, *args):
        """devices/<profile>.sh <action> [args]: preflight | info | prep | post_install <pkg>... | restore."""
        script = ROOT / "devices" / f"{self.profile}.sh"
        if not script.exists():
            raise RuntimeError(f"device profile {script} missing")
        env = {"SERIAL": self.adb.serial, "ADB": f"{self.adb._cmd([])[0]}", "DRY_RUN": "1" if self.adb.dry_run else "0",
               "REAL_DEVICE": "1" if self.adb.real_device else "0", "PATH": "/usr/bin:/bin", "HOME": str(Path.home())}
        env.update(self.hook_env)  # BENCH_SESSION, BENCH_LAUNCHER_PKGS, BENCH_LAUNCHER_APKS (set by bench.py)
        for k in ("DEVICE_CONF", "DEVICE_NOTE"):  # owner-supplied: device config file, e-ink refresh note
            if os.environ.get(k):
                env[k] = os.environ[k]
        r = subprocess.run(["bash", str(script), action, *args], capture_output=True, text=True, env=env, timeout=900)
        if r.returncode:
            raise RuntimeError(f"device hook {self.profile} {action} failed: {r.stderr.strip()}")
        if r.stderr.strip():
            log(r.stderr.strip())
        return r.stdout

    # ------------------------------------------------------------------ basics
    def screen(self):
        out = self.adb.q("wm size")
        m = re.findall(r"(\d+)x(\d+)", out)
        if m:
            self.w, self.h = map(int, m[-1])
        return self.w, self.h

    def px(self, xy):
        x, y = xy
        return int(x * self.w) if x <= 1 else int(x), int(y * self.h) if y <= 1 else int(y)

    def top_is(self, component):
        """True when the top resumed activity is `component` (pkg/.Act or pkg/full.Act)."""
        pkg, act = self.top()
        want_pkg, want_act = component.split("/", 1)
        full = lambda p, a: f"{p}{a}" if a and a.startswith(".") else a
        return pkg == want_pkg and full(pkg, act) == full(want_pkg, want_act)

    def top(self):
        out = self.adb.q("dumpsys activity activities | grep -m1 topResumedActivity")
        m = re.search(r"u0 ([^ ]+)/([^ ]+)", out)
        return (m.group(1), m.group(2)) if m else (None, None)

    def pidof(self, pkg):
        return self.adb.q(f"pidof {pkg}").strip()

    def set_anim(self, scale):
        self.anim = scale
        self.adb.sh("; ".join(f"settings put global {k} {scale}" for k in ANIM_KEYS))

    def ime(self):
        return self.adb.q("settings get secure default_input_method").strip()

    def set_ime(self, component):
        """Select an input method (`ime enable` + `ime set`) and verify it."""
        if not component:
            return
        self.adb.sh(f"ime enable {component} >/dev/null; ime set {component} >/dev/null")
        if not self.adb.dry_run and self.ime() != component:
            raise RuntimeError(f"default IME is {self.ime()!r} after ime set {component}")

    def ime_insets_bottom(self):
        """Bottom inset of the shown IME in px (dumpsys window: the ime source control's insets hint), or None."""
        out = self.adb.q("dumpsys window | grep -m1 'mType=ime'")
        m = re.search(r"mInsetsHint=Insets\{left=\d+, top=\d+, right=\d+, bottom=(\d+)\}", out)
        return int(m.group(1)) if m else None

    def get_anim(self):
        return {k: self.adb.q(f"settings get global {k}").strip() for k in ANIM_KEYS}

    def heavy(self, settle=1.0):
        self.adb.sh(HEAVY)
        time.sleep(settle)

    def key(self, code):
        self.adb.sh(f"input keyevent {code}")

    def resolved_home(self):
        out = self.adb.q(f"cmd package resolve-activity --brief {HOME_Q}").strip().splitlines()
        return out[-1].strip() if out else ""

    def set_home(self, component, tries=3):
        # Retries: on the Boox Palma (session boox-smoke-1) one switch right after another
        # launcher's block left the previous HOME in place, and the same command worked by hand.
        pkg, act = component.split("/", 1)
        full = component if not act.startswith(".") else f"{pkg}/{pkg}{act}"
        got = ""
        for i in range(tries):
            self.adb.sh(f"cmd package set-home-activity {component}")
            if self.adb.dry_run:
                return True
            got = self.resolved_home()
            if got in (component, full):
                return True
            log(f"set-home-activity {component}: HOME is {got!r} (try {i + 1}/{tries})")
            # boox-3: during the session the system disabled the whole KISS package (enabled=3,
            # lastDisabledCaller android; not reproduced by hand), which removes its HOME activity.
            # Same policy as the device hook's post_install: re-enable what the device disabled.
            st = re.search(r"\benabled=(\d)", self.adb.q(f"dumpsys package {pkg} | grep -m1 ' enabled='"))
            if st and st.group(1) in ("2", "3", "4"):
                log(f"{pkg} is disabled (enabled={st.group(1)}): pm enable --user 0 {pkg}")
                self.adb.sh(f"pm enable --user 0 {pkg}")
            time.sleep(3)
        raise RuntimeError(f"HOME is {got!r} after set-home-activity {component} ({tries} tries)")

    def compiler_filter(self, pkg):
        out = self.adb.q(f"dumpsys package {pkg} | sed -n '/Dexopt state/,/^$/p'")
        m = re.findall(r"\[status=([^\]]+)\]\s*\[reason=([^\]]+)\]", out)
        return {"filter": m[0][0], "reason": m[0][1]} if m else {"filter": None, "reason": None}

    def version(self, pkg):
        out = self.adb.q(f"dumpsys package {pkg} | grep -m2 -E 'versionCode|versionName'")
        vc = re.search(r"versionCode=(\d+)", out)
        vn = re.search(r"versionName=([^\r\n]+)", out)  # names may contain spaces ("1.12.2 Build 0")
        return (vn.group(1).strip() if vn else None, int(vc.group(1)) if vc else None)

    def installed_sha256(self, pkg):
        p = self.adb.q(f"pm path {pkg}").strip().splitlines()
        p = [x[8:] for x in p if x.startswith("package:")]
        if not p:
            return None
        out = self.adb.q(f"sha256sum {p[0]}").split()
        return out[0] if out else None

    # ------------------------------------------------------------------ adapter steps
    def step_cmd(self, st, ctx):
        """Translate one adapter step to a device shell snippet (None = host-side step)."""
        op = st["op"]
        if op == "swipe":
            (x1, y1), (x2, y2) = self.px(st["from"]), self.px(st["to"])
            return f"input swipe {x1} {y1} {x2} {y2} {st.get('ms', 150)}"
        if op == "tap":
            x, y = self.px(st["at"])
            return f"input tap {x} {y}"
        if op == "tap_calibrated":
            key = calib_key(st["key"], ctx)
            c = self.calib.get(ctx["launcher"], {}).get(key)
            if not c:
                raise RuntimeError(f"no calibration for {key}")
            return f"input tap {c[0]} {c[1]}"
        if op == "key":
            return f"input keyevent {st['code']}"
        if op == "sleep":
            return f"sleep {st['ms'] / 1000:.3f}"
        if op == "shell":
            return st["cmd"]
        return None

    def run_steps(self, steps, ctx):
        for st in steps or []:
            op = st["op"]
            if op == "tap_text":
                self.tap_text(st["text"].format(**ctx), optional=st.get("optional", False), pkg=st.get("pkg"))
            elif op == "back_until":
                for _ in range(st.get("max", 3)):
                    if self.adb.dry_run or self.top()[0] == ctx["package"]:
                        break
                    self.key("KEYCODE_BACK")
                    time.sleep(1.0)
            elif op == "type_query":
                # the soft variant's calibration types on the soft keyboard (ctx["type_script"])
                self.adb.sh(ctx.get("type_script") or self.typing_script(ctx["query"], ctx.get("gap_ms", 150)))
            elif op == "calibrate":
                self.calibrate(ctx, st)
            elif op == "wait_ime":  # poll until the soft keyboard is shown (bounded); used by soft-variant calibration
                t_end = time.time() + st.get("max_ms", 4000) / 1000
                while not self.adb.dry_run and time.time() < t_end and \
                        "mInputShown=true" not in self.adb.q("dumpsys input_method | grep -m1 mInputShown"):
                    time.sleep(0.2)
            elif op == "home":
                self.key("KEYCODE_HOME")
                time.sleep(st.get("wait_ms", 1000) / 1000)
            else:
                cmd = self.step_cmd(st, ctx)
                if cmd:
                    self.adb.sh(cmd)
                if op != "sleep":
                    time.sleep(st.get("wait_ms", 0) / 1000)

    def typing_script(self, query, gap_ms, markers=False):
        parts = []
        for i, ch in enumerate(query.upper(), 1):
            code = f"KEYCODE_{ch}" if ch.isalnum() else ("KEYCODE_SPACE" if ch == " " else None)
            if not code:
                raise ValueError(f"unsupported query char {ch!r}")
            if markers:
                parts.append(f"echo 'I|0|bench:key:{i}' > /sys/kernel/tracing/trace_marker")
            parts.append(f"input keyevent {code}")
            parts.append(f"sleep {gap_ms / 1000:.3f}")
        return "; ".join(parts)

    def ui_nodes(self):
        # The old file is removed first and a failed dump is an error, not an empty or stale screen:
        # on the Boox Palma the dump was killed (exit 137) while another UiAutomation client (an
        # agent-device session) held the device, and the optional "Skip" tap of Pie's welcome page
        # then quietly did nothing (boox-2, coldfix-ab-3 timed PreferencesActivity, not Pie's home).
        xml = self.adb.q("rm -f /sdcard/bench-ui.xml; uiautomator dump /sdcard/bench-ui.xml >/dev/null 2>&1 "
                         "&& cat /sdcard/bench-ui.xml || echo BENCH_DUMP_FAILED", timeout=60)
        if "BENCH_DUMP_FAILED" in xml or "<hierarchy" not in xml:
            raise RuntimeError("uiautomator dump failed (is another UiAutomation client, e.g. an agent-device "
                               "or Appium session, attached to the device?)")
        nodes = []
        for m in re.finditer(r"<node [^>]*>", xml):
            n = m.group(0)
            g = lambda k: (re.search(rf' {k}="([^"]*)"', n) or [None, ""])[1]
            b = re.findall(r"\d+", g("bounds"))
            if len(b) == 4:
                x1, y1, x2, y2 = map(int, b)
                nodes.append({"text": g("text"), "desc": g("content-desc"), "pkg": g("package"), "id": g("resource-id"),
                              "center": ((x1 + x2) // 2, (y1 + y2) // 2), "bounds": (x1, y1, x2, y2)})
        return nodes

    def find_text(self, text, pkg=None):
        for n in self.ui_nodes():
            if (n["text"] == text or n["desc"] == text) and (pkg is None or n["pkg"] == pkg):
                return n
        return None

    def tap_text(self, text, optional=False, pkg=None):
        if self.adb.dry_run:
            print(f"DRY-RUN: tap node with text {text!r}")
            return True
        n = self.find_text(text, pkg)
        if not n:
            if optional:
                return False
            raise RuntimeError(f"no node with text {text!r}")
        self.adb.sh(f"input tap {n['center'][0]} {n['center'][1]}")
        time.sleep(0.8)
        return True

    def calibrate(self, ctx, st):
        """Find a node (e.g. the search result for the target app) once, outside measured runs."""
        if self.adb.dry_run:
            self.calib.setdefault(ctx["launcher"], {})[calib_key(st["key"], ctx)] = (0, 0)
            return
        text = st["text"].format(**ctx)
        # Every matching node, not just the first: a launcher can show the target label in more than
        # one place (Pixel Launcher put "Zenith Journal" in its predicted hotseat row, which comes
        # first in the dump; full-1 calibrated onto it and every stock search tapped the keyboard).
        # Optional "within": [x0, y0, x1, y1] screen fractions; among the remaining nodes the topmost wins.
        cands = [n for n in self.ui_nodes()
                 if (n["text"] == text or n["desc"] == text) and n["pkg"] == ctx["package"]]
        if st.get("within"):
            w, h = self.screen()
            x0, y0, x1, y1 = st["within"]
            inside = [n for n in cands
                      if x0 * w <= n["center"][0] <= x1 * w and y0 * h <= n["center"][1] <= y1 * h]
        else:
            inside = cands
        if not inside:
            raise RuntimeError(f"calibration {st['key']}: no node {text!r} in {ctx['package']}"
                               f" within {st.get('within')} (candidates: {[c['center'] for c in cands]})")
        n = min(inside, key=lambda c: (c["center"][1], c["center"][0]))
        key = calib_key(st["key"], ctx)
        self.calib.setdefault(ctx["launcher"], {})[key] = n["center"]
        self.calib_candidates.setdefault(ctx["launcher"], {})[key] = [c["center"] for c in cands]
        log(f"calibrated {ctx['launcher']}.{key} = {n['center']}"
            + (f" (candidates: {[c['center'] for c in cands]})" if len(cands) > 1 else ""))

    # ------------------------------------------------------------------ metadata
    def metadata(self):
        a = self.adb
        meta = {
            "serial": redact_serial(a.serial, a.real_device),
            "fingerprint": a.getprop("ro.build.fingerprint"),
            "model": a.getprop("ro.product.model"),
            "manufacturer": a.getprop("ro.product.manufacturer"),
            "api": int(a.getprop("ro.build.version.sdk") or 0),
            "release": a.getprop("ro.build.version.release"),
            "abi": a.getprop("ro.product.cpu.abi"),
            "cpus": int((a.q("nproc").strip() or "0")),
            "mem_total_kb": int((re.search(r"MemTotal:\s+(\d+)", a.q("cat /proc/meminfo")) or [0, 0])[1]),
            "uptime_s": float((a.q("cat /proc/uptime").split() or ["0"])[0]),
            "boot_id": a.q("cat /proc/sys/kernel/random/boot_id").strip(),
            "screen": "x".join(map(str, self.screen())),
            "density": a.q("wm density").strip().split(":")[-1].strip(),
        }
        try:
            meta["hook"] = json.loads(self.hook("info") or "{}")
        except (json.JSONDecodeError, RuntimeError) as e:
            if not a.dry_run and isinstance(e, RuntimeError):
                raise
            meta["hook"] = {"error": str(e)}
        return meta
