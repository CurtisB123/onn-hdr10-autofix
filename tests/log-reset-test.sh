#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
. module/common.sh
DATA=$(mktemp -d)
trap 'rm -rf "$DATA"' EXIT
printf '%s\n' '2026-12-29 [OK] HDMI output: HDR10 (4s)' > "$DATA/monitor.log.old"
printf '%s\n' '2026-12-29 [WARN] HDMI output: SDR (4s); HDR10 not confirmed' > "$DATA/monitor.log"
printf 'INTERVAL=2\n' > "$DATA/config.conf"
before=$(retained_log_snapshot)
printf '%s\n' "$before" | grep -qx 'success=1'
printf '%s\n' "$before" | grep -qx 'failure=1'
(
    exec 8<>"$DATA/recovery.lock"
    flock 0 <&8
    rc=0
    reset_history >/dev/null || rc=$?
    [ "$rc" = 2 ]
)
[ "$(retained_log_snapshot)" = "$before" ]
reset_history | grep -qx 'Recovery history reset'
[ ! -e "$DATA/monitor.log.old" ]
after=$(retained_log_snapshot)
printf '%s\n' "$after" | grep -qx 'success=0'
printf '%s\n' "$after" | grep -qx 'failure=0'
printf '%s\n' "$after" | grep -qx 'last='
printf '%s\n' "$after" | grep -q 'Recovery history reset by user'
grep -qx 'INTERVAL=2' "$DATA/config.conf"
log OK 'HDMI output: HDR10 (4s)'
after=$(retained_log_snapshot)
printf '%s\n' "$after" | grep -qx 'success=1'
reset_history >/dev/null
after=$(retained_log_snapshot)
printf '%s\n' "$after" | grep -qx 'success=0'
echo 'PASS reset, active recovery guard, rotated history, preserved config and subsequent logging'
