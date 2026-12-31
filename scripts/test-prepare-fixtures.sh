#!/usr/bin/env bash
# Check the actual download arguments without fetching or packaging licensed audio.
set -euo pipefail
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
mkdir "$tmp/scripts"
cp "$(dirname "$0")/prepare-fixtures.sh" "$tmp/scripts/"

curl() {
    # curl's --proto allowlist also applies to every redirect.
    if [[ " $* " != *" --proto =https "* || ${!#} != https://* ]]; then
        echo "Fixture download must enforce HTTPS" >&2
        return 1
    fi
    echo ok >> downloads
}
ffmpeg() {
    truncate -s "${fixture_size:-160000}" "${!#}"
}
export -f curl ffmpeg
bash "$tmp/scripts/prepare-fixtures.sh" > /dev/null
[[ $(wc -l < "$tmp/downloads") == 7 ]]
if fixture_size=159999 bash "$tmp/scripts/prepare-fixtures.sh" > /dev/null; then
    echo "Truncated fixture was accepted" >&2
    exit 1
fi
echo "Fixture download checks passed."
