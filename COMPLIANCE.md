# Licensing and compliance

| Component | Licence | How it enters the build |
|---|---|---|
| This app | GPL-3.0-or-later | this repository |
| FujiNet Go Intv Desktop's core (session, host, FujiNet cartridge) | GPL-3.0-or-later | fetched at a fixed version by `tools/core/stage-core.sh` |
| jzIntv 20200712, © Joe Zbiciak and contributors | GPL-2.0-or-later | its source archive, fetched and checked by the same script |
| Keypad overlay cards | none, see below | the same |
| Which game takes which card, from jzIntvImGui, © jenergy | MIT | the same |
| FujiNet firmware, and its Intellivision CONFIG client | GPL-3.0-or-later | `libfujinet.so` is built by `tools/fujinet/build-fujinet.sh`; CONFIG is part of the desktop's core |
| Mbed TLS | Apache-2.0 or GPL-2.0-or-later | built with the firmware |
| Oboe, AndroidX, Jetpack Compose, Kotlin | Apache-2.0 | Gradle |

The combined work is distributed under **GPL-3.0**. This repository, with the
sources its scripts fetch, is the corresponding source.

## Changes to other people's code

- The desktop core and jzIntv: `tools/core/patches/`, one file for each purpose.
- FujiNet firmware: `tools/fujinet/build-fujinet.sh` and `tools/fujinet/patches/`
  hold every change (a shared library, an entry point the app calls, Android's
  paths, and Mbed TLS).

## The keypad overlay cards

The 203 cards are scans of the original ones, from jzIntvImGui by way of the desktop app.
Their artwork is the copyright of its publishers: Mattel Electronics and its successors,
and the third-party and homebrew publishers. No licence covers them. The maintainer chose
to bundle them, in the APK and in the Play bundle.

## ROMs

The Executive, Graphics and ECS ROMs and the cartridges are copyrighted. None is in the
app or in this repository, and none is fetched. The user imports or opens their own files
on the device, or boots them from a FujiNet host they choose. The one Intellivision
program in the app is FujiNet's own CONFIG client.

jzIntv's sources have the Intellivoice's speech ROM (SP0256-012) in them, and so does the
app.

`tools/release-play.sh` looks for the ROMs and cartridges in every file of a release before
it passes.
