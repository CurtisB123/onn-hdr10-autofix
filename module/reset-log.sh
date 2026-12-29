#!/system/bin/sh
# Explicit, confirmed companion action; only this module's retained logs are affected.
[ "$(id -u)" = 0 ] || { echo "Root access required"; exit 1; }
MODDIR=$(dirname "$0")
. "$MODDIR/common.sh"
supported || { echo "Unsupported device or firmware"; exit 1; }
reset_history
