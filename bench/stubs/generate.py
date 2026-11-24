#!/usr/bin/env python3
"""Generate the fixed benchmark app set: ~150 tiny stub apps with realistic, varied labels,
plus the search targets and two decoys (app set v5: 150 fillers + 6 targets + 2 decoys). Deterministic (seeded), so every launcher and every machine sees the
same set. The stubs have no code (android:hasCode="false"): the launcher activity is the
framework's own android.app.Activity, the icon an adaptive vector icon in a per-app color.

Output: stubs/build/apks/<package>.apk and stubs/build/manifest.json (labels, packages, sha256).
Needs: Android SDK build-tools (aapt2, zipalign, apksigner), platforms/android-36, keytool.
The signing key is generated locally (stubs/build/stub-signing.p12, throwaway, gitignored).

Usage: python3 -I stubs/generate.py [--count 150] [--sdk ~/Android/Sdk] [--force]
"""
import argparse
import hashlib
import json
import os
import random
import shutil
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
SEED = 20261113
VERSION = 5  # bump when the generated set changes; recorded in every result row

PREFIX = "bench.stub"
# The fixed search targets. Each query must match no other label as a substring (checked below),
# but the queries differ in how much the rest of the set shares with them (added in v4, after
# review: one hand-picked unique-first-letter target decided the search ranking by key count):
#   q1 "zeni" -> Zenith Journal: the only label starting with Z (no filler contains "zen").
#   q2 "sumo" -> Sumo Scores: shares "s" with many labels, "su" with Lunar Sudoku / Summit Doorbell
#               and the prefix "sum" with Summit Doorbell; unique only after the 4th key.
#   q3 "orre" -> Quiet Orrery: matches the SECOND word; "o"/"or" match many labels, "orr" is unique
#               as a substring. A first-word prefix matcher cannot find it at all.
#   (v5, research action plan section 6 item 7) three more targets whose queries collide with no
#   launcher's built-in items (Tachyon's settings catalog and actions, KISS toggles, Kvaesitso
#   providers, the system apps and the launchers' own labels were checked for every prefix):
#   q4 "jasm" -> Jasmine Ledger: clean shared prefix. "ja" is shared with the decoys Jasper Radio and
#               Jaunty Maps, "jas" with Jasper Radio; unique at key 4 for prefix and substring
#               matchers, no fuzzy rival at "jasm".
#   q5 "vk"   -> Viking Kettle: acronym (word initials). No label has "vk" as a prefix or substring;
#               Silver Keyboard is a fuzzy (subsequence) rival.
#   q6 "mqrlin" -> Marlin Ferry: one-typo query (a -> q, the neighbouring key) at the 2nd letter, so
#               no prefix, substring or subsequence matcher finds anything from the 2nd key on.
#   The new labels add no prefix, substring, separator-stripped or subsequence match for any prefix
#   of q1-q3 beyond the single letters "s" and "o" (each already matched by dozens of labels).
TARGETS = [
    {"id": "q1", "package": f"{PREFIX}.target", "label": "Zenith Journal", "query": "zeni", "kind": "unique first letter"},
    {"id": "q2", "package": f"{PREFIX}.target2", "label": "Sumo Scores", "query": "sumo", "kind": "shared 3-letter prefix"},
    {"id": "q3", "package": f"{PREFIX}.target3", "label": "Quiet Orrery", "query": "orre", "kind": "second-word match"},
    {"id": "q4", "package": f"{PREFIX}.target4", "label": "Jasmine Ledger", "query": "jasm", "kind": "clean shared prefix (v5)"},
    {"id": "q5", "package": f"{PREFIX}.target5", "label": "Viking Kettle", "query": "vk", "kind": "acronym (v5)"},
    {"id": "q6", "package": f"{PREFIX}.target6", "label": "Marlin Ferry", "query": "mqrlin", "kind": "one-typo query (v5)",
     "intended": "marlin"},
]
TARGET = TARGETS[0]
# Decoys for q4 (v5): they share the prefixes "ja" / "jas" with the target.
DECOYS = [
    {"package": f"{PREFIX}.decoy1", "label": "Jasper Radio", "for": "q4"},
    {"package": f"{PREFIX}.decoy2", "label": "Jaunty Maps", "for": "q4"},
]

