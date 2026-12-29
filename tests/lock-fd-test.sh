#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
TESTDIR=$(mktemp -d)
trap 'rm -rf "$TESTDIR"' EXIT
export REAL_FLOCK="$(command -v flock)"
# Simulate an external command launched by a shell that closes high FDs.
cat > "$TESTDIR/flock" <<'WRAPPER'
#!/bin/sh
exec 3>&- 4>&- 5>&- 6>&- 7>&- 8>&- 9>&-
exec "$REAL_FLOCK" "$@"
WRAPPER
chmod 755 "$TESTDIR/flock"
PATH="$TESTDIR:$PATH" sh tests/log-reset-test.sh
# Confirm the long-lived monitor lock stays held after the flock child exits.
(
    export PATH="$TESTDIR:$PATH"
    exec 9<>"$TESTDIR/monitor.lock"
    flock -n 0 <&9
    (
        exec 8<>"$TESTDIR/monitor.lock"
        if flock -n 0 <&8; then echo 'Monitor lock was lost'; exit 1; fi
    )
)
echo 'PASS log and monitor locking with high descriptors closed by external command'
