"""APK acquisition and provenance. APKs are untrusted data: they are only downloaded from the
official source named in launchers.json (F-Droid repo or the project's GitHub releases), hashed,
inspected with the SDK's aapt2/apksigner (which parse, never execute) and installed on the
emulator. Nothing from an APK is ever run on the host.

Per launcher this records: package, versionName, versionCode, source URL, APK sha256 + size,
signer certificate SHA-256 and whether it matches the published signer, min/targetSdk, requested
permissions, declared services and receivers.
"""
import json
import os
import re
import subprocess
import time
import urllib.request
import zipfile
from pathlib import Path

from common import ROOT, build_tools, log, sha256_file

CACHE = ROOT / "cache"
APKS = CACHE / "apks"
UA = {"User-Agent": "launcher-bench/1"}
FDROID_REPO = "https://f-droid.org/repo"
# F-Droid main repo signing certificate (index entry.jar), SHA-256.
FDROID_REPO_CERT = "43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab"


def _get(url, dst):
    tmp = Path(str(dst) + ".part")
    tmp.parent.mkdir(parents=True, exist_ok=True)
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=120) as r, open(tmp, "wb") as f:
        while True:
            b = r.read(1 << 20)
            if not b:
                break
            f.write(b)
    tmp.replace(dst)


def fdroid_index(max_age_h=24):
    """index-v2.json, authenticated through entry.jar (signed by the F-Droid repo key)."""
    idx = CACHE / "fdroid-index-v2.json"
    entry = CACHE / "fdroid-entry.jar"
    fresh = idx.exists() and entry.exists() and time.time() - entry.stat().st_mtime < max_age_h * 3600
    if not fresh:
        log("fetching F-Droid entry.jar + index-v2.json")
        _get(f"{FDROID_REPO}/entry.jar", entry)
        _get(f"{FDROID_REPO}/index-v2.json", idx)
    verdict = {"entry_jar_signer_ok": None, "index_sha256_ok": None}
    try:
        out = subprocess.run(["keytool", "-printcert", "-jarfile", str(entry)], capture_output=True, text=True).stdout
        m = re.search(r"SHA256:\s*([0-9A-F:]+)", out)
        cert = m.group(1).replace(":", "").lower() if m else None
        js = subprocess.run(["jarsigner", "-verify", str(entry)], capture_output=True, text=True).stdout
        verdict["entry_jar_signer_ok"] = cert == FDROID_REPO_CERT and "jar verified" in js
        with zipfile.ZipFile(entry) as z:
            ej = json.loads(z.read("entry.json"))
        want = ej["index"]["sha256"]
        verdict["index_sha256_ok"] = want == sha256_file(idx)
    except Exception as e:  # recorded, not fatal: the APK signer check below still applies
        verdict["error"] = str(e)
    return json.loads(idx.read_text()), verdict


def badging(apk):
    bt = build_tools()
    out = subprocess.run([str(bt / "aapt2"), "dump", "badging", str(apk)], capture_output=True, text=True).stdout
    info = {}
    m = re.search(r"package: name='([^']+)' versionCode='([^']*)' versionName='([^']*)'", out)
    if m:
        info.update(package=m.group(1), versionCode=int(m.group(2) or 0), versionName=m.group(3))
    m = re.search(r"minSdkVersion:'(\d+)'", out)
    info["minSdk"] = int(m.group(1)) if m else None
    m = re.search(r"targetSdkVersion:'(\d+)'", out)
    info["targetSdk"] = int(m.group(1)) if m else None
    info["permissions"] = sorted(set(re.findall(r"uses-permission: name='([^']+)'", out)))
    xml = subprocess.run([str(bt / "aapt2"), "dump", "xmltree", "--file", "AndroidManifest.xml", str(apk)],
                         capture_output=True, text=True).stdout
    comps = {"service": [], "receiver": [], "provider": []}
    cur = None
    for line in xml.splitlines():
        s = line.strip()
        m = re.match(r"E: (\w+)", s)
        if m:
            cur = m.group(1) if m.group(1) in comps else None
            continue
        if cur and "android:name" in s:
            m = re.search(r'="([^"]+)"', s)
            if m:
                comps[cur].append(m.group(1))
                cur = None
    info["services"] = comps["service"]
    info["receivers"] = comps["receiver"]
    info["providers"] = comps["provider"]
    return info


def signer(apk):
    bt = build_tools()
    out = subprocess.run([str(bt / "apksigner"), "verify", "--print-certs", "-v", str(apk)], capture_output=True, text=True)
    txt = out.stdout + out.stderr
    certs = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)", txt)
    dn = re.findall(r"Signer #\d+ certificate DN: (.+)", txt)
    schemes = re.findall(r"Verified using (v[\d.]+) scheme[^:]*: true", txt)
    return {"verifies": out.returncode == 0 and "Verifies" in txt, "cert_sha256": certs, "cert_dn": dn, "schemes": schemes}


