#!/usr/bin/env bash
# launcher-bench: one command for the whole Android HOME launcher benchmark.
#
#   ./bench.sh --serial emulator-5554 --launchers all --runs 30 [--metrics cold,home,...] [--anim 0,1]
#   ./bench.sh --serial emulator-5554 --launchers tachyon,olauncher,stock --runs 5 --dry-run
#   ./bench.sh summarize results/<session>.jsonl        # md + csv + html next to it
#   ./bench.sh compare results/<emulator>.jsonl results/<device>.jsonl --anim 0   # transfer check
#   ./bench.sh site-data                                # results/summary-*.csv -> ../site/data.js
#
# Emulator serials only, unless --real-device (and a devices/<profile>.sh) is given.
# Raw rows: results/<session>.jsonl (one file per session, never overwritten); then summarized.
set -euo pipefail
cd "$(dirname "$0")"
if [[ "${1:-}" == summarize ]]; then shift; exec python3 -I lib/summarize.py "$@"; fi
if [[ "${1:-}" == compare ]]; then shift; exec python3 -I lib/compare.py "$@"; fi   # reference.jsonl device.jsonl
if [[ "${1:-}" == site-data ]]; then shift; exec python3 -I lib/site_data.py "$@"; fi
exec python3 -I lib/bench.py "$@"   # summarizes the session itself at the end
