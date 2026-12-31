# FujiNet Go Intv

A Mattel Intellivision with a [FujiNet](https://fujinet.online/) cartridge in its slot,
for Android phones, tablets and TVs. Boot into FujiNet's CONFIG, browse a network host,
boot a game over the network and play others online, all in one app. The Android sibling
of [FujiNet Go Intv Desktop](https://github.com/FujiNetWIFI/fujinet-go-intv-desktop).

- **The Intellivision** is Joe Zbiciak's jzIntv, with the ECS, Intellivoice and JLP
  cartridges, NTSC or PAL.
- **FujiNet's own firmware** runs inside the app, and the console talks to it through the
  FujiNet cartridge's mailbox.
- **Mattel's ROMs are not included.** Import your own Executive and Graphics ROMs, and the
  ECS's if you have it, under any names or in a `.zip`: the app knows them by what is in
  them.

## Updating from 1.x

2.0.0 installs over 1.0.14 and keeps your ROMs, cartridges, settings, and FujiNet's hosts
and SD files.

## The controls

The Intellivision II's hand controller is on the screen: the sixteen-way disc, the keypad
with the running game's overlay card on it, and the side buttons, all of them together. A
tablet shows both controllers. The ECS has its own keyboard. Gamepads, keyboards and TV
remotes work as well, for two players, and can be mapped.

## Made for playing

- The console is paced by the display.
- The controls are read just before each frame.
- Sound goes out on Android's low-latency path (AAudio, through Oboe).
- Pictures are drawn on the GPU, on their own thread.

## Building

JDK 21, the Android SDK (compile SDK 36), the NDK version named in
`tools/fujinet/build-fujinet.sh`, `bash`, `git`, `python3`, `cmake`.
`local.properties` holds `sdk.dir`.

```bash
tools/build.sh :app:assembleDebug                      # every ABI
tools/build.sh -Pabi=arm64-v8a :app:assembleDebug      # one, faster
tools/build.sh :app:testRigUnitTest                    # unit tests
tools/build.sh :app:connectedRigAndroidTest            # on a device, beside the app; its ROMs are imported apart
INTV_ROMS=~/roms tools/release-play.sh                 # signed APK and AAB
```

The build fetches its own sources at fixed versions:

| What | Where it is pinned |
|---|---|
| The desktop app's session, FujiNet cartridge and overlay cards; jzIntv | `tools/core/stage-core.sh` |
| FujiNet firmware, Mbed TLS | `tools/fujinet/build-fujinet.sh` |

What Android needs differently is in `tools/core/patches/`; the generated trees are not
committed. To change one, edit a copy of the staged tree and run
`tools/core/export-patches.sh`.

## Inside

| Part | Where |
|---|---|
| Picture and pacing | `app/src/main/cpp/display.cpp`, `pacer.h` |
| Sound | `app/src/main/cpp/audio_android.cpp` |
| Bridge to Kotlin | `app/src/main/cpp/jni_bridge.cpp` |
| Touch controls | `ui/ControlsView.kt`, `ui/Layout.kt`, `ui/ControllerArt.kt`, `ui/KeyCaps.kt`, `ui/Cards.kt` |
| ROMs and cartridges | `Media.kt` |
| Menus and pages | `ui/Screens.kt`, `ui/RomsPage.kt` |
| Help | `app/src/main/assets/help.md` |

The console dials FujiNet on port 65503. FujiNet's web page is on 64003. Both are on the
device alone.

## License

GPL-3.0; see [LICENSE](LICENSE), [COMPLIANCE.md](COMPLIANCE.md) and
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). "Mattel" and "Intellivision" name the
machine; this project is not affiliated with or endorsed by their owners.
