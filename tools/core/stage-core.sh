#!/usr/bin/env bash
#
# Stage the emulator core the app compiles, into
# app/src/main/cpp-generated/intv/:
#
#   core/                 the host, the session and the backends, from
#                         fujinet-go-intv-desktop at DESKTOP_COMMIT
#   core/jzintv-generated/src/  jzIntv, with the desktop's FujiNet patch
#   generated/            the ROM table, with no ROM in it, and the tables of
#                         the keypad overlay cards
#
# and then this app's patches (tools/core/patches/). The cards' pictures go to
# app/src/main/assets-generated/overlays/, once instead of once for each ABI.
#
#   INTV_DESKTOP_SRC=/path   take the desktop repo from a local checkout
#                            (still at DESKTOP_COMMIT, through git)
#   JZINTV_ZIP=/path         take jzIntv's source from a local file
#   INTV_NO_PATCHES=/dir     leave the unpatched tree in /dir and stop
#                            (see export-patches.sh)
#
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
WORK="${SCRIPT_DIR}/work"
OUT="${REPO_ROOT}/app/src/main/cpp-generated/intv"
CARDS="${REPO_ROOT}/app/src/main/assets-generated/overlays"
PATCHES="${SCRIPT_DIR}/patches"

DESKTOP_URL="https://github.com/FujiNetWIFI/fujinet-go-intv-desktop.git"
DESKTOP_COMMIT="e47aa2c0a0a8d3b52f7b5874c7bebd106126d211"    # v0.22.1
JZINTV_VERSION="20200712"
JZINTV_URL="http://spatula-city.org/~im14u2c/intv/dl/jzintv-${JZINTV_VERSION}-src.zip"
JZINTV_SHA256="b36b3b274d0fc05cb227818d4957f96620d23d8d6b7596c24f07675ced7129f3"

fail() { echo "stage-core.sh: $*" >&2; exit 1; }

mkdir -p "${WORK}"
DESKTOP_GIT="${WORK}/desktop.git"
have() { git -C "${DESKTOP_GIT}" cat-file -e "${DESKTOP_COMMIT}^{commit}" 2>/dev/null; }
if [[ ! -d "${DESKTOP_GIT}" ]]; then
    git init -q --bare "${DESKTOP_GIT}"
    git -C "${DESKTOP_GIT}" remote add origin "${DESKTOP_URL}"
    git -C "${DESKTOP_GIT}" config remote.origin.promisor true
    git -C "${DESKTOP_GIT}" config remote.origin.partialclonefilter blob:none
fi
if ! have; then
    if [[ -n "${INTV_DESKTOP_SRC:-}" ]]; then
        git -C "${DESKTOP_GIT}" fetch -q "${INTV_DESKTOP_SRC}" "+HEAD:refs/heads/local" "+refs/remotes/origin/*:refs/heads/origin/*"
    else
        git -C "${DESKTOP_GIT}" fetch -q --depth 1 --filter=blob:none origin "${DESKTOP_COMMIT}"
    fi
    have || fail "commit ${DESKTOP_COMMIT} is not in ${INTV_DESKTOP_SRC:-${DESKTOP_URL}}"
