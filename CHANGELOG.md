# Changelog

## 1.0.0 — 2026-12-29

First stable release of onn 4K Pro v2 - HDR10 AutoFix (versionCode 10013).

- Automatically detects the known HDR10-to-SDR transition failure and restores native HDR10 using the existing vendor priority. Requires Match Content Dynamic Range.
- Confirms actual HDMI HDR10 output before recording a successful recovery; bounded retries and cooldown protect against repeated interruptions.
- Bundled, signed Android TV companion automatically installs or updates after reboot, with remote-friendly navigation, Magisk root authorization, status, recovery counters, HDMI link details and last successful recovery.
- Guarded manual recovery, resettable recovery history, unique UTC timestamped diagnostic exports and user-initiated sharing.
- Fix Android shell log locking and add regression tests. RC5 device testing confirmed recovery in five seconds, log reset, readable logs and one success with zero failures.
- Same module ID, companion package, signing key and Magisk update URL; upgrades from previous beta and RC builds.
- Validated on jarvis2 US firmware 15640252 with Magisk 30.7. Other firmware and all third-party module combinations are not guaranteed.

## 1.0.0-rc.5

- Fix Android shell file descriptor inheritance for log snapshots, log writes, reset, manual recovery and monitor locking. Retain advisory locking by explicitly passing the open descriptor on standard input.
- Add a regression test simulating an external command that closes higher file descriptors.
- Preserve existing logs, saved reports, timestamped exports, and HDR recovery detection and verification.

## 1.0.0-rc.4 (device export validation pending)

- Save separate UTC-timestamped Magisk diagnostic reports rather than overwriting report.txt; handle same-second collisions.
- Add explicit Save log to Downloads/HDR10 AutoFix with a fresh timestamped snapshot, and a dated subject for text sharing.
- Display HDMI link format and match-range status on the overview.
- Saved exports are retained when resetting recovery history. Recovery logic, verification, signing and update channel are unchanged.

## 1.0.0-rc.3 (device validation pending)

- Add TV-friendly spacing beneath the Recovery log tabs and a D-pad accessible Reset log action with confirmation.
- Reset current and rotated recovery history and counters without changing HDR settings or interrupting active recovery; serialize log reads, writes and resets.
- RC2 verified on jarvis2 firmware 15640252 with one automatic HDMI HDR10 recovery confirmed in four seconds and no new failures.
- No changes to HDR detection, recovery command, verification window, signing or public update channel.

## 1.0.0-rc.2

- Verify HDMI HDR10 over a bounded 12-second window after recovery, requiring two consecutive HDR10 output samples with an HDR10 source.
- Do not record playback ending or changing during verification as a failed recovery.
- Refresh the companion when returning from playback, and show the newest log entries when opening Recovery log.
- Keep the same guarded recovery command, module ID, signing key and public update channel.

## 1.0.0-rc.1 (device validation pending)

- Rebuilt companion around Overview and Recovery log pages with high-contrast D-pad focus and readable TV typography.
- Show input source, actual HDMI output, monitor status, retained recovery totals and last success.
- Preserve first-launch Magisk authorization, optional live refresh and user-initiated sharing.
- Add confirmed manual recovery through the existing guarded Magisk action; no changes to automatic recovery logic.
- Add read-only snapshot and parser tests. Same module ID, package ID and permanent signing key.
- Test alongside current Dolby Vision FEL and Nuvio Arc add-on before promoting to stable.

## 1.0.0-beta.7

- Rename module to onn 4K Pro v2 - HDR10 AutoFix without changing module ID.
- Request Magisk root access on launch; show authorization status and retry control.
- Distinguish missing root from unavailable module logs.
- Add bounded diagnostics request timeout and output handling.
- Improve TV D-pad navigation, focus indicators, text size and log scrolling.
- Preserve existing signing, bundled APK installation and HDR recovery logic.
- Device validation pending.

## 1.0.0-beta.6

- Refine onn branding and reduce launcher wordmark size by 20%.

- Fix companion startup crash caused by missing MainActivity$1 in the APK.
- Include every compiled application class in D8 input and verify DEX class definitions before packaging.
- Clean staging directories before builds.
- Keep module ID, signing key, automatic app installation and HDR recovery logic unchanged.
- Device startup verification pending.

## 1.0.0-beta.5

- Rename Magisk module to onn 4K Pro - HDR10 AutoFix; retain module ID.
- Bundle HDR10 AutoFix companion APK and install/update after boot.
- Text-only launcher icon and TV banner.
- Explicit root and log-readability checks, optional live refresh and recovery count.
- Preserve existing APK on installation failure; no automatic root grants.
- Require permanent APK signing for public release; beta.4 test APK may require one manual uninstall.
- HDR recovery detection and logic unchanged.
- Automatic bundled APK installation confirmed; companion startup crash addressed in beta.6.

## 1.0.0-beta.4

- Magisk Action button for guarded manual recovery and diagnostic report.
- Shared recovery lock, structured logs and timing.
- Configurable poll interval and confirmation count; default unchanged.
- Device and firmware checks, short-circuit polling, elapsed-time retry reset.
- Optional read-only Android TV log viewer and CI build.
- In-app module update and standalone log viewer installation confirmed on one device; HDR recovery regression testing remains outstanding.

## 1.0.0-beta.3

- Add Magisk in-app update discovery using a GitHub-hosted manifest.
- No changes to HDR recovery logic.
- Beta.2 recovery verified with Magisk 30.7 and 31.1 on firmware 15640252, including one successful recovery with DV FEL and lossless passthrough modules installed.

## 1.0.0-beta.2

- Detect HDR10 FORMAT_INVALID in addition to HDR10 FORMAT_SDR.
- Automatic startup and recovery after reboot observed on US firmware 15640252.

## 1.0.0-beta.1

- Initial Magisk packaging of the foreground recovery monitor.
- Boot checks, process lock, cooldown, retry limit and log rotation.
