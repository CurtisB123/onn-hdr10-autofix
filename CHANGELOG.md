# Changelog

## 1.0.0-beta.4 (development)

- Magisk Action button for guarded manual recovery and diagnostic report.
- Shared recovery lock, structured logs and timing.
- Configurable poll interval and confirmation count; default unchanged.
- Device and firmware checks, short-circuit polling, elapsed-time retry reset.
- Optional read-only Android TV log viewer and CI build.
- Not yet device-tested.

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
