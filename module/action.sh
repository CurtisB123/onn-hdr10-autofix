#!/system/bin/sh
MODDIR=${0%/*}
. "$MODDIR/common.sh"
umask 077
mkdir -p "$DATA" || exit 1
supported || { echo "Unsupported device or firmware"; exit 1; }
if needs_fix; then recover manual; else echo "No eligible HDR10 fault detected"; fi
if REPORT_FILE=$(save_report); then
    cat "$REPORT_FILE"
    echo "Report saved to $REPORT_FILE"
else
    echo "Unable to save diagnostic report"
    report
fi
