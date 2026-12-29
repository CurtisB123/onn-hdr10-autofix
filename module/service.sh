#!/system/bin/sh
MODDIR=${0%/*}
. "$MODDIR/common.sh"
umask 077
mkdir -p "$DATA" || exit 1
supported || { log ERROR "Unsupported device or firmware"; exit 0; }
while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 3; done
sleep 10
[ -f "$MODDIR/disable" ] && exit 0
command -v flock >/dev/null 2>&1 || { log ERROR "flock missing"; exit 1; }
exec 9<>"$DATA/monitor.lock"
flock -n 0 <&9 || exit 0
INTERVAL=2
CONFIRM=2
# Parse only allowlisted values; never source user configuration.
if [ -f "$DATA/config.conf" ]; then
    while IFS='=' read -r key value; do
        case "$key=$value" in
            INTERVAL=1|INTERVAL=2|INTERVAL=3|INTERVAL=4|INTERVAL=5) INTERVAL=$value;;
            CONFIRM=2|CONFIRM=3|CONFIRM=4) CONFIRM=$value;;
        esac
    done < "$DATA/config.conf"
fi
sh "$MODDIR/install-companion.sh" 9>&- &
FAILURES=0
ATTEMPTS=0
HEALTHY_SINCE=0
log INFO "AutoFix $(grep '^version=' "$MODDIR/module.prop") started; firmware=$(getprop ro.build.version.incremental) Magisk=$(magisk -v) interval=$INTERVAL confirm=$CONFIRM"
while [ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ]; do
    if needs_fix; then
        HEALTHY_SINCE=0
        FAILURES=$((FAILURES+1))
        if [ "$FAILURES" -ge "$CONFIRM" ] && [ "$ATTEMPTS" -lt 3 ]; then
            ATTEMPTS=$((ATTEMPTS+1))
            recover "$ATTEMPTS/3"
            RC=$?
            [ "$RC" = 2 ] && ATTEMPTS=$((ATTEMPTS-1))
            FAILURES=0
            [ "$ATTEMPTS" = 3 ] && log WARN "Retry limit reached; waiting for healthy state"
            sleep 10
        fi
    else
        FAILURES=0
        NOW=$(date +%s)
        [ "$HEALTHY_SINCE" = 0 ] && HEALTHY_SINCE=$NOW
        if [ $((NOW-HEALTHY_SINCE)) -ge 30 ]; then
            ATTEMPTS=0
        fi
    fi
    sleep "$INTERVAL"
done
log INFO "AutoFix stopped"
