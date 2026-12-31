# Changelog

## 2.0.0

The app is new inside: the desktop app's core and features, except its debugger, with
the controls and pages of the newer FujiNet Go apps. It installs over 1.0.14 and keeps
your ROMs, cartridges, ECS, Intellivoice, NTSC/PAL and vibration settings, and FujiNet's
hosts and SD files.

### Added
- **The Intellivision II hand controller**: a sixteen-way disc, the keypad and the side
  buttons, used together by several fingers. Either side, swapped if you like, kept for
  each game; both controllers on a tablet.
- **Keypad overlay cards**, 203 of them, over the keypad when the game is recognized, or
  picked by hand, or off.
- **The ECS keyboard** with all its 48 keys, several at once, and SHIFT and CTL that hold.
- **Gamepads, keyboards and TV remotes**, with a page to map them, for two players, and a
  keypad and an ECS keyboard on the screen for a remote.
- **ROMs by any name**, one, many or a `.zip`: the app knows each by what is in it.
- Cartridges opened directly, from a `.zip` as well, or imported to FujiNet's SD folder.
- An external FujiNet, FujiNet's log, and built-in Help.
- On a TV with no file picker, files are taken from the app's own folder.

### Changed
- The picture is drawn on the GPU and paced by the display, the controls are read just
  before each frame, and sound goes out on Android's low-latency path.
- The cartridge answers a FujiNet request within the frame, where the FujiNet is that
  quick.
- The core is the desktop app's 0.22.1, and FujiNet's firmware is at a fixed version.
- FujiNet's web page is on the device alone. It was open to the network, on port 8057.

### Fixed
- Restart on FujiNet's web page works, and the console connects again after it.
- Hosts can be edited on the web page, with a TV remote as well, and the edits are kept.
- An emptied FujiNet configuration file is repaired at the start.
- A bad `.cfg` file no longer ends the app.

## 1.0.14

