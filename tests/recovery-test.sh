#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
. module/common.sh
TESTDIR=$(mktemp -d)
trap 'rm -rf "$TESTDIR"' EXIT
MODDIR=$TESTDIR
H=$TESTDIR
V=$TESTDIR
# The mocks advance only when the verifier sleeps, keeping tests deterministic.
sleep() { TICK=$((TICK+1)); }
date() { echo "$TICK"; }
log() { LOG_LEVEL=$1; LOG_MESSAGE=$2; }
read_value() {
    case "$SCENARIO" in
        immediate) echo HDR10-GAMMA_ST2084;;
        delayed) if [ "$TICK" -ge 5 ]; then echo HDR10-GAMMA_ST2084; else echo SDR; fi;;
        transient) if [ "$TICK" = 2 ]; then echo HDR10-GAMMA_ST2084; else echo SDR; fi;;
        *) echo SDR;;
    esac
}
source_is_hdr10() {
    case "$SCENARIO" in
        ended) [ "$TICK" -lt 3 ];;
        *) return 0;;
    esac
}
check() {
    SCENARIO=$1; EXPECT=$2; LEVEL=$3; TICK=0; LOG_LEVEL=; LOG_MESSAGE=; RC=0
    verify_recovery 0 >/dev/null || RC=$?
    [ "$RC" = "$EXPECT" ] && [ "$LOG_LEVEL" = "$LEVEL" ] || {
        echo "FAIL $SCENARIO: rc=$RC log=$LOG_LEVEL $LOG_MESSAGE"; exit 1;
    }
    echo "PASS $SCENARIO ($TICK seconds)"
}
check immediate 0 OK
check delayed 0 OK
check transient 1 WARN
check persistent 1 WARN
check ended 2 INFO
touch "$MODDIR/disable"
check disabled 2 INFO
