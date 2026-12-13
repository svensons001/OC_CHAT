#!/usr/bin/env bash
set -euo pipefail

readonly url="https://github.com/svensons001/OC_CHAT/releases/download/tor-android-0.4.9.14/tor-android-0.4.9.14.aar"
readonly expected_sha256="04f72cc906c7e9c3b3303acee793b7944cbb623a0d120a6cc43ce93261fe5845"
readonly destination="app/libs/tor-android-0.4.9.14.aar"
tmp="$(mktemp)"
trap 'rm -f "$tmp"' EXIT

curl --fail --location --silent --show-error "$url" --output "$tmp"
printf '%s  %s\n' "$expected_sha256" "$tmp" | sha256sum --check --status
mkdir -p "$(dirname "$destination")"
mv "$tmp" "$destination"
trap - EXIT
printf 'Verified Tor Android dependency at %s\n' "$destination"
