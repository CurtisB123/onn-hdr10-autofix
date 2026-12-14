#!/system/bin/sh
DATA=/data/adb/onn_hdr10_autofix
P=/sys/module/aml_media/parameters
H=/sys/class/amhdmitx/amhdmitx0
V=/sys/class/amdolby_vision
read_value() { tr -d ' \r\n\t' < "$1"; }
supported() {
    [ "$(getprop ro.product.device)" = jarvis2 ] &&
    [ "$(getprop ro.build.version.incremental)" = 15640252 ]
}
needs_fix() {
    MODE=$(read_value /sys/class/display/mode) || return 1
    case "$MODE" in ''|dummy*|null) return 1;; esac
    [ "$(read_value "$H/hdmi_hdr_status")" = SDR ] || return 1
    SOURCE=$(tr -d '\r' < "$V/src_format") || return 1
    case "$SOURCE" in *': HDR10 FORMAT_SDR'*|*': HDR10 FORMAT_INVALID'*) ;; *) return 1;; esac
    [ "$(read_value "$H/hdr_priority_mode")" = 268435456 ] || return 1
    [ "$(read_value "$P/hdr_policy")" = 1 ] || return 1
    SUPPORT=$(tr -d '\r' < /sys/class/display/vinfo | awk '/^[[:space:]]*hdr_support[[:space:]]/ {print $2; exit}')
    [ "$SUPPORT" = 0 ] || return 1
    [ "$(settings get global hdr_conversion_mode)" = 1 ]
}
log() {
    LOG=$DATA/monitor.log
    if [ -f "$LOG" ] && [ "$(wc -c < "$LOG")" -gt 131072 ]; then mv -f "$LOG" "$LOG.old"; fi
    printf '%s [%s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S %z')" "$1" "$2" >> "$LOG"
}
recover() (
    exec 8>"$DATA/recovery.lock"
    flock -n 8 || { echo "Recovery already running"; exit 2; }
    [ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ] && supported && needs_fix || { echo "No eligible HDR10 fault"; exit 2; }
    START=$(date +%s)
    log WARN "HDR10 source / SDR output / HDR support 0; recovery ${1:-manual}"
    RESULT=$(CLASSPATH="$MODDIR/hdrcontrol.dex:/vendor/framework/droidlogic.software.core.jar" app_process / HdrControl priority 268435456 2>&1)
    log INFO "$RESULT"
    sleep 2
    OUTPUT=$(read_value "$H/hdmi_hdr_status")
    ELAPSED=$(($(date +%s)-START))
    case "$OUTPUT" in HDR10*) log OK "HDMI output: $OUTPUT (${ELAPSED}s)"; echo "HDR10 restored (${ELAPSED}s)"; exit 0;; esac
    log WARN "HDMI output: $OUTPUT (${ELAPSED}s); HDR10 not confirmed"
    echo "HDR10 not confirmed: $OUTPUT"; exit 1
)
report() {
    echo "Onn HDR10 AutoFix diagnostic report"
    grep '^version=' "$MODDIR/module.prop"
    echo "Device: $(getprop ro.product.device)"
    echo "Firmware: $(getprop ro.build.version.incremental)"
    echo "Magisk: $(magisk -v 2>/dev/null)"
    echo "Display: $(read_value /sys/class/display/mode)"
    echo "Output: $(read_value "$H/hdmi_hdr_status")"
    echo "Priority: $(read_value "$H/hdr_priority_mode")"
    echo "Policy: $(read_value "$P/hdr_policy")"
    echo "Conversion: $(settings get global hdr_conversion_mode)"
    cat "$V/src_format"
    tr -d '\r' < /sys/class/display/vinfo | grep 'hdr_support'
    echo "--- Recent logs ---"
    tail -100 "$DATA/monitor.log" 2>/dev/null
}
