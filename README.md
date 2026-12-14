# Onn HDR10 AutoFix

Automatic HDR10 recovery for the rooted Onn 4K Pro 2026 (Jarvis2), US firmware **15640252**.

On the tested device, Dolby Vision playback can leave the active HDR capability state at zero. Subsequent HDR10 video is output as SDR even though the TV advertises HDR10 support. Reapplying the existing vendor HDR priority (268435456) through SystemControlManager restores native HDR10. This is a workaround, not a firmware fix.

## Status: v1.0.0-beta.4 (development; beta.3 remains published)

Automatic recovery after reboot has been observed on one device. SDR and Dolby Vision transitions passed foreground testing. Beta.2 recovery has been observed with Magisk 30.7 and 31.1, including with the Dolby Vision FEL and lossless passthrough modules installed. Actual FEL composition, standby/wake, long-term reliability and other firmware remain unverified.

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
powershell -ExecutionPolicy Bypass -File .\build.ps1 -Dex .\dex\classes.dex
```

Alternatively supply the previously compiled, device-tested HdrControl DEX with -Dex. The included Java source reproduces the utility used during device testing; a fresh repository build has not been independently device-tested.

## Install

Install the generated ZIP through Magisk Modules > Install from storage, then reboot. Stop any foreground test monitor before installation. Check that flock is available with `adb shell su -c "command -v flock"`.

## Updates

Starting with beta.3, Magisk can check the repository's update.json manifest and offer newer module ZIPs for manual installation. Existing beta.2 users must install beta.3 manually once. Only publish a newer manifest version after its matching release ZIP is uploaded and verified. The beta.3 release asset must be uploaded separately; source publication alone does not create an installable release.

## Beta.4 diagnostics and configuration

Magisk's Action button attempts recovery only if the known fault is present, then prints and saves a report at /data/adb/onn_hdr10_autofix/report.txt. The optional standalone Logs APK displays the latest 150 lines, current HDMI output and source format, with refresh and share controls. It requests root permission through Magisk; its code only runs a fixed read-only command. Root grants themselves are powerful: install only a trusted build. No network permission or automatic report upload is requested. Review reports before sharing.

Optional root-owned /data/adb/onn_hdr10_autofix/config.conf: INTERVAL=2 (1–5 seconds), CONFIRM=2 (2–4 consecutive samples). Reboot to apply. Defaults are unchanged; shorter intervals are experimental.

CI builds the module and optional APK separately. Local Linux build: install Android SDK platform 34 and build-tools 34.0.0, JDK 17 or 21, then run bash scripts/build.sh. Without a private signing key the APK is signed with a temporary test key; uninstall that APK before installing a differently signed build. The module itself does not require the APK. Do not advance update.json until a release asset is uploaded and the build is verified.

## Diagnostics

```powershell
adb shell su -c "tail -f /data/adb/onn_hdr10_autofix/monitor.log"
adb shell su -c "cat /sys/class/amhdmitx/amhdmitx0/hdmi_hdr_status"
```

Successful recovery reports HDR10-GAMMA_ST2084. The vendor setter returned false even when recovery succeeded; verify the actual HDMI output instead.

## Behaviour and limitations

Polls every two seconds; requires two failed checks and confirms the fault again before recovery. Ten-second cooldown, maximum three attempts until roughly 30 seconds of non-fault state. Skips standby and non-passthrough policy. Uses a process lock and rotates logs. No added kernel module, SELinux rules or direct firmware partition writes. The vendor API may persist its existing priority. A brief display interruption is possible.

Disable or remove in Magisk and reboot to stop the service. Logs can be removed manually after uninstall. This is an unofficial beta; back up your device before installing.

No proprietary vendor framework is distributed: the utility uses the framework already installed on the device.
