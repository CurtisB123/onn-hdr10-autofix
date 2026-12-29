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
# Serialize log rotation, writes, snapshots and explicit history resets.
# Android mksh can close high descriptors when exec launches an external command.
# Duplicate the already-open lock descriptor onto stdin for flock; the parent
# retains the same open file description and holds the lock until it exits.
log() (
    exec 7<>"$DATA/log.lock" || exit 1
    flock 0 <&7 || exit 1
    LOG=$DATA/monitor.log
    if [ -f "$LOG" ] && [ "$(wc -c < "$LOG")" -gt 131072 ]; then mv -f "$LOG" "$LOG.old" || exit 1; fi
    printf '%s [%s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S %z')" "$1" "$2" >> "$LOG"
)
reset_history() (
    umask 077
    [ -d "$DATA" ] || { echo "No log directory to reset"; exit 1; }
    # Match the recovery -> log lock order; never interrupt a recovery.
    exec 8<>"$DATA/recovery.lock" || { echo "Cannot open recovery lock"; exit 1; }
    flock -n 0 <&8 || { echo "Recovery in progress. Try again shortly."; exit 2; }
    exec 7<>"$DATA/log.lock" || { echo "Cannot open log lock"; exit 1; }
    flock 0 <&7 || { echo "Cannot lock logs"; exit 1; }
    rm -f "$DATA/monitor.log.old" &&
        printf '%s [INFO] Recovery history reset by user\n' "$(date '+%Y-%m-%d %H:%M:%S %z')" > "$DATA/monitor.log" ||
        { echo "Unable to reset log history"; exit 1; }
    echo "Recovery history reset"
)
retained_log_snapshot() (
    if [ -d "$DATA" ]; then
        exec 7<>"$DATA/log.lock" || exit 1
        flock 0 <&7 || exit 1
    fi
    if [ -r "$DATA/monitor.log" ] || [ -r "$DATA/monitor.log.old" ]; then
        cat "$DATA/monitor.log.old" "$DATA/monitor.log" 2>/dev/null | awk '
            /\[OK\] HDMI output:/ { ok++; last=$0; sub(/ \[OK\].*/, "", last) }
            /\[WARN\] HDMI output:.*HDR10 not confirmed/ { fail++ }
            END {printf "success=%d\nfailure=%d\nlast=%s\n",ok,fail,last}'
    else
        printf 'success=\nfailure=\nlast=\n'
    fi
    printf '%s\n' '---LOG---'
    tail -150 "$DATA/monitor.log" 2>/dev/null || :
)
# Check the decoded source independently from the actual HDMI output.
source_is_hdr10() {
    awk '/^vd1[^:]*: HDR10([[:space:]]|$)/ { found=1 } END {exit !found}' "$V/src_format" 2>/dev/null
}
# HDMI renegotiation is asynchronous. Confirm two consecutive HDR10 samples
# within a bounded window; a stopped/changed video is not a failed recovery.
verify_recovery() {
    VERIFY_START=$1
    SAMPLES=0
    MATCHES=0
    while [ "$SAMPLES" -le 12 ]; do
        [ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ] || {
            log INFO "Recovery verification cancelled: module disabled"
            echo "Recovery verification cancelled"; return 2
        }
        OUTPUT=$(read_value "$H/hdmi_hdr_status" 2>/dev/null)
        if source_is_hdr10; then
            case "$OUTPUT" in HDR10*) MATCHES=$((MATCHES+1));; *) MATCHES=0;; esac
        else
            MATCHES=0
        fi
        if [ "$MATCHES" -ge 2 ]; then
            ELAPSED=$(($(date +%s)-VERIFY_START))
            log OK "HDMI output: $OUTPUT (${ELAPSED}s)"
            echo "HDR10 restored (${ELAPSED}s)"; return 0
        fi
        [ "$SAMPLES" = 12 ] && break
        SAMPLES=$((SAMPLES+1))
        sleep 1
    done
    ELAPSED=$(($(date +%s)-VERIFY_START))
    if ! source_is_hdr10; then
        log INFO "Recovery verification cancelled: HDR10 source ended or changed (${ELAPSED}s)"
        echo "HDR10 source ended or changed"; return 2
    fi
    log WARN "HDMI output: ${OUTPUT:-unavailable} (${ELAPSED}s); HDR10 not confirmed"
    echo "HDR10 not confirmed: ${OUTPUT:-unavailable}"; return 1
}
recover() (
    exec 8<>"$DATA/recovery.lock"
    flock -n 0 <&8 || { echo "Recovery already running"; exit 2; }
    [ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ] && supported && needs_fix || { echo "No eligible HDR10 fault"; exit 2; }
    START=$(date +%s)
    log WARN "HDR10 source / SDR output / HDR support 0; recovery ${1:-manual}"
    RESULT=$(CLASSPATH="$MODDIR/hdrcontrol.dex:/vendor/framework/droidlogic.software.core.jar" app_process / HdrControl priority 268435456 2>&1)
    log INFO "$RESULT"
    verify_recovery "$START"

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
    tail -100 "$DATA/monitor.log" 2>/dev/null || :
}

# Explicit reports are retained independently of the rotating monitor history.
save_report() (
    umask 077
    DIR="$DATA/reports"
    mkdir -p "$DIR" || exit 1
    STAMP=$(date -u '+%Y-%m-%d_%H-%M-%S') || exit 1
    N=0
    while [ "$N" -lt 100 ]; do
        SUFFIX=
        [ "$N" = 0 ] || SUFFIX="_$N"
        FILE="$DIR/HDR10-AutoFix_${STAMP}_UTC${SUFFIX}.txt"
        # Reserve atomically; never overwrite a previous report.
        if (set -C; : > "$FILE") 2>/dev/null; then
            if report > "$FILE"; then
                printf '%s\n' "$FILE"
                exit 0
            fi
            rm -f "$FILE"
            exit 1
        fi
        N=$((N+1))
    done
    exit 1
)
