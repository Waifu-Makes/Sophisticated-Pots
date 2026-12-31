#!/usr/bin/env bash
# Downloads the dependency builds into libs/ and reports whether each is byte-identical
# to the jar the mod was developed against.
set -euo pipefail
mkdir -p libs
UA="Waifu-Makes/Sophisticated-Pots"
modrinth=https://api.modrinth.com/maven/maven/modrinth

get() { # name sha1 url...
  name=$1 want=$2; shift 2
  for url in "$@"; do
    if curl -fsSL -A "$UA" "$url" -o "libs/$name-1.jar"; then
      got=$(sha1sum "libs/$name-1.jar" | cut -d' ' -f1)
      [ "$got" = "$want" ] && echo "$name: identical ($url)" || echo "$name: same version, different bytes ($url)"
      return 0
    fi
  done
  echo "Could not download $name"; return 1
}

get botanypots 5fcf0cd93533c01386e493b81bdda4f860b90f02 \
  https://maven.blamejared.com/net/darkhax/botanypots/BotanyPots-Forge-1.18.2/8.1.29/BotanyPots-Forge-1.18.2-8.1.29.jar \
  "$modrinth/botany-pots/8.1.29/botany-pots-8.1.29.jar"
get botanypotstiers a5ac343f21060221acf51ebc2ca312677f14f80a \
  "$modrinth/botany-pots-tiers/PYvTliQs/botany-pots-tiers-PYvTliQs.jar"
get sophisticatedcore c312d77a9f9e204ef30168e51a7f86c734f4a32b \
  "$modrinth/sophisticated-core/1.18.2-0.6.4.604/sophisticated-core-1.18.2-0.6.4.604.jar"

get sophisticatedstorage 12e9de3121a0366f7686b21984ccefeb7ff3ed68 \
  "$modrinth/sophisticated-storage/1.18.2-0.9.8.915/sophisticated-storage-1.18.2-0.9.8.915.jar"

latest() { # name project
  url=$(curl -fsSG -A "$UA" "https://api.modrinth.com/v2/project/$2/version" \
    --data-urlencode 'loaders=["forge"]' --data-urlencode 'game_versions=["1.18.2"]' \
    | jq -r '.[0].files[0].url')
  curl -fsSL -A "$UA" "$url" -o "libs/$1-1.jar"
  echo "$1: $url"
}
latest bookshelf bookshelf-lib
latest jade jade
