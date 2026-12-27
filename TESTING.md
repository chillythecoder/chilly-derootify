# Testing status

## Covered by unit tests (run in CI, no device needed)

- `VerificationVerdictTest`: all six verdict outcomes, including the critical rule that
  one incomplete check always wins over an otherwise-clean result (never
  `UNROOTED_VERIFIED` when something couldn't be checked).
- `CleanupEngineTest`, against a mocked `AdbRepository`:
  - a component requiring reboot is never executed, only flagged
  - exit code 0 is re-verified by presence-check before being marked `REMOVED`
  - exit code 0 + component still present is marked failed, not success
  - a non-zero exit code is never treated as success
  - a manual-review-only component is skipped rather than given an invented command

## Requires a physical Meta Quest to verify

- The exact `getprop`/`uname`/`/proc/modules`/`/proc/mounts` output format on real
  Quest 2/3/3S/Pro firmware (parsing assumptions here are based on standard Android/Linux
  conventions, not a real capture).
- Whether `pm uninstall com.sukisu.nova` succeeds over a plain (non-root) adb shell on
  these specific OS builds, or needs an extra permission.
- The actual wireless-debugging pairing/connect port behavior and mDNS reachability on
  Quest's Wi-Fi stack (some routers block the multicast mDNS relies on; the app's
  IP-address fallback path is the one that would need confirming in that case).
- Whether a bare `reboot` shell command is honored from an unprivileged adb shell on
  stock Quest OS builds, or requires the root grant that cleanup may have just removed
  (if so, the reboot step needs to run before, not after, root is pulled — flagged here
  rather than silently assumed to work).
- Real-world timing/behavior of the post-reboot notification given Quest's app-launch and
  background restrictions, which can differ from phone OEM skins.

## Explicitly not tested against a real headset in this delivery

Per the spec's own instruction, no destructive cleanup command has been run against real
hardware here — there is none available. Every cleanup path has only been exercised
against the mocked `AdbRepository` in `CleanupEngineTest`.
