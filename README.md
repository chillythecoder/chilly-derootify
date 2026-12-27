# CHILLY DERootify

**Meta Quest root removal — without factory resetting the headset.**

An Android app, built to run directly on a rooted Meta Quest 2/3/3S/Pro, that pairs to
the headset's own Wireless Debugging, audits it for components belonging to
[Tiramisu](https://github.com/justbytee/tiramisu) + its bundled SukiSU Nova kernel root,
and removes only the components it has actual evidence for — never a factory reset,
never a blind wildcard delete, never a fabricated "it worked" message.

This app does **not** contain, and will never contain, any anti-cheat bypass, root-hiding,
fingerprint spoofing, or other mechanism to make a still-rooted headset look clean to a
game's security check. Its job is to make the headset *actually* unrooted, and to report
honestly when it can't.

---

## What's real here, and what needs a physical headset to finish

This was authored without access to a physical Meta Quest, so be clear-eyed about what's
been built versus what's been verified on hardware:

- **Real, and grounded in cited sources:** the project structure, Gradle/CI build, the
  Compose UI, the connection/audit/cleanup/verification architecture, the `adb`
  commands used for file/package/module inspection, and the unit tests around the
  decision logic (verdict derivation, cleanup status handling).
- **Grounded but unverified on real hardware:** the exact paths SukiSU Nova's `ksud` and
  manager app use. See [SOURCES.md](SOURCES.md) for exactly which facts come from
  Tiramisu's own README versus the wider KernelSU/SukiSU ecosystem convention, and which
  evidence level each check is tagged with in the app itself (`CONFIRMED` / `LIKELY` /
  `UNCERTAIN`).
- **Known gap, called out rather than hidden:** Tiramisu's own repository
  (https://github.com/justbytee/tiramisu) contains only a README and a logo asset — no
  published source code. There is no public uninstall subcommand, daemon name, or
  config-file format to point at, so this app does not invent one. Where no supported
  removal mechanism could be found, a component is surfaced as "requires manual review"
  rather than given a guessed command (see `RootAuditEngine.kt`).
- **Not yet done:** physical-device testing (see [TESTING.md](TESTING.md) for exactly
  what has unit-test coverage versus what still needs a real headset), app icon/splash
  final polish pass, and wiring a true mock-adb integration-test harness (the current
  tests mock `AdbRepository` directly at the Kotlin level, which is the safe-by-default
  approach the spec asked for, but a protocol-level fake adbd would be a stronger test).

## Build

```
./gradlew assembleDebug
./gradlew assembleRelease
```

GitHub Actions (`.github/workflows/android-build.yml`) builds both automatically on every
push and uploads them as workflow artifacts — download the APK directly from the Actions
run, no local build required. Push a `v*` tag to also attach both APKs to a GitHub Release.

**Gradle wrapper note:** `gradle/wrapper/gradle-wrapper.jar` is not committed, because it's
a binary this repo was authored without network access to vendor. CI installs Gradle 8.9
directly and runs `gradle wrapper` as its first step, so every build after that uses
`./gradlew` normally. To build locally without Android Studio, either run
`gradle wrapper --gradle-version 8.9` once yourself (then use `./gradlew` from then on),
or install Gradle 8.9+ and run `gradle assembleDebug` directly. Opening the project in
Android Studio needs no wrapper at all.

**Release signing:** unsigned/debug-signed by default. To produce a properly signed release
APK in CI, add repository secrets `CHILLY_RELEASE_KEYSTORE_BASE64` (your keystore,
base64-encoded), `CHILLY_RELEASE_KEYSTORE_PASSWORD`, `CHILLY_RELEASE_KEY_ALIAS`, and
`CHILLY_RELEASE_KEY_PASSWORD`. Without them, the workflow still succeeds and falls back to
debug signing so you always get an installable APK.

## Using it

1. Install the APK on the headset (sideload via a file manager or `adb install` once, or
   any app you already use to sideload APKs).
2. On the headset: Settings > System > Developer > enable Wireless debugging > "Pair
   device with pairing code".
3. In CHILLY DERootify: Connection screen, enter the pairing IP/port/code, then the
   connect IP/port (shown on the main Wireless debugging screen, usually a different
   port than pairing).
4. Device Information > Scan Headset, to confirm it's a recognized Tiramisu target and
   build the cleanup inventory.
5. Review the cleanup plan (every item shows why it was flagged and whether removal is
   supported) before running it.
6. If a kernel-module/mount signal remains after cleanup, the app offers a **normal**
   reboot — never a factory reset — and will pick the session back up afterward via a
   notification (apps can't auto-relaunch themselves after boot on modern Android).
7. Verification screen gives one of six honest verdicts — including "verification
   incomplete" when a check genuinely couldn't run, which is never folded into a green
   "you're clean" result.

## No data loss, by construction

The cleanup engine (`CleanupEngine.kt`) only ever runs a command for a component that
`RootAuditEngine.kt` flagged with a specific, cited reason and an explicitly supported
removal path. There is no bulk/wildcard delete anywhere in the codebase, no factory-reset
or userdata-wipe call exists in this app at all, and `/data/adb/modules` contents are
listed for visibility but never bulk-removed, since unrelated modules a user installed on
purpose could live there too.

## GILLA

This app does not touch GILLA's files, data, or anti-cheat in any way, and never will.
After a genuinely clean removal it reports the headset's real root status; whether GILLA
then launches depends on the game's own checks, which are outside this app's scope.
