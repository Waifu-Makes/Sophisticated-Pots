#!/usr/bin/env bash
# Downloads the exact dependency builds (matched by SHA-1) from Modrinth into libs/.
set -euo pipefail
mkdir -p libs
UA="Waifu-Makes/Sophisticated-Pots"
api=https://api.modrinth.com/v2

by_hash() { # name sha1
  url=$(curl -fsS -A "$UA" "$api/version_file/$2" | jq -r --arg h "$2" '.files[] | select(.hashes.sha1==$h) | .url') \
    || { echo "No Modrinth file for $1 ($2)"; exit 1; }
  curl -fsSL -A "$UA" "$url" -o "libs/$1-1.jar"
}

by_hash botanypots        5fcf0cd93533c01386e493b81bdda4f860b90f02
by_hash botanypotstiers   a5ac343f21060221acf51ebc2ca312677f14f80a
by_hash sophisticatedcore c312d77a9f9e204ef30168e51a7f86c734f4a32b

url=$(curl -fsSG -A "$UA" "$api/project/bookshelf-lib/version" \
  --data-urlencode 'loaders=["forge"]' --data-urlencode 'game_versions=["1.18.2"]' \
  | jq -r '.[0].files[0].url')
curl -fsSL -A "$UA" "$url" -o libs/bookshelf-1.jar
