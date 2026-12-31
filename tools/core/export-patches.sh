#!/usr/bin/env bash
# Writes the patches from an edited git copy of the staged tree (one commit
# "base", the edits uncommitted): export-patches.sh /path/to/tree
set -euo pipefail
out="$(cd "$(dirname "$0")" && pwd)/patches"
mkdir -p "${out}"
cd "$1"
one() { local f="$1"; shift; git diff --no-color --src-prefix=a/ --dst-prefix=b/ -- "$@" | sed "/^index /d" > "${out}/${f}"; }
one 0001-host-audio-pacing-exits.patch core/jzintv core/jzintv-generated/src/speed core/jzintv-generated/src/jzintv.c
one 0002-mailbox-latency.patch core/jzintv-generated/src/fujinet
one 0003-session-additions.patch core/include/intvsession.h core/src/session.c core/src/input.c core/src/overlay.c
one 0004-fujinet-runtime.patch core/src/fujinet_runtime.c core/src/paths.c
find "${out}" -size 0 -delete
