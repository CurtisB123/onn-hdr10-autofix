[ "$(getprop ro.product.device)" = jarvis2 ] || abort "Unsupported device"
[ "$(getprop ro.build.version.incremental)" = 15640252 ] || abort "Unsupported firmware"
[ -s "$MODPATH/hdrcontrol.dex" ] || abort "Missing HDR utility"
set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/hdrcontrol.dex" 0 0 0444
