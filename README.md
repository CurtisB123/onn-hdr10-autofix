# onn 4K Pro v2 - HDR10 AutoFix

Automatic HDR10 recovery for the rooted Onn 4K Pro 2026 (Jarvis2), US firmware **15640252**.

On the tested device, Dolby Vision playback can leave the active HDR capability state at zero. Subsequent HDR10 video is output as SDR even though the TV advertises HDR10 support. Reapplying the existing vendor HDR priority (268435456) through SystemControlManager restores native HDR10. This is a workaround, not a firmware fix.

## Status: v1.0.0 (stable)

Validated on one rooted jarvis2 device running firmware 15640252 and Magisk 30.7. RC5 confirmed automatic HDR10 recovery in five seconds, working log reset, recovery history and dashboard counters. RC2 also confirmed recovery in four seconds. Earlier beta testing included Magisk 31.1 and the Dolby Vision FEL and lossless passthrough modules. This does not establish compatibility with every version of third-party modules, actual FEL composition, every standby/wake sequence, or other firmware.

## Requirements

- Rooted Onn 4K Pro 2026 with Magisk, US firmware 15640252.
- Match Content Dynamic Range enabled (Android HDR passthrough mode 1).
- Original vendor priority 268435456.
- Android flock utility.
- Windows PowerShell, JDK and Android D8 compiler for source builds.

## Build

Compile the included Java source using the JDK and D8 (tested toolchain: Java 21, D8 8.3.37). Example PowerShell, from the repository root, with java and javac on PATH and r8.jar in the current directory:

```powershell
New-Item -ItemType Directory -Force classes,dex | Out-Null
javac --release 8 -d classes src/HdrControl.java
java -cp r8.jar com.android.tools.r8.D8 --min-api 34 --output dex classes/HdrControl.class
powershell -ExecutionPolicy Bypass -File .\build.ps1 -Dex .\dex\classes.dex -Apk .\companion.apk
```

Alternatively supply the previously compiled, device-tested HdrControl DEX with -Dex. The included Java source reproduces the utility used during device testing; the release-candidate repository build has been tested on the target device.

## Install

Install the generated ZIP through Magisk Modules > Install from storage, then reboot. Stop any foreground test monitor before installation. Check that flock is available with `adb shell su -c "command -v flock"`.

## Updates

Magisk checks the repository's update.json manifest and offers newer module ZIPs for user-initiated installation. Stable v1.0.0 (versionCode 10013) supersedes all beta and release-candidate builds. Existing beta.2 users must install beta.3 manually once. Only publish a newer manifest version after its matching release ZIP is uploaded and verified. Public releases require permanent signing and a successful build. Beta.5 automatic companion installation was confirmed on one device, but the APK omitted an inner class. Beta.6 includes all compiled app classes and validates their DEX definitions.

## Companion dashboard and configuration

Magisk's Action button attempts recovery only if the known fault is present, then prints and saves a unique UTC-timestamped report under /data/adb/onn_hdr10_autofix/reports/. Existing report.txt files are left untouched. The bundled companion APK provides a TV remote-friendly Overview and Recovery log. Overview shows detected source, actual HDMI output, monitor state, success/failure counts from retained structured logs, last successful recovery and version. The log page scrolls through the latest 150 lines. Use Left/Right on the top navigation to switch pages, Down to access actions or scroll logs, and Back to return. Refresh is manual by default; optional five-second live refresh stops when the app leaves the foreground. Share diagnostics uses Android's share sheet without automatic uploads. Save log exports a fresh, uniquely timestamped text snapshot to Downloads/HDR10 AutoFix on Android 10 or newer. Reset log clears only retained monitor history and counters, not saved reports. Attempt recovery requires confirmation and invokes the same guarded Magisk Action (no repair if the known fault is absent). Root is requested through Magisk; if denied, grant the app permission in Magisk > Superuser. The status snapshot does not change HDR settings. Root grants themselves are powerful: install only a trusted build. Review reports before sharing.

Optional root-owned /data/adb/onn_hdr10_autofix/config.conf: INTERVAL=2 (1–5 seconds), CONFIRM=2 (2–4 consecutive samples). Reboot to apply. Defaults are unchanged; shorter intervals are experimental.

CI bundles the companion APK inside the module ZIP and also produces a standalone APK. After boot the module attempts to install or upgrade the companion for user 0, independently of HDR recovery. It does not remove an existing app on signing conflict or grant root automatically. For beta.4 test-signed APKs, manually uninstall the old app once and reboot; approve the new app's Magisk root prompt. Disabling or removing the module does not uninstall the companion; remove it through Android settings if desired. Local Linux builds require Android SDK platform 34 and build-tools 34.0.0, JDK 17 or 21, and bash scripts/build.sh. Public releases require a persistent private signing key stored in GitHub Actions secrets APK_KEYSTORE_BASE64, APK_KEY_ALIAS and APK_KEY_PASSWORD, and repository variable COMPANION_RELEASE_SIGNING_READY=true. Never commit the private key. Unsigned-development builds use temporary test keys and cannot be published by the release job. Review and test the bundled install before promoting.

## Diagnostics

```powershell
adb shell su -c "tail -f /data/adb/onn_hdr10_autofix/monitor.log"
adb shell su -c "cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status"
```

Successful recovery reports HDR10-GAMMA_ST2084. The vendor setter returned false even when recovery succeeded; verify the actual HDMI output instead.

## Behaviour and limitations

Polls every two seconds; requires two failed checks and confirms the fault again before recovery. Ten-second cooldown, maximum three attempts until roughly 30 seconds of non-fault state. Skips standby and non-passthrough policy. Uses a process lock and rotates logs. No added kernel module, SELinux rules or direct firmware partition writes. The vendor API may persist its existing priority. A brief display interruption is possible.

Disable or remove in Magisk and reboot to stop the service. Logs can be removed manually after uninstall. This is an unofficial project; back up your device before installing. Stable release validation covers the reported HDR10 fault on the tested firmware only.

No proprietary vendor framework is distributed: the utility uses the framework already installed on the device.
