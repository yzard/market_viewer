# Deployment stopped before installation

ADB reported no connected devices (`adb -s RFGL80ME0WA devices -l` returned only `List of devices attached`). Required device RFGL80ME0WA was missing, triggering the step 1 stop condition. No workaround was attempted.

The existing deployment folder was used as authorized by RESUME_NOTE.md. SCP and the read-only SSH source check both completed successfully (exit status 0).

| Artifact | Size (bytes) | SHA-256 |
| --- | ---: | --- |
| Arch source APK | 13,137,494 | `79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890` |
| Mac copy APK | 13,137,494 | `79b6f4fbf8e9d69837d75fdf7f356e95b3b05f716f3d8c0d0a21eaa70a77e890` |
| Installed base APK | Not collected; stopped before device access | Not collected |

Both checked artifacts match the expected size and hash. Arch HEAD: `0be19f5 Add round 8l news-sheet verification evidence`.

Installation was not attempted. Install start/end times, installed versions before/after, and phone state before/after are unavailable because execution stopped at step 1. The ET stop timestamp is recorded in `stopped_at.txt`. Evidence is saved in `arch_source.txt`, `mac_copy.txt`, and `devices.txt`.

No UI input was sent. No app was launched, no phone settings or app data were changed, and no screenshots or UI dumps were taken. The Arch repository was not modified. No testing, publishing, pushing, or messaging was performed.
