# Getting started

FujiNet Go Intv is a Mattel Intellivision with a FujiNet cartridge in its slot. The FujiNet runs inside the app, so CONFIG comes up at once and can boot games from the network.

1. **Import the ROMs.** The console will not start without its Executive and Graphics ROMs, and they do not come with the app. **Import ROMs…** takes your own copies, once. See [ROMs](#roms).
2. **Pick a game in CONFIG.** Choose a host (the SD folder or a server on the network) and a game on it, with the disc and the keypad. FujiNet loads it into the cartridge and it starts. See [FujiNet](#fujinet).
3. **Or open a game of your own.** **Cartridges** in the menu takes a `.rom`, `.bin`, `.int` or `.itv` image, or a `.zip`. See [Cartridges](#cartridges).
4. **Play.** Use the hand controller on the screen, a gamepad or a keyboard. See [Controllers and keys](#controllers-and-keys).

## This Help

The box at the top finds every section that has all the words you type. The **?** on a page opens the topic for that page.

# The screen

The picture is at the top with a hand controller under it. Hold the device sideways and the disc and the keypad move to the two sides of the picture. The menu is the button with three lines; on a TV, or with a gamepad, press **Back**.

The bar over the picture has the status, and buttons for the on-screen controls, cartridges, FujiNet's configuration page and Reset to CONFIG. The dot is lit while the cartridge is connected to FujiNet, and the text names the game or FujiNet's state.

Messages (a game opened, a gamepad connected) show for a few seconds over the picture.

## Reset

- **Reset to CONFIG** turns the console off and on: it ejects the game and boots CONFIG. It is the way out of a game.
- **RESET** is the console's own button: it starts the game over.

## Behind other apps

The console and FujiNet keep running while you use another app, so a network game stays connected. A notification shows they are running. They are silent there unless **Sound behind other apps** is on in [Settings](#settings). **Shut down**, in the menu and in the notification, stops everything.

## On a TV

Many TVs have no file picker. There are two other ways to bring in the ROMs or a game:

- **From a file manager app**: choose the file and open it with, or share it to, FujiNet Go Intv.
- **From a computer**: copy the files to the TV's folder `Android/data/online.fujinet.go.intv/files`, for example with `adb push`. Then choose **Import ROMs…** on the ROMs page, **Open a file…** under Cartridges, or **Import cartridge to SD** for CONFIG to boot them. The app takes them in and removes them from the folder. A single game starts at once; more go under **Opened before**.

CONFIG boots games from the network without the last two.

# Controllers and keys

Each of the Intellivision's hand controllers has a **disc** that can be pressed in sixteen directions, a **keypad** of 1 to 9, clear, 0 and enter, and three buttons: **top**, **lower left** and **lower right**. The real controller has the top button on both sides; they are the same one.

The **left controller is player 1** and the **right controller is player 2**. The ECS adds two more.

What is held lights up, whoever holds it, so the screen also shows what a gamepad or a keyboard does.

## The controllers on the screen

- **The disc** goes sixteen ways. Slide round it without lifting; the middle lets go.
- **The keypad** and the buttons **LEFT**, **TOP** and **RIGHT** are for the other thumb. Several can be held at once, and while the disc is pressed.
- **HAND** chooses the controller: left, right or, on a tablet, both.
- **KEYS** is there when the ECS is, and brings up its [keyboard](#the-ecs-keyboard).
- **RESET** is the console's.

The console reads the disc, the keypad and the buttons over the same few wires, as the real one does, so some games see a wrong press when keypad and disc are held together. Let go of one first.

**The disc is under**, in the menu, swaps the two thumbs. The app keeps what you choose for each game. **Touch controls** in the menu hides everything but the picture.

## Overlay cards

Most games came with a card that slid over the keypad and named its keys. When the app recognizes a game that had one, it lays the card over the keypad, and you press the keys through it. Some games have another card for the right controller.

**Overlay card** in the menu shows what the game was recognized as, and picks another card or none for it. The pick is kept for that game. **Overlay cards** in Settings switches them all off. CONFIG has no card.

## The ECS keyboard

The Entertainment Computer System has a keyboard of 48 keys. **ECS keyboard** in the menu, or **KEYS**, puts it on the screen while there is an ECS. Hold several keys at once if you like. **SHIFT** and **CTL** can be held, or tapped: then they wait for the next key, and a second tap lets them go.

**ECS** in [Settings](#settings) fits one for good; the app fits one by itself for the games that ask.

The ECS starts with a menu of its own. It takes the hand controller, not the keyboard: press **1** and **enter** on the keypad for BASIC, or **2** and **enter** for the cartridge.

## Gamepads

USB and Bluetooth gamepads are picked up as they are connected. The first is player 1 and the next player 2; or choose a controller for each in **Controllers and keys**, which is remembered.

| Gamepad | Does |
|---|---|
| D-pad, left stick | the disc |
| A | top button |
| X | lower left button |
| B | lower right button |
| Guide | the menu |

Give the keypad's keys to the other buttons under [Map](#map). **Back**, on the device, opens the menu.

## TV remote

The arrows press player 1's disc and **OK** is the top button. **Rewind** and **Fast forward** are the lower left and lower right buttons. If the remote has them, its digits are the keypad's, **red** is clear, **green** is enter, and **yellow** and **blue** are the lower buttons too.

For the rest, press **Play/Pause**, or choose **Keypad** in the menu: the keypad and the buttons come up beside the picture, the arrows go from one to the next and **OK** presses it. **Back** puts them away. **ECS keyboard** in the menu does the same with the ECS's keys.

## Keyboard

Keys go by where they are on a US keyboard.

| Does | Player 1 | Player 2 |
|---|---|---|
| Disc | the arrow keys, or <kbd>I</kbd> <kbd>J</kbd> <kbd>K</kbd> <kbd>M</kbd> | <kbd>E</kbd> <kbd>S</kbd> <kbd>D</kbd> <kbd>X</kbd> |
| Disc, aslant | <kbd>U</kbd> <kbd>O</kbd> <kbd>N</kbd> <kbd>,</kbd> | <kbd>W</kbd> <kbd>R</kbd> <kbd>Z</kbd> <kbd>C</kbd> |
| 1 to 9 | the number pad, its top row first: 7 is 1 | <kbd>1</kbd> to <kbd>9</kbd> |
| clear, 0, enter | number pad <kbd>0</kbd> <kbd>.</kbd> <kbd>Enter</kbd> | <kbd>-</kbd> <kbd>0</kbd> <kbd>=</kbd> |
| Top | <kbd>Right Shift</kbd> | <kbd>Left Shift</kbd> |
| Lower left | <kbd>Right Alt</kbd> | <kbd>Left Alt</kbd> |
| Lower right | <kbd>Right Ctrl</kbd> | <kbd>Left Ctrl</kbd> |

<kbd>Backspace</kbd> is RESET and <kbd>Escape</kbd> is Reset to CONFIG.

With **Type on the ECS** on, a keyboard types on the ECS's keys instead, for as long as there is an ECS.

The app keeps <kbd>F9</kbd> (touch controls), <kbd>F10</kbd> (type on the ECS), <kbd>F11</kbd> (full screen), <kbd>Ctrl+O</kbd> (open a file), <kbd>Ctrl+R</kbd> (Reset to CONFIG), <kbd>Ctrl+,</kbd> (Settings) and <kbd>Ctrl+Shift+H</kbd> (Help).

## Map

Under **Map**, pick a control and press the key or the gamepad button it should have. A key or a button does one thing: giving it a new job takes it from the old one. The bin takes both off a control, and **Defaults** puts everything back. **Show bindings on the controls** writes them on the screen's controls.

# Cartridges

A game is a `.rom`, `.bin`, `.int` or `.itv` file, or a `.zip`. A `.rom` says itself where its parts go in the console's memory. A `.bin` or `.int` does not: many come with a `.cfg` that does. Pick the two together, or a `.zip` that has both; without one the usual places are used.

Games made for FujiNet reach the network from here as they do from CONFIG.

## Open a cartridge

**Cartridges** in the menu, then **Open a file…**, runs the file. The app keeps a copy, listed under **Opened before**; the bin removes it. The game starts again next time; **Eject cartridge** or **Reset to CONFIG** forgets it.

## Import a cartridge to SD

**Import cartridge to SD** copies games, with their `.cfg` files, into FujiNet's SD folder, so CONFIG can list and boot them.

# FujiNet

The FujiNet is FujiNet's own firmware, running inside the app, and the cartridge in the slot is its connection to the console.

## CONFIG

CONFIG is FujiNet's program for choosing what to run, with the disc and the keypad. The bottom lines of each screen say which key does what. Choose a host, then a game on it: FujiNet loads it into the cartridge and the console starts it.

**Reset to CONFIG** brings CONFIG back from a game.

## Configuration

**Configuration** opens FujiNet's own settings page: hosts, files and the rest. Only this device can reach it. **Restart FujiNet** starts FujiNet again under a running console.

## The console log

**Console log** shows what FujiNet prints, following the end while you are at the bottom. **Copy** puts it on the clipboard.

## An external FujiNet

**External FujiNet** in Settings skips the built-in one and connects to another FujiNet at the address you give, for example `192.168.1.20:65503`. Leave it empty for `127.0.0.1:65503`. That FujiNet must be listening there (its `[BOIP]` port). Use its own page and log.

# Settings

## ROMs

The console's ROMs are Mattel's own copyrighted programs, so they do not come with this app.

| ROM | Size | Needed |
|---|---|---|
| Executive ROM, often `exec.bin` | 8K | always |
| Graphics ROM, often `grom.bin` | 2K | always |
| ECS ROM, often `ecs.bin` | 24K | for ECS programs |

**Import ROMs…** takes them all at once or one by one. The app knows them by what is in them, whatever they are called, and takes a `.zip` that holds them, such as MAME's `intv.zip` and `intvecs.zip`.

## Console

- **Television**: NTSC, 60 pictures a second, or PAL, 50. Most games were made for NTSC and run slower on PAL.
- **ECS**: the Entertainment Computer System, with a keyboard, two more controllers and more sound. It needs its ROM.
- **Intellivoice**: the speech module.

**Automatic** fits each of the two for the games that ask for it. A change restarts the console.

## Picture

- **Smooth scaling** blends the pixels when the picture is stretched; off leaves them sharp.
- **Full screen** hides the system's bars.

## Sound

- **Volume** is the console's own, under the device's.
- **Sound behind other apps** keeps it audible while you use something else.

# Troubleshooting

- **It asks for ROMs**: import the Executive and Graphics ROMs. See [ROMs](#roms). A changed or damaged copy is not recognized.
- **FujiNet is not connected**: it is still starting, or the external address is wrong. The cartridge tries again by itself.
- **A `.bin` shows a black or a broken screen**: it needs its `.cfg`. See [Cartridges](#cartridges).
- **A game does not speak**: switch **Intellivoice** to On.
- **An ECS program does not start**: import the ECS ROM and switch **ECS** to On.
- **The wrong card, or none**: choose one with **Overlay card** in the menu.
- **The keyboard does nothing in a game**: **Type on the ECS** may be on. Press <kbd>F10</kbd>.
- **It moves by itself**: a gamepad's stick drifts. Put the pad on another controller, or switch **Use gamepads** off, in [Controllers and keys](#controllers-and-keys).
- **A gamepad does nothing**: it may be the other player, or its buttons may have been given other jobs. See [Gamepads](#gamepads).
- **No sound**: check both volumes. Another app may have the sound: leave this one and come back.
- **It stops in the background**: some devices stop apps to save power. Allow this one to run in the background in the device's battery settings.

# About and licences

FujiNet Go Intv is free software under the GNU General Public License, version 3 or later. Copyright © 2026 Thomas Cherryhomes.

- **The console** is jzIntv by Joseph Zbiciak (GPL-2.0-or-later).
- **The FujiNet firmware** (GPL-3.0-or-later) runs inside the app, and the cartridge's own sources are the firmware's.
- **Oboe** (Apache-2.0) plays the sound. **Mbed TLS** (Apache-2.0 or GPL-2.0-or-later) secures FujiNet's connections.
- **The overlay cards** are scans of the ones that came with the games, whose makers own them. They are not under this app's licence.
- No Executive, Graphics or ECS ROM and no game is in the app.

FujiNet Go Intv is not made or endorsed by the owners of the names Intellivision, Intellivoice or Mattel Electronics.

[fujinet.online](https://fujinet.online/) · [Report an issue](https://github.com/FujiNetWIFI/fujinet-go-intv/issues)
