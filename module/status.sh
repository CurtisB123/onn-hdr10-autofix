#!/system/bin/sh
# Read-only snapshot for the companion.
MODDIR=$(dirname "$0")
. "$MODDIR/common.sh"
field() { printf '%s=%s\n' "$1" "$2"; }
safe_read() { read_value "$1" 2>/dev/null; }
field version "$(sed -n 's/^version=//p' "$MODDIR/module.prop")"
field firmware "$(getprop ro.build.version.incremental)"
field device "$(getprop ro.product.device)"
field magisk "$(magisk -v 2>/dev/null)"
if [ -f "$MODDIR/disable" ] || [ -f "$MODDIR/remove" ]; then
    field service Disabled
elif ! supported; then
    field service Unsupported
elif ps -A -o ARGS 2>/dev/null | grep -E '(^|[[:space:]])(sh|/system/bin/sh|busybox sh) /data/adb/modules/onn_hdr10_autofix/service\.sh$' >/dev/null; then
    field service Running
else
    field service "Not detected"
fi
field output "$(safe_read "$H/hdmi_hdr_status")"
field source "$(awk '/^vd1/ {sub(/^[^:]*: /,""); print; exit}' "$V/src_format" 2>/dev/null)"
field link "$(safe_read "$H/attr")"
field policy "$(safe_read "$P/hdr_policy")"
field priority "$(safe_read "$H/hdr_priority_mode")"
field conversion "$(settings get global hdr_conversion_mode 2>/dev/null)"
field support "$(awk '/^[[:space:]]*hdr_support[[:space:]]/ {print $2; exit}' /sys/class/display/vinfo 2>/dev/null)"
if [ -r "$DATA/monitor.log" ] || [ -r "$DATA/monitor.log.old" ]; then
    cat "$DATA/monitor.log.old" "$DATA/monitor.log" 2>/dev/null | awk '
        /\[OK\] HDMI output:/ { ok++; last=$0; sub(/ \[OK\].*/, "", last) }
        /\[WARN\] HDMI output:.*HDR10 not confirmed/ { fail++ }
        END {printf "success=%d\nfailure=%d\nlast=%s\n",ok,fail,last}'
else
    field success ""
    field failure ""
    field last ""
fi
printf '%s\n' '---LOG---'
tail -150 "$DATA/monitor.log" 2>/dev/null
exit 0
