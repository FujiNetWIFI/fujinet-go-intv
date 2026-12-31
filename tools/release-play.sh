#!/usr/bin/env bash
# Build the signed release: the APK for GitHub and the bundle for Google Play,
# both with the release key.
set -euo pipefail
cd "$(dirname "$0")/.."

# A build stages the core only when its pins move: a release starts from a fresh one.
rm -f app/src/main/cpp-generated/intv/.source-info
roms="${INTV_ROMS:?set INTV_ROMS to a directory with the ROMs and cartridges, to look for in the packages}"
[[ -f keystore.properties ]] || { echo "keystore.properties missing (see docs/play-checklist.md)" >&2; exit 1; }
tools/build.sh :app:testRigUnitTest :app:assembleRelease :app:bundleRelease
apk=app/build/outputs/apk/release/app-release.apk
aab=app/build/outputs/bundle/release/app-release.aab
config="$(mktemp)"; trap 'rm -f "$config"' EXIT      # FujiNet's own, and built in
python3 -c 'import re, sys; s = re.sub(r"/\*.*?\*/", "", sys.stdin.read(), flags=re.S); sys.stdout.buffer.write(bytes(int(b, 16) for b in re.findall(r"0x([0-9a-fA-F]{2})\b", s)))' \
    < app/src/main/cpp-generated/intv/core/jzintv-generated/src/fujinet/fujinet_config_rom.c > "$config"
for f in "$apk" "$aab"; do
    [[ -f "$f" ]] || { echo "not built: $f" >&2; exit 1; }
    # Kotlin's own file and FujiNet's MSX boot sector are no ROMs
    if unzip -Z1 "$f" | grep -vE '(^|/)DebugProbesKt\.bin$|(^|/)fujinet/data/msx/bootsect\.bin$' | grep -iE '\.(rom|bin|int|itv|cfg)$|keystore'; then
        echo "should not ship in $f" >&2; exit 1
    fi
    python3 tools/no_embedded_roms.py "$f" "$roms" "$config"
done
keytool -printcert -jarfile "$aab" | head -5
echo "GitHub: $apk"
echo "Play:   $aab"
