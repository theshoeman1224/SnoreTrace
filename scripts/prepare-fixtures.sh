#!/usr/bin/env bash
# Only for local, non-commercial tests. See docs/DETECTION.md for licensing.
set -euo pipefail
cd "$(dirname "$0")/.."
root=app/build/test-fixtures/sounds
mkdir -p "$root"
source_url=https://raw.githubusercontent.com/karolpiczak/ESC-50/33c8ce9eb2cf0b1c2f8bcf322eb349b6be34dbb6/audio
convert_pcm() {
    ffmpeg -nostdin -loglevel error -y "$@" -t 5 -ar 16000 -ac 1 -f s16le "$root/$name.pcm"
    [[ $(stat -c%s "$root/$name.pcm") == 160000 ]]
}
for pair in snore1:1-20545-A-28 snore2:1-27403-A-28 snore3:1-27405-A-28 \
            snore4:1-39937-A-28 cough:1-19111-A-24 breathing:1-18631-A-23 wind:1-137296-A-16; do
    name=${pair%:*}
    curl -fsSL --proto '=https' --proto-redir '=https' --retry 3 "$source_url/${pair#*:}.wav" |
        convert_pcm -i pipe:0
done
name=speech
convert_pcm -f lavfi -i "flite=text='Please put the blue cup on the kitchen table and turn off the light.':voice=slt,apad"
name=fan
convert_pcm -f lavfi -i "anoisesrc=color=pink:seed=42:amplitude=0.3,lowpass=f=600"
name=mixed
convert_pcm -f s16le -ar 16000 -i "$root/snore1.pcm" -f s16le -ar 16000 -i "$root/speech.pcm" -filter_complex amix
name=quiet
convert_pcm -f lavfi -i anullsrc
echo "Prepared 11 five-second cases for the test APK."
