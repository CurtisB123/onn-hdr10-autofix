#!/system/bin/sh
# Run as root after Android boot completes; never remove an existing APK on failure.
MODDIR=${0%/*}
. "$MODDIR/common.sh"
PKG=org.onn.hdr10autofix
APK="$MODDIR/companion.apk"
[ -s "$APK" ] || exit 0
[ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ] || exit 0
supported || exit 0
CODE=$(sed -n 's/^versionCode=//p' "$MODDIR/module.prop")
case "$CODE" in ''|*[!0-9]*) exit 1;; esac
INSTALLED=$(dumpsys package "$PKG" | sed -n 's/^[[:space:]]*versionCode=\([0-9]*\).*/\1/p' | head -1)
case "$INSTALLED" in ''|*[!0-9]*) INSTALLED=0;; esac
if [ "$INSTALLED" -ge "$CODE" ]; then exit 0; fi
# Use stdin so Package Manager need not access /data/adb directly.
SIZE=$(wc -c < "$APK")
RESULT=$(pm install -r --user 0 -S "$SIZE" < "$APK" 2>&1)
RC=$?
if [ "$RC" = 0 ] && [ "$RESULT" = Success ]; then
    log OK "Companion app installed: versionCode=$CODE"
else
    log WARN "Companion installation failed: $RESULT; existing app retained. If beta.4 was test-signed, uninstall it manually once and reboot."
fi
