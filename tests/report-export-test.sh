#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
. module/common.sh
DATA=$(mktemp -d)
trap 'rm -rf "$DATA"' EXIT
date() { echo 2026-12-29_19-30-00; }
report() { printf '%s\n' "$PAYLOAD"; }
PAYLOAD=first
A=$(save_report)
PAYLOAD=second
B=$(save_report)
[ "$A" != "$B" ]
[ "$(cat "$A")" = first ]
[ "$(cat "$B")" = second ]
case "$A" in *_2026-12-29_19-30-00_UTC.txt) ;; *) exit 1;; esac
case "$B" in *_2026-12-29_19-30-00_UTC_1.txt) ;; *) exit 1;; esac
echo 'PASS timestamped reports and same-second collision protection'
