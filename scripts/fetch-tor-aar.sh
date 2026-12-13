#!/usr/bin/env bash
set -euo pipefail

readonly root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
readonly expected_sha256="04f72cc906c7e9c3b3303acee793b7944cbb623a0d120a6cc43ce93261fe5845"
readonly destination="${root}/app/libs/tor-android-0.4.9.14.aar"
tmp="$(mktemp)"
trap 'rm -f "$tmp"' EXIT

cat "${root}"/vendor/tor-android-0.4.9.14.aar.part{00..06} > "$tmp"
printf '%s  %s\n' "$expected_sha256" "$tmp" | sha256sum --check --status
mv "$tmp" "$destination"
trap - EXIT
printf 'Reassembled and verified Tor Android dependency at %s\n' "$destination"
