#!/system/bin/sh
MODDIR=${0%/*}
. "$MODDIR/common.sh"
umask 077
mkdir -p "$DATA" || exit 1
supported || { echo "Unsupported device or firmware"; exit 1; }
if needs_fix; then recover manual; else echo "No eligible HDR10 fault detected"; fi
report
report > "$DATA/report.txt"
echo "Report saved to $DATA/report.txt"
