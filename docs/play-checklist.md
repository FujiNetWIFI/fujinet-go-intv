# Google Play checklist

`tools/release-play.sh` builds the signed bundle. It needs `keystore.properties`
in the repo root (`storeFile`, `storePassword`, `keyAlias=fujinet-go-intv`,
`keyPassword`), which is never committed.

## Once

1. Create the app: "FujiNet Go Intv", Game, Free.
2. Upload the bundle to **Internal testing** first and accept Play App Signing.
3. GitHub Pages: deploy from `main`, `/docs`. Privacy policy URL:
   https://fujinetwifi.github.io/fujinet-go-intv/

## Store listing

- Text from `zapstore.yaml`, with a link to the source and "No
  games and no console ROMs are included."
- Screenshots: phone, 7" and 10" tablet, Android TV, showing CONFIG or homebrew
  only. The TV banner is `app/src/main/res/drawable-xhdpi/banner.png`.
- 512x512 icon and 1024x500 feature graphic from `tools/icons/`.

## Declarations

- **Data safety**: nothing collected, nothing shared.
- **App access**: nothing is locked and no account is needed. The app needs the user's
  own copies of the Executive and Graphics ROMs before it starts: tell the reviewer so.
- **Ads**: none. **Audience**: 13+. **Rating**: emulator, no user content.
- **Foreground service, special use**: "Keeps the emulated Mattel Intellivision and its
  FujiNet network connection running while another screen, such as the FujiNet
  web page, is in front." Attach a recording: start a game, press Home, show the
  notification, come back to the game.
- **Android TV**: opt in under Advanced settings, Form factors.

## Each release

- [ ] `versionCode` and `versionName` raised, CHANGELOG written.
- [ ] Unit tests, and device tests on a phone.
- [ ] A live game by touch and on a gamepad, a cartridge with sound, Intellivoice, ECS typing, and CONFIG to a network boot.
- [ ] First run on a clean install, and on a TV.
- [ ] `tools/release-play.sh` passes.