def apk_contents(apk):
    """Zip-directory facts (read with zipfile: the archive is parsed, nothing is extracted or run):
    whether the APK bundles a Baseline Profile (assets/dexopt/baseline.prof, installed by
    androidx.profileinstaller or by the package manager) and its size."""
    out = {"baseline_prof_bytes": None, "baseline_profm_bytes": None, "dex_files": None}
    try:
        with zipfile.ZipFile(apk) as z:
            names = {i.filename: i.file_size for i in z.infolist()}
        out["baseline_prof_bytes"] = names.get("assets/dexopt/baseline.prof")
        out["baseline_profm_bytes"] = names.get("assets/dexopt/baseline.profm")
        out["dex_files"] = sum(1 for n in names if re.fullmatch(r"classes\d*\.dex", n))
    except (zipfile.BadZipFile, OSError) as e:
        out["zip_error"] = str(e)
    return out


def local_source_info(apk):
    """For our own local build: what a reader would need to reproduce it, and an honest label for the
    signer check (it compares against a value the owner wrote into launchers.json)."""
    info = {"signer_check": "self-attested (expected signer written by the owner; no independent publication)"}
    bt = build_tools()
    xml = subprocess.run([str(bt / "aapt2"), "dump", "xmltree", "--file", "AndroidManifest.xml", str(apk)],
                         capture_output=True, text=True).stdout
    def flag(name):
        m = re.search(rf"android:{name}\([^)]*\)=(?:\(type 0x12\)0x)?(\w+)", xml)
        return None if not m else m.group(1).lower() not in ("false", "0")
    info["debuggable"] = bool(flag("debuggable"))
    info["manifest_hardware_accelerated"] = flag("hardwareAccelerated")
    src = Path(apk).resolve().parent.parent  # .../android/dist/<apk> -> .../android
    try:
        top = subprocess.run(["git", "-C", str(src), "rev-parse", "--show-toplevel"], capture_output=True, text=True).stdout.strip()
        head = subprocess.run(["git", "-C", str(src), "rev-parse", "HEAD"], capture_output=True, text=True).stdout.strip()
        st = subprocess.run(["git", "-C", str(src), "status", "--porcelain", "--", "."], capture_output=True, text=True).stdout
        info["source_git"] = {"toplevel": top, "head": head,
                              "source_tracked": not st.startswith("??") and bool(top),
                              "dirty_or_untracked_entries": len(st.splitlines())}
    except OSError as e:
        info["source_git"] = {"error": str(e)}
    # content hash of the source tree that produced the APK (no build outputs), so a later
    # publication of the source can be matched to these numbers
    h = __import__("hashlib").sha256()
    n = 0
    for f in sorted(src.rglob("*")):
        rel = f.relative_to(src).as_posix()
        if not f.is_file() or any(part in ("build", ".gradle", "dist", ".idea", ".kotlin", "perf") for part in f.relative_to(src).parts) \
                or rel == "local.properties":
            continue
        h.update(rel.encode() + b"\0" + f.read_bytes() + b"\0")
        n += 1
    info["source_tree_sha256"] = h.hexdigest()
    info["source_tree_files"] = n
    info["source_dir"] = str(src)
    return info


def normalize(e):
    """Map a launchers.json entry (schema 1, written by the launcher-survey step) to what the
    harness needs. Unknown/extra keys are kept untouched in launchers.json."""
    pkg = e.get("pkg") or e.get("package")
    act = e.get("homeActivity") or ""
    if act.startswith(pkg + "."):
        comp = f"{pkg}/{act[len(pkg):]}"
    elif "/" in act:
        comp = act
    else:
        comp = f"{pkg}/{act}" if act else None
    url = e.get("apkUrl")
    src = (e.get("source") or "") if isinstance(e.get("source"), str) else json.dumps(e.get("source"))
    if url and url.startswith("https://f-droid.org/"):
        kind = "fdroid"
    elif url and url.startswith("https://github.com/"):
        kind = "github"
    elif url and url.startswith("file://"):
        kind = "local"
    elif src.lower().startswith("system image") or e.get("id") == "stock":
        kind = "system"
    else:
        kind = "unavailable"
    signer = e.get("expectedSignerSha256") or (e.get("signerSha256") if kind in ("github", "local") else None)
    return {"id": e["id"], "name": e.get("name", e["id"]), "package": pkg, "component": comp,
            "include": bool(e.get("include", True)), "kind": kind, "url": url,
            "cached": e.get("cachedApk"), "expected_sha256": e.get("apkSha256") if kind in ("github",) else None,
            "expected_signer": [signer.lower()] if signer else [], "versionCode": e.get("versionCode") if kind != "system" else None,
            "source_text": src}