### Fixed
- **JLP games can use FujiNet.** The emulated FujiNet mailbox sat on top of
  JLP's `$8000-$9FFF` window, so a JLP game had no working mailbox and its
  hardware multiply, divide, CRC and random numbers read zero. As on the real
  cartridge, the mailbox now answers `$9C00-$9F3F` only, and a JLP game keeps
  it when its `.cfg` has `[vars] fujinet = 1`; JLP has the rest of the window.
  A JLP game without that line gets the whole window and no mailbox. Ported
  from fujinet-go-intv-desktop
  (FujiNetWIFI/fujinet-go-intv-desktop#3).

### Changed
- **The emulator core is restaged from the desktop app's current tree**
  (0.14.0 plus the change above; it was last staged from 0.9.1). The Android
  glue gains the two functions that core now expects
  (`intvsession_has_ecs_rom`, `intvsession_parse_hostport`) and shares its
  file helpers with it.

## 1.0.13

### Fixed
- **Network connections no longer stall between messages.** The bundled FujiNet
  runtime now turns off Nagle's algorithm on TCP sockets, in both directions --
  on the socket the Intellivision connects out on, and on the one an incoming
  connection is accepted on. N: traffic is small interactive writes: a request
  goes out, a reply comes back. Nagle held each write back waiting for more
  data to pack alongside it, and in a conversation like that the next data only
  arrives after the reply it is waiting on, so every exchange paid for it.

### Changed
- **The bundled FujiNet runtime is rebuilt from upstream
  (`c68e8630`).** It had been thirty-seven commits behind, so the device and
  network unification, the Odyssey 2 and Macintosh 68k bringups and a round of
  memory-leak and allocator fixes all arrive alongside the change above. The
  pin is a branch rather than `master` because the TCP fix has not been merged
  there yet.

## 1.0.12

### Changed
- **The embedded CONFIG ROM is re-built with Mattel ECS keyboard support.**
  1.0.11 taught the app to send what the ECS key caps say, but CONFIG itself
  still only polled the hand controller, so nothing reached it. With ECS
  enabled, arrow keys now move the selection, Return opens a host or a folder
  and Escape goes back, and host names, directory filters, network names and
  Wi-Fi passwords can be typed instead of spelled out one character at a time
  on the on-screen character grid. While typing, the left arrow backspaces and
  repeats when held; on the host slot screen, typing a letter starts renaming
  that slot from the character typed. The character grid remains for the few
  characters the ECS keyboard has no key for. ECS stays off unless turned on in
  Settings, and the hand controller is unaffected.

## 1.0.11

### Changed
- **The bundled FujiNet runtime is rebuilt from upstream `master`
  (`13465cdd`).** The previous build came from `force-mbedtls-3`, a branch that
  was never merged, so the runtime had been standing still while upstream moved
  on. The Mbed TLS 3.x requirement it was branched for has landed, and this
  picks up the device-chain rework and the Drivewire cassette media format
  alongside it. The calendar protocols are unchanged -- compose and edit have
  been in the runtime since 1.0.10.

## 1.0.10

### Changed
- **The bundled FujiNet runtime no longer builds against Mbed TLS 4.x.** That
  release removed the low-level crypto headers the runtime's TLS backend needs
  and split the rest into a separate library, so a build machine whose system
  Mbed TLS had moved to 4.x could produce a runtime with broken TLS instead of
  failing outright. The build now requires a 3.x install, or stops and says so.

### Added
- Gmail message composition, and calendar events that can be created and
  edited rather than only read.

## 1.0.9

### Added
- **Every on-screen control now answers with a tactile blip.** Until now only
  the disc, the action buttons and the ECS keyboard pulsed under a fingertip.
  **The Master Component keypad was silent on all twelve keys** -- the largest
  gap -- and so were the toolbar, everything in Settings, the P1/P2 player
  selector and the ROM-import gate. All of them now give the same short
  confirmation.
- **A third haptics switch, "Interface haptics", in Settings.** It governs the
  app's own controls only -- toolbar, Settings, the player selector -- so they
  can be silenced without giving up the pulse under the keypad and disc, or the
  other way round. It is on by default, and its pulse is deliberately lighter
  than a keypress: tapping Settings is incidental, pressing a key is the point.

### Fixed
- The toolbar's RESET button gave no feedback on a tap, only on a press-and-hold.
- An ECS key driven from a D-pad or TV remote (the OK button) pulsed on release
  but not on the press itself, unlike the same key under a fingertip.

## 1.0.8

### Added
- **The built-in FujiNet gains calendars.** The bundled runtime is rebuilt from
  fujinet-firmware's `add-google-calendar` branch (`cd7c0eb9`), which adds the
  `CALENDAR`, `GCAL` (Google Calendar) and `ICAL` (iCalendar over HTTP) network
  protocols. A program running on the emulated Intellivision can now open one
  of those URLs and read events back as plain text, the same way it already
  opens `GDRIVE:` and `GMAIL:`. Nothing in the app's own UI changed; this is
  the network device gaining a new protocol.

## 1.0.7

### Added
- **A RESET button on the toolbar, where the FujiNet button used to be.** It is
  the console's own front-panel RESET, and it does two things depending on how
  you press it. **Tap** it and the cartridge you are playing restarts in place
  -- including one pushed over FujiNet, which restarts as itself rather than
  dropping you back to the config menu. Anything you were holding down at that
  moment is released first, so nothing stays stuck. **Press and hold** it and
  the cartridge is ejected and the machine reboots into the FujiNet config
  menu. That hold is the only way back to config once a cartridge with its own
  memory map has been running, since such a cartridge switches the FujiNet
  connection off for the rest of the session and only a restart brings it back.

### Changed
- **The FujiNet configuration screen has moved into Settings.** It is the first
  entry in the dialog, as **FujiNet Configuration**. It opens the same web
  interface the toolbar button did; only the way in has changed, to free the
  toolbar slot for RESET.

## 1.0.6

### Fixed
- **Moving the selection bar in the FujiNet CONFIG menu no longer makes the
  screen flicker.** Every screen with a selection bar -- host slots, the WiFi
  network list, the file browser -- repainted its whole list each time the bar
  moved, and the console cannot redraw that much within a single frame, so the
  list was scanned out half-finished for several frames running. The WiFi list
  was the worst of them: it asked FujiNet for every network again just to move
  the bar one row. The file browser additionally shifted the colours of
  everything below the bar for a moment as it redrew. Moving the bar now
  recolours only the two rows that actually change, and disc wobble near a
  diagonal no longer retriggers the redraw every other frame.
- The character-grid cursor no longer redraws itself while it is stationary,
  and the boot progress bar no longer blanks its percentage before reprinting
  it. Only the CONFIG program embedded in the emulator core changed
  (`fujinet-config` 49ce329, via `fujinet-go-intv-desktop` 271b3fc).

## 1.0.5

### Changed
- **The FujiNet CONFIG menu is now in colour.** Every screen has its own
  palette rather than white text on black: host slots, the network info screen,
  the file browser, the on-screen keyboard used for host names and WiFi
  passwords, and the boot screen. The file browser now marks each entry with
  its type -- a folder icon for directories, a cartridge icon for `.rom` and
  `.bin` files -- and the on-screen keyboard highlights the selected key in
  inverse video rather than by changing its colour. Nothing about how the app
  works has changed; this release only refreshes the CONFIG program embedded in
  the emulator core.

## 1.0.4

### Fixed
- **The boot progress bar now tracks the actual transfer.** It measured
  against a fixed guess rather than the cartridge's real size, so a small
  cartridge crawled part-way across the bar and then jumped to the end, while
  a large one filled the bar within the first few seconds and sat there for
  the rest of the transfer. FujiNet has been sending the real size for a
  while; the emulator had never been taught to read it.

- **Cartridges that refused to load from FujiNet with "TRUNCATED XFER" now
  boot.** The larger homebrew titles were affected -- Cloudfire, frantic 4 and
  Pacmanthology among them. They describe their memory layout in far more
  detail than an original Intellivision cartridge does, use bank switching to
  reach past the console's address space, and add the JLP expansion for extra
  memory and save games. The loader that handled cartridges arriving over
  FujiNet was a simplified one and understood none of that: it gave up past the
  sixteenth layout line, ignored the bank-switching notation entirely, and
  never looked at the JLP settings. Cartridges pushed over FujiNet now go
  through the emulator's own cartridge loader -- the same one used when you
  open a game from storage -- so a game pushed from FujiNet and the same game
  opened locally behave identically. JLP save games are kept per title and
  survive between sessions. Picked up from the rebuilt jzIntv core
  (`tools/jzintv/build-jzintv-core.sh --refresh`); the desktop repo remains the
  single source of truth for `jzintv-fujinet.patch`.

## 1.0.3

### Fixed
- **Larger cartridges loaded from FujiNet no longer come up corrupted.** The
  transfer completed and the game started, but its graphics and code were
  subtly wrong -- most of the 32K and 48K Intellivision-era titles were
  affected (Deep Pockets, Body Slam, Spiker, Pole Position and the rest),
  since nearly all of them share the same memory layout. When a pushed
  cartridge replaced the FujiNet boot menu, the boot menu's own memory stayed
  mapped alongside the new game's rather than being released, and the console
  read both at once; where the two overlapped, half of every value the game
  read was quietly lost. The outgoing cartridge is now unmapped before the new
  one takes its place. Picked up from the rebuilt jzIntv core
  (`tools/jzintv/build-jzintv-core.sh --refresh`); the desktop repo remains the
  single source of truth for `jzintv-fujinet.patch`.

## 1.0.2

### Fixed
- **Cartridge boots no longer stall partway through with a frozen progress
  bar.** Loading a cart from FujiNet could stop dead mid-transfer, leaving the
  console on the "BOOTING / DO NOT POWER OFF" screen with the bar stuck and the
  title line drawn as garbage. Whether a title was affected came down to its own
  data, so it looked arbitrary: roughly half the 32K Intellivision-era carts hung
  every single time while the rest loaded fine. The emulator's receive buffer was
  sized for the FujiNet mailbox's replies rather than for the much larger frames
  a cartridge push arrives in, so a block of graphics data that happened to
  encode badly overran it -- and the connection could never recover afterwards,
  which is why the bar froze instead of reporting a failure. The buffer is now
  sized for what it actually carries, and a malformed frame is discarded and
  resynchronized rather than wedging the link. Picked up from the rebuilt jzIntv
  core (`tools/jzintv/build-jzintv-core.sh --refresh`).

## 1.0.1

### Fixed
- **`.bin`/`.cfg` cartridge pairs now load correctly from the SD host slot.**
  The web UI file manager stored only the *first* file of an upload and
  reported success, so sending a cartridge and its `.cfg` memory map together
  left the card holding the `.bin` alone. The emulator then booted it against
  its size-guess map, which for most titles means a black screen, garbage or a
  hang -- with nothing anywhere saying the map was missing. Uploads now accept
  and store every selected file (drag-and-drop included) and name each one in
  the result. Requires the rebuilt FujiNet runtime
  (`tools/fujinet/build-fujinet.sh`).
- The Settings cartridge picker no longer sets a bare `.cfg` as the cartridge.
  jzIntv takes the cart path as its trailing positional argument and calls
  `exit(1)` when it is a `.cfg` with no companion ROM -- a silent process kill
  on Android. The sidecar is still imported, with a message pointing at the
  matching `.bin`.

### Changed
- FujiNet runtime logging says what the `.cfg` sibling probe did: `file_exists`
  reports found/not found rather than just the path it tried, and a ROM that
  mounts without a sibling now says so and names the path it looked for. Both
  land in `<filesDir>/intv/fujinet/fujinet-console.log`.

## 1.0.0

Google Play readiness release. No emulation changes.

### Added
- Release signing via `keystore.properties` (shared FujiNet Go upload
  keystore) and `tools/release-play.sh` to build the signed AAB for Play.
- Privacy policy (`docs/index.md`, published via GitHub Pages) and
  `docs/play-checklist.md` covering the console-side submission steps.
- Unit tests for system-ROM import classification.

### Changed
- **System ROM import now verifies CRC32**, not just file size. An 8 KB
  cartridge picked at the ROM gate previously overwrote `exec.bin`
  silently; it is now rejected with an explanatory message.
- `verify-no-roms.py` fails closed during release builds (`--require`):
  a machine where the check cannot run no longer passes it. The check now
  also runs for `bundleRelease` (it previously only guarded
  `assembleRelease`) and is ordered after asset/lib merging so it scans
  real output. `INTV_ROMS_DIR` overrides the reference-dump location.
- Cleartext HTTP is now scoped to the loopback FujiNet web UI via a
  network security config instead of `usesCleartextTraffic="true"`.
- Release builds carry full native debug symbols for Play crash reports.

## 0.2.0

Boots the larger Intellivision cartridges that previously failed with
ERR CODE 3, hangs, or corrupted graphics. All changes arrive through the
restaged desktop core and the rebuilt FujiNet runtime; see
fujinet-go-intv-desktop 0.4.0 and fujinet-firmware `fix-intv-bigger-carts`
(6577aa2c2) for the underlying work.

### Changed
- **jzIntv FujiNet peripheral** (staged from the desktop repo): `.cfg`
  sidecar mappings clamp at end-of-file (SDK-1600 bin2rom semantics)
  instead of dropping oversized lines; a mapping that covers the FujiNet
  mailbox window ($9C00–$9F3F) boots with the mailbox disabled for the
  session instead of being rejected; `[memattr]` cartridge RAM is honored
  (8/16-bit, capped at the hardware's 0x2800-word budget); 40KB/48KB bare
  `.bin` images get sensible default maps; abort-CLOSE from the runtime
  discards a failed push instead of booting partial data.
- **FujiNet runtime** (`libfujinet.so`): finds `.cfg` sidecars on hosts
  with a path prefix set (the sibling probe was double-prefixing), verifies
  the pushed byte count, and aborts cleanly on short transfers.
- **Embedded FujiNet config ROM**: boot failures now name their reason on
  screen (NO MAPPING, TRUNCATED XFER, JLP CONFLICT, ...).

## 0.1.0

Initial Android port of fujinet-go-intv-desktop, matching the shape of the
other FujiNet Go family members (800, Apple2, Adam, CoCo, MSX, MS-DOS).

### App shell (Jetpack Compose)
- `MainActivity` (edge-to-edge, `FLAG_KEEP_SCREEN_ON`,
  `setSustainedPerformanceMode(true)`), `EmulatorSessionService` (foreground
  service keeping the session alive), `SettingsActivity` (translucent Compose
  dialog host), `FujiNetWebViewActivity`.
- Packaged as an Android **game** (`appCategory="game"`, `isGame="true"`),
  with ADPF performance hints (`APerformanceHint`) on the emulator thread so
  vendor game governors (Moto/MediaTek GameTime) engage, and
  `Surface.setFrameRate(50|60, FIXED_SOURCE)` matched to NTSC/PAL.

### Controller (default view)
- `ControllerPad.kt`: the combined Intellivision hand controller — 16-way disc
  snapped to the 8 compass positions (transcribed from the desktop's
  `keypad_window.c:direction_from_point`), 12-key keypad, 3 side action
  buttons, P1/P2(/ECS) side selector. Haptics on disc-direction change and
  key press.
- ECS keyboard overlay (`EcsKeyboard.kt`), reachable when ECS is enabled,
  transcribed from the desktop's `ecskbd_window.c`.

### Native (`libintvcore.so`)
- Stages jzIntv 20200712 + the FujiNet patch from the desktop repo's already-
  patched `core/jzintv-generated/` tree (`tools/jzintv/build-jzintv-core.sh`),
  reusing `core/{session.c,settings.c,intv_keymap.c}` and
  `core/jzintv/{intv_host,intv_frame,intv_audio}.c` + `desktop/{gfx_desktop,
  snd_desktop}.c` unchanged.
- Android-specific replacements for the desktop's SDL3 backends:
  `paths_android.c`, `android_stubs.c` (audio/gamepad no-ops — Android pulls
  audio and reads `InputDevice` from Kotlin), `fujinet_runtime_android.c`
  (binds `fujinet_android_*` via the family's `fujinet_android.cpp` shim).
- `intv_frame_set_publish_hook()` added to `intv_frame.c` so the render thread
  presents on publish instead of polling; jzIntv's own `-r1` real-time
  throttle remains the frame pacer (no host-driven frame loop — see the
  session_runtime.cpp header comment).
- Cartridge loading added to the shared core (`intv_host.{c,h}`,
  `intvsession.h`, `session.c`): a trailing positional argv now reaches
  jzIntv's `cfg->fn_game`, so an imported `.rom`/`.bin`/`.int` boots instead
  of only the embedded FujiNet config ROM. Written as a clean, additive diff
  intended to cherry-pick back into fujinet-go-intv-desktop.

### System ROM / cartridge import
- Storage Access Framework import for `exec.bin`/`grom.bin`/`ecs.bin`
  (classified by exact byte size, not filename) and cartridges (`.rom/.bin/
  .int` + optional `.cfg` memory-map sidecar).
- "System ROMs required" gate shown until `exec.bin`+`grom.bin` are present;
  release builds ship no ROMs (see COMPLIANCE.md, `verifyNoEmbeddedRoms`).

### FujiNet
- `libfujinet.so` built from `fujinet-firmware` via `tools/fujinet/build-
  fujinet.sh` (forked from fujinet-go-msx's, RS232/listener direction, which
  matches Intellivision's `fujibus`-connects-out shape). BoIP on TCP 65503,
  web admin on TCP 8057.

### Settings
- ECS / Intellivoice: tri-state Auto/Off/On (kept tri-state rather than
  collapsed to a switch — Auto is jzIntv's own cart-metadata default and
  either two-state aliasing breaks a real use case).
- NTSC/PAL: radio toggle.
- Haptics: applied live; everything else applies on restart (jzIntv is a
  process-wide singleton — see `session_runtime.cpp`).

### Debugger
- Not ported (out of scope for this app, matching the rest of the family).
