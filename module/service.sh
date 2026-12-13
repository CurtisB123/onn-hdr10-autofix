#!/system/bin/sh
MODDIR=${0%/*}
[ "$(getprop ro.build.version.incremental)" = 15640252 ] || exit 0
while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 3; done
sleep 10
[ -f "$MODDIR/disable" ] && exit 0
DATA=/data/adb/onn_hdr10_autofix
umask 077
mkdir -p "$DATA" || exit 1
command -v flock >/dev/null 2>&1 || exit 1
exec 9>"$DATA/monitor.lock"
flock -n 9 || exit 0
LOG=$DATA/monitor.log
P=/sys/module/aml_media/parameters
H=/sys/class/amhdmitx/amhdmitx0
V=/sys/class/amdolby_vision
read_value() { tr -d ' \r\n\t' < "$1"; }
log() {
    if [ -f "$LOG" ] && [ "$(wc -c < "$LOG")" -gt 131072 ]; then mv -f "$LOG" "$LOG.old"; fi
    printf '%s %s\n' "$(date)" "$*" >> "$LOG"
}
needs_fix() {
    MODE=$(read_value /sys/class/display/mode) || return 1
    case "$MODE" in ''|dummy*|null) return 1;; esac
    [ "$(read_value "$H/hdmi_hdr_status")" = SDR ] || return 1
    [ "$(read_value "$H/hdr_priority_mode")" = 268435456 ] || return 1
    [ "$(read_value "$P/hdr_policy")" = 1 ] || return 1
    [ "$(settings get global hdr_conversion_mode)" = 1 ] || return 1
    SOURCE=$(tr -d '\r' < "$V/src_format") || return 1
    case "$SOURCE" in *': HDR10 FORMAT_SDR'*|*': HDR10 FORMAT_INVALID'*) ;; *) return 1;; esac
    SUPPORT=$(tr -d '\r' < /sys/class/display/vinfo | awk '/^[[:space:]]*hdr_support[[:space:]]/ {print $2; exit}')
    [ "$SUPPORT" = 0 ]
}
FAILURES=0
ATTEMPTS=0
HEALTHY=0
log 'AutoFix beta started'
while [ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ]; do
    if needs_fix; then
        HEALTHY=0
        FAILURES=$((FAILURES+1))
        if [ "$FAILURES" -ge 2 ] && [ "$ATTEMPTS" -lt 3 ] && needs_fix; then
            ATTEMPTS=$((ATTEMPTS+1))
            log "Recovery attempt $ATTEMPTS"
            RESULT=$(CLASSPATH="$MODDIR/hdrcontrol.dex:/vendor/framework/droidlogic.software.core.jar" app_process / HdrControl priority 268435456 2>&1)
            log "$RESULT"
            sleep 2
            log "HDMI output: $(read_value "$H/hdmi_hdr_status")"
            FAILURES=0
            sleep 10
        fi
    else
        FAILURES=0
        HEALTHY=$((HEALTHY+1))
        if [ "$HEALTHY" -ge 15 ]; then ATTEMPTS=0; HEALTHY=15; fi
    fi
    sleep 2
done
log 'AutoFix stopped'
