#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p libs
fetch() {
    local target="libs/${1##*/}"
    if [[ ! -f $target ]]; then
        curl --fail --location --proto '=https' --retry 3 "https://mediafilez.forgecdn.net/files/$1" -o "$target.part"
        echo "$2  $target.part" | sha256sum -c -
        mv "$target.part" "$target"
    fi
    echo "$2  $target" | sha256sum -c -
}
fetch 2264/244/Mantle-1.7.10-0.3.2b.jar eda03c0c76118094ae54dfcec024e34b53e523acb5c6889f091a4509471afc04
fetch 2264/246/TConstruct-1.7.10-1.8.8.jar a718bc2c11e58cc92a8ad96d5c56b34c60b6176322b3dee8eff0f6e581877ec5
fetch 2296/430/appliedenergistics2-rv3-beta-6.jar 0ec8cd1ede7f7bbbf73030eba8b06ebcc0583045ff4cc9aec080b1736581da71