FIRST = [
    "Pocket", "Daily", "Metro", "Lumen", "Swift", "Atlas", "Nova", "Orbit", "Pixel", "Harbor",
    "Maple", "Cedar", "Summit", "Echo", "Quantum", "Bright", "Clever", "Simple", "Smart", "Open",
    "Rapid", "Urban", "Green", "Blue", "Red", "Golden", "Silver", "Little", "Happy", "Calm",
    "North", "Polar", "Solar", "Lunar", "Coral", "Velvet", "Iron", "Crystal", "Wild", "Fresh",
    "Tiny", "Mega", "Hyper", "Kite", "Juniper", "Willow", "Yonder", "Ivy", "Opal", "Quill",
    "Raven", "Tidal", "Umber", "Vivid", "Xeno", "Yellow", "Delta", "Fable", "Glow", "Hush",
]
SECOND = [
    "Budget", "Planner", "Transit", "Photo", "Notes", "Weather", "Radio", "Maps", "Fitness",
    "Recipes", "Scanner", "Wallet", "Reader", "Music", "Podcasts", "Tasks", "Calendar", "Chat",
    "Mail", "Bank", "Taxi", "Food", "Shop", "News", "Translate", "Timer", "Tracker", "Sleep",
    "Yoga", "Garden", "Books", "Cinema", "Tickets", "Parking", "Health", "Pharmacy", "Library",
    "Studio", "Camera", "Gallery", "Notebook", "Diary", "Compass", "Flashlight", "Remote",
    "Keyboard", "VPN", "Backup", "Files", "Clock", "Alarm", "Stocks", "Crypto", "Games", "Chess",
    "Puzzle", "Sudoku", "Learn", "Quiz", "Drive", "Home", "Lights", "Thermostat", "Doorbell",
]
SINGLE = [
    "Stridely", "Duolux", "Moneyly", "Cookbox", "Snapcart", "Readmore", "Tandemly", "Trailhead",
    "Habitize", "Splitly", "Wordplay Pro", "Mindful Lite", "Signalis", "Threadly", "Briefly",
    "Feedbox", "Forecastly", "Ticktock", "Loopy", "Nimbus", "Pebble", "Ripple", "Sprout",
    "Trellis", "Wavelength", "Yarn", "Bloom", "Clarity", "Drift", "Ember", "Fjord", "Grove",
]


def labels(count):
    rnd = random.Random(SEED)
    out, seen = [], set()
    singles = list(SINGLE)
    rnd.shuffle(singles)
    while len(out) < count:
        if singles and rnd.random() < 0.2:
            lab = singles.pop()
        else:
            lab = f"{rnd.choice(FIRST)} {rnd.choice(SECOND)}"
        key = lab.lower()
        if key in seen or TARGET["query"][:3] in key or any(t["query"] in key for t in TARGETS):
            continue
        seen.add(key)
        out.append(lab)
    return out


def color(i):
    rnd = random.Random(SEED + i)
    return "#FF%02X%02X%02X" % (rnd.randint(30, 220), rnd.randint(30, 220), rnd.randint(30, 220))


def run(cmd, **kw):
    r = subprocess.run(cmd, capture_output=True, text=True, **kw)
    if r.returncode:
        sys.exit(f"failed: {' '.join(map(str, cmd))}\n{r.stdout}\n{r.stderr}")
    return r.stdout


