# Sources and evidence levels

Every check in `RootAuditEngine.kt` and `VerificationEngine.kt` is tagged with how
confident we are that it's actually Tiramisu/SukiSU Nova's doing, not a guess dressed up
as one. This file is the citation list behind those tags.

## Confirmed directly from Tiramisu's own README

Tiramisu's repository (https://github.com/justbytee/tiramisu) contains only `README.md`
and `assets/` — no source code. Its README (and an identical mirror at
https://github.com/ggman9191/tiramisu) states, in its own words:

- The exploit/bootstrap binary is pushed to and run from `/data/local/tmp/tiramisu`
  (`push to /data/local/tmp/tiramisu, chmod 755, and run`).
- It does not write to `boot.img`, `vbmeta`, or any bootloader partition.
- It late-loads a **SukiSU Nova** LKM (a KernelSU fork) into the running kernel using
  `ksud`.
- `ksud` installs a conventional `su` entry at **`/system/bin/su`**.
- Supported targets are exactly four codenames with specific kernel releases:
  `eureka` (Quest 3), `panther` (Quest 3S), `hollywood` (Quest 2), `seacliff` (Quest Pro).
  Unrecognized firmware builds are explicitly refused rather than guessed at.
- Its Android companion app's build process fetches a `frida-inject` binary matching a
  bundled `frida-server` as part of building the exploit payload.

These are marked `EvidenceLevel.CONFIRMED` in the app.

## Likely, based on the wider public KernelSU/SukiSU ecosystem convention

Not stated in Tiramisu's own two-file repository, but standard across public
KernelSU-family manager/module-loader projects and community release notes for kernels
built against SukiSU Nova:

- `ksud` itself typically lives at `/data/adb/ksud`.
- Modules are stored under `/data/adb/modules/`.
- The SukiSU Nova manager app commonly uses the package name `com.sukisu.nova`.
- KPM (kernel patch module) files, when present, live under `/data/adb/kpm`.

These are marked `EvidenceLevel.LIKELY`. The app checks for them because real installs
overwhelmingly follow this convention, but a match is not treated as Tiramisu-specific
proof, and the UI shows the distinction rather than collapsing it into "confirmed."

## Explicitly NOT invented

- No Tiramisu-specific daemon name, service name, or config file format — none is
  documented anywhere we could find, and the app does not guess one.
- No documented safe live-`rmmod`/unload command for the specific SukiSU Nova build
  Tiramisu ships — so the kernel module is handled via "flag for normal reboot," not a
  blind unload attempt that could hang the headset.
- No claim that deleting the manager APK or `/system/bin/su` alone proves the kernel
  module is gone — `VerificationEngine.kt` checks `/proc/modules` independently of every
  file/package check.

## Research dead ends worth recording

A broader search for "justbytee tiramisu SukiSU Nova" surfaces mostly unrelated results
(Meta's unrelated "Tiramisu" VR display-prototype codename, other independent Quest root
projects like QuestStack/IonStack/Cheese targeting different CVEs). None of those are
Tiramisu and none of their specifics were used here.
