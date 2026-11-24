"""Shared helpers: adb wrapper with the emulator guard, logging, hashing. Standard library only."""
import hashlib
import json
import os
import re
import shlex
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SDK = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or os.path.expanduser("~/Android/Sdk"))
ADB_BIN = str(SDK / "platform-tools" / "adb")


def build_tools():
    d = SDK / "build-tools"
    vers = sorted((p for p in d.iterdir() if p.is_dir()), key=lambda p: [int(x) if x.isdigit() else 0 for x in re.split(r"[.-]", p.name)])
    return vers[-1]


def log(msg):
    print(f"[{time.strftime('%H:%M:%S')}] {msg}", file=sys.stderr, flush=True)


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def harness_revision():
    """sha256 over every file that defines behaviour (scripts, adapters, device hooks, launcher list)."""
    files = [ROOT / "bench.sh", ROOT / "launchers.json", ROOT / "stubs" / "generate.py"]
    for sub in ("lib", "adapters", "devices"):
        files += sorted((ROOT / sub).glob("*"))
    h = hashlib.sha256()
    for f in files:
        if f.is_file() and f.suffix in ("", ".sh", ".py", ".json"):
            h.update(f.relative_to(ROOT).as_posix().encode() + b"\0")
            h.update(f.read_bytes() + b"\0")
    return h.hexdigest()


class GuardError(Exception):
    pass


class Adb:
    """adb bound to ONE serial. Refuses anything that is not emulator-* unless real_device=True.
    dry_run prints every command that would change device state instead of running it."""

    def __init__(self, serial, real_device=False, dry_run=False):
        if not serial:
            raise GuardError("--serial is required (the harness never picks a device itself)")
        if not re.fullmatch(r"emulator-\d+", serial) and not real_device:
            raise GuardError(f"refusing serial {serial!r}: not an emulator (pass --real-device to override)")
        self.serial = serial
        self.dry_run = dry_run
        self.real_device = real_device

    def _cmd(self, args):
        return [ADB_BIN, "-s", self.serial] + list(args)

    def run(self, *args, check=False, timeout=120, mutate=True, input_bytes=None):
        cmd = self._cmd(args)
        if self.dry_run and mutate:
            print("DRY-RUN:", " ".join(shlex.quote(c) for c in cmd))
            return ""
        r = subprocess.run(cmd, capture_output=True, timeout=timeout, input=input_bytes)
        out = r.stdout.decode("utf-8", "replace").replace("\r", "")
        if check and r.returncode:
            raise RuntimeError(f"adb {' '.join(args)} failed ({r.returncode}): {out}{r.stderr.decode('utf-8', 'replace')}")
        return out

    def sh(self, cmd, **kw):
        """adb shell <cmd>. Reads that never change state should pass mutate=False (they also run in dry-run)."""
        return self.run("shell", cmd, **kw)

    def q(self, cmd, **kw):
        """Read-only query (runs even in dry-run)."""
        return self.run("shell", cmd, mutate=False, **kw)

    def getprop(self, name):
        return self.q(f"getprop {name}").strip()

    def state(self):
        r = subprocess.run(self._cmd(["get-state"]), capture_output=True, timeout=20)
        return r.stdout.decode().strip()

    def emu(self, *args):
        return self.run("emu", *args, mutate=False, timeout=20)


def load_json(path, default=None):
    try:
        return json.loads(Path(path).read_text())
    except FileNotFoundError:
        return default


def percentile(vals, p):
    s = sorted(vals)
    if not s:
        return None
    k = (len(s) - 1) * p / 100.0
    lo = int(k)
    hi = min(lo + 1, len(s) - 1)
    return s[lo] + (s[hi] - s[lo]) * (k - lo)