def acquire(L, adb=None, dry_run=False):
    """Return (apk_path or None, provenance dict). Downloads into cache/apks/<pkg>/ when needed."""
    pkg, kind = L["package"], L["kind"]
    d = APKS / pkg
    prov = {"package": pkg, "source_type": kind, "source": L["source_text"]}
    url = L["url"]
    if kind == "fdroid":
        index, iv = fdroid_index()
        prov["fdroid_index"] = iv
        p = index["packages"].get(pkg)
        if not p:
            raise RuntimeError(f"{pkg} not in F-Droid index")
        vers = {v["manifest"]["versionCode"]: v for v in p["versions"].values()}
        vc = int(L.get("versionCode") or max(vers))
        if vc not in vers:  # e.g. an F-Droid archive build: no index entry here, fall back to expected signer
            prov.update(source_url=url, published_sha256=None, published_signer=L["expected_signer"],
                        index_note=f"versionCode {vc} not in main index")
        else:
            v = vers[vc]
            want_url = FDROID_REPO + v["file"]["name"]
            if url and url != want_url:
                raise RuntimeError(f"{pkg}: launchers.json URL {url} != index {want_url}")
            url = want_url
            prov.update(source_url=url, published_sha256=v["file"]["sha256"],
                        published_signer=v["manifest"].get("signer", {}).get("sha256", []))
        apk = d / url.rsplit("/", 1)[1]
    elif kind == "github":
        if "/releases/download/" not in url:
            raise RuntimeError(f"{pkg}: github source must be a release asset URL, got {url}")
        apk = (ROOT / L["cached"]) if L.get("cached") else d / url.rsplit("/", 1)[1]
        prov.update(source_url=url, published_sha256=L["expected_sha256"], published_signer=L["expected_signer"],
                    signer_note="expected signer recorded by the survey from the upstream release (no separate signed index)")
    elif kind == "local":
        apk = Path(url[len("file://"):])
        if not apk.is_absolute():  # relative to the bench directory, e.g. file://../android/dist/x.apk
            apk = ROOT / apk
        prov.update(source_url=url, published_signer=L["expected_signer"], note="local build (our launcher)")
    elif kind == "system":
        apk = None
        if adb is not None:
            path = [x[8:] for x in adb.q(f"pm path {pkg}").strip().splitlines() if x.startswith("package:")]
            if path:
                d.mkdir(parents=True, exist_ok=True)
                apk = d / "system-base.apk"
                if not dry_run:
                    adb.run("pull", path[0], str(apk), mutate=False)  # hashed and parsed only
                prov.update(source_url=f"device:{path[0]}", device_path=path[0], published_signer=[])
        if apk is None or not apk.exists():
            return None, prov
    else:
        raise RuntimeError(f"{pkg}: no installable source ({L['source_text']})")

    if kind in ("fdroid", "github") and not apk.exists():
        if dry_run:
            print(f"DRY-RUN: download {url} -> {apk}")
            return None, prov
        d.mkdir(parents=True, exist_ok=True)
        log(f"downloading {url}")
        _get(url, apk)
    if not apk.exists():
        raise RuntimeError(f"{pkg}: APK missing at {apk}")
    sha = sha256_file(apk)
    prov.update(apk_path=str(apk), apk_sha256=sha, apk_bytes=apk.stat().st_size)
    if prov.get("published_sha256"):
        prov["sha256_matches_published"] = prov["published_sha256"] == sha
        if not prov["sha256_matches_published"]:
            raise RuntimeError(f"{pkg}: sha256 {sha} != published {prov['published_sha256']} (refusing to install)")
    prov.update(badging(apk))
    prov.update(apk_contents(apk))
    if kind == "local":
        prov.update(local_source_info(apk))
    if kind == "system":
        prov["signer_note"] = ("system image app: no published reference signer exists; the certificate digest and the "
                               "device build fingerprint identify it")
    sig = signer(apk)
    prov["signer"] = sig
    pub = [s.lower() for s in prov.get("published_signer") or []]
    prov["signer_matches_published"] = (set(sig["cert_sha256"]) <= set(pub)) if pub else None
    if kind in ("fdroid", "github") and prov["signer_matches_published"] is not True:
        raise RuntimeError(f"{pkg}: signer {sig['cert_sha256']} not verified against published {pub} (refusing to install)")
    if not sig["verifies"] and kind != "system":
        raise RuntimeError(f"{pkg}: apksigner verify failed")
    if prov.get("package") and prov["package"] != pkg:
        raise RuntimeError(f"{pkg}: APK declares package {prov['package']}")
    if L.get("versionCode") and prov.get("versionCode") != int(L["versionCode"]):
        raise RuntimeError(f"{pkg}: APK versionCode {prov.get('versionCode')} != {L['versionCode']}")
    return apk, prov