fi
DESKTOP_VERSION="$(git -C "${DESKTOP_GIT}" show "${DESKTOP_COMMIT}:CMakeLists.txt" \
    | sed -n "s/^project(.* VERSION \([0-9][0-9.]*\).*/\1/p")"

shopt -s nullglob
patches=("${PATCHES}"/*.patch)
script_hash="$(cat "${BASH_SOURCE[0]}" "${patches[@]}" | sha256sum | cut -c1-16)"
want="desktop_commit=${DESKTOP_COMMIT}
desktop_version=${DESKTOP_VERSION}
jzintv_version=${JZINTV_VERSION}
script=${script_hash}"
if [[ -z "${INTV_NO_PATCHES:-}" && -d "${CARDS}" && -f "${OUT}/.source-info" && "$(cat "${OUT}/.source-info")" == "${want}" ]]; then
    exit 0
fi

ZIP="${JZINTV_ZIP:-${WORK}/jzintv-${JZINTV_VERSION}-src.zip}"
[[ -f "${ZIP}" ]] || { curl -fsSL --retry 3 -o "${ZIP}.part" "${JZINTV_URL}"; mv "${ZIP}.part" "${ZIP}"; }
[[ "$(sha256sum "${ZIP}" | cut -d' ' -f1)" == "${JZINTV_SHA256}" ]] || fail "${ZIP} is not the pinned jzIntv source"

TMP="${WORK}/tree"
rm -rf "${TMP}" "${WORK}/unzip"
mkdir -p "${TMP}/generated" "${TMP}/core/jzintv-generated" "${WORK}/unzip"
git -C "${DESKTOP_GIT}" archive "${DESKTOP_COMMIT}" core data/overlays tools/overlays \
    tools/jzintv/embed-roms.py tools/jzintv/patch-staged-tree.py tools/jzintv/jzintv-fujinet.patch | tar -x -C "${TMP}"
unzip -q "${ZIP}" "jzintv-${JZINTV_VERSION}-src/src/*" -d "${WORK}/unzip"
mv "${WORK}/unzip/jzintv-${JZINTV_VERSION}-src/src" "${TMP}/core/jzintv-generated/src"
rm -rf "${WORK}/unzip"
python3 -I "${TMP}/tools/jzintv/patch-staged-tree.py" "${TMP}/core/jzintv-generated" \
    "${TMP}/tools/jzintv/jzintv-fujinet.patch" > "${WORK}/patch.log" || { cat "${WORK}/patch.log" >&2; fail "the FujiNet patch does not apply"; }

python3 -I "${TMP}/tools/jzintv/embed-roms.py" "${TMP}/generated/roms_embedded.c" --roms

# The cards. The desktop's generator puts each picture into the C file; here it
# is given the picture's name in place of the picture.
python3 -I - "${TMP}" "${WORK}/cards" <<'PY'
import hashlib, runpy, shutil, sys
from pathlib import Path
tree, out = Path(sys.argv[1]), Path(sys.argv[2])
src, names = tree / "data/overlays", tree / "names"
shutil.rmtree(out, ignore_errors=True)
out.mkdir(parents=True)
names.mkdir()
script = str(tree / "tools/overlays/embed-overlays.py")
tool = runpy.run_path(script)
for jpg in src.glob("*.jpg"):
    data = jpg.read_bytes()
    if tool["jpeg_size"](data, jpg.name) != (tool["W"], tool["H"]):
        sys.exit(f"{jpg.name}: an odd size")
    name = hashlib.sha256(data).hexdigest()[:12] + ".jpg"
    (out / name).write_bytes(data)
    (names / jpg.name).write_text(name)
tool["main"].__globals__["jpeg_size"] = lambda data, name: (tool["W"], tool["H"])
sys.argv = [script, str(tree / "generated/overlays_embedded.c"), "--manifest", str(src / "manifest.tsv"), "--dir", str(names)]
sys.exit(tool["main"]())
PY
rm -rf "${TMP}/tools" "${TMP}/data" "${TMP}/names" "${TMP}/core/tests" "${TMP}/core/third_party" \
    "${TMP}/core/debugger"/*.c "${TMP}/core/src"/{audio_sdl.c,stb_image_impl.c,help.c,help_data.h}

if [[ -n "${INTV_NO_PATCHES:-}" ]]; then
    mkdir -p "${INTV_NO_PATCHES}"
    rsync -a --delete --exclude=.git "${TMP}/" "${INTV_NO_PATCHES}/"
    exit 0
fi
for p in "${patches[@]}"; do
    patch -s -p1 --fuzz=0 --no-backup-if-mismatch -d "${TMP}" < "${p}" || fail "$(basename "${p}") does not apply"
done

printf "%s\n" "${want}" > "${TMP}/.source-info"
# rsync keeps the times of unchanged files, so a re-stage rebuilds only what moved.
mkdir -p "${OUT}" "${CARDS}"
rsync -a --checksum --no-times --delete "${TMP}/" "${OUT}/"
rsync -a --checksum --no-times --delete "${WORK}/cards/" "${CARDS}/"
rm -rf "${TMP}" "${WORK}/cards"
echo "core staged: desktop ${DESKTOP_VERSION} (${DESKTOP_COMMIT:0:9}), jzIntv ${JZINTV_VERSION}"