def write_project(d, pkg, label, col):
    (d / "res/values").mkdir(parents=True, exist_ok=True)
    (d / "res/drawable").mkdir(parents=True, exist_ok=True)
    (d / "res/mipmap-anydpi-v26").mkdir(parents=True, exist_ok=True)
    esc = label.replace("&", "&amp;").replace("'", "\\'")
    (d / "res/values/strings.xml").write_text(
        f'<resources><string name="app_name">{esc}</string><color name="bg">{col}</color></resources>\n')
    (d / "res/drawable/fg.xml").write_text(
        '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" '
        'android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">'
        '<path android:fillColor="#FFFFFFFF" android:pathData="M54,34a20,20 0 1,0 0.1,0z"/></vector>\n')
    (d / "res/mipmap-anydpi-v26/ic.xml").write_text(
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">'
        '<background android:drawable="@color/bg"/><foreground android:drawable="@drawable/fg"/></adaptive-icon>\n')
    (d / "AndroidManifest.xml").write_text(f'''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="{pkg}"
    android:versionCode="{VERSION}" android:versionName="bench-{VERSION}">
  <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="36"/>
  <application android:label="@string/app_name" android:icon="@mipmap/ic" android:hasCode="false"
      android:allowBackup="false">
    <activity android:name="android.app.Activity" android:exported="true">
      <intent-filter>
        <action android:name="android.intent.action.MAIN"/>
        <category android:name="android.intent.category.LAUNCHER"/>
      </intent-filter>
    </activity>
  </application>
</manifest>
''')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--count", type=int, default=150)
    ap.add_argument("--sdk", default=os.environ.get("ANDROID_HOME") or os.path.expanduser("~/Android/Sdk"))
    ap.add_argument("--out", default=str(HERE / "build"))
    ap.add_argument("--force", action="store_true")
    a = ap.parse_args()
    sdk = Path(a.sdk)
    bt = sorted((sdk / "build-tools").iterdir(), key=lambda p: [int(x) if x.isdigit() else 0 for x in p.name.split(".")])[-1]
    jar = sdk / "platforms/android-36/android.jar"
    out = Path(a.out)
    apks = out / "apks"
    man_path = out / "manifest.json"
    if man_path.exists() and not a.force:
        m = json.loads(man_path.read_text())
        if m.get("version") == VERSION and m.get("count") == a.count and all((apks / f"{x['package']}.apk").exists() for x in m["apps"]):
            print(f"stub set v{VERSION} already built ({len(m['apps'])} apps): {man_path}")
            return
    shutil.rmtree(out / "src", ignore_errors=True)
    apks.mkdir(parents=True, exist_ok=True)
    ks = out / "stub-signing.p12"
    if not ks.exists():
        run(["keytool", "-genkeypair", "-keystore", str(ks), "-storetype", "PKCS12", "-storepass", "benchstub",
             "-keypass", "benchstub", "-alias", "stub", "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
             "-dname", "CN=launcher-bench stub apps"])
    apps = [{"package": f"{PREFIX}.s{i:03d}", "label": lab, "role": "filler"} for i, lab in enumerate(labels(a.count))]
    for t in TARGETS:
        apps.append({"package": t["package"], "label": t["label"], "role": "search-target", "query_id": t["id"]})
    for d in DECOYS:
        apps.append({"package": d["package"], "label": d["label"], "role": "decoy", "query_id": d["for"]})
    for t in TARGETS:
        q = t["query"].lower()
        clash = [x["label"] for x in apps if q in x["label"].lower() and x["package"] != t["package"]]
        if clash:
            sys.exit(f"search query {q!r} also matches {clash}")
    # v5 labels must not change how q1-q3 resolve (beyond the single letters checked by hand above)
    def subseq(q, s):
        it = iter(s)
        return all(c in it for c in q)
    v5 = [x["label"] for x in apps if x.get("query_id") in ("q4", "q5", "q6")]
    for t in TARGETS[:3]:
        for i in range(2, len(t["query"]) + 1):
            p = t["query"][:i]
            bad = [l for l in v5 if subseq(p, l.lower()) or p in "".join(c for c in l.lower() if c.isalpha())]
            if bad:
                sys.exit(f"v5 labels {bad} change the matches of {t['id']} prefix {p!r}")
    if any(l.lower().startswith("z") for l in v5):
        sys.exit("a v5 label starts with z (q1 relies on Zenith Journal being the only Z label)")
    for i, app in enumerate(apps):
        d = out / "src" / app["package"]
        write_project(d, app["package"], app["label"], color(i))
        flat = d / "flat.zip"
        run([str(bt / "aapt2"), "compile", "--dir", str(d / "res"), "-o", str(flat)])
        unsigned = d / "unsigned.apk"
        run([str(bt / "aapt2"), "link", "-o", str(unsigned), "-I", str(jar), "--manifest", str(d / "AndroidManifest.xml"), str(flat)])
        aligned = d / "aligned.apk"
        run([str(bt / "zipalign"), "-f", "-p", "4", str(unsigned), str(aligned)])
        dst = apks / f"{app['package']}.apk"
        run([str(bt / "apksigner"), "sign", "--ks", str(ks), "--ks-pass", "pass:benchstub", "--out", str(dst), str(aligned)])
        app["sha256"] = hashlib.sha256(dst.read_bytes()).hexdigest()
        app["bytes"] = dst.stat().st_size
    shutil.rmtree(out / "src", ignore_errors=True)
    for p in apks.glob("*.idsig"):
        p.unlink()
    set_hash = hashlib.sha256("\n".join(f"{x['package']}\t{x['label']}" for x in apps).encode()).hexdigest()
    man_path.write_text(json.dumps({"version": VERSION, "seed": SEED, "count": a.count, "set_sha256": set_hash,
                                    "search_target": TARGET, "search_targets": TARGETS, "apps": apps}, indent=1) + "\n")
    print(f"built {len(apps)} stub apks in {apks} (set sha256 {set_hash[:12]})")


if __name__ == "__main__":
    main()
