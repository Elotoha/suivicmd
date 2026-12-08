#!/usr/bin/env bash
set -euo pipefail

signing_dir=${1:-/workspace/private/suivi-commandes-android-user}
keystore="$signing_dir/debug.keystore"
backup=/workspace/private/suivicmd-signing-backup/debug.keystore
expected_sha256=8506e9731fa166fcf21146e4bcdf2834fd469ac04d4bc5aa62638bb338b21ea8

verify_keystore() {
    local file=$1 digest
    if [[ ! -f "$file" || -L "$file" ]]; then
        printf 'Clé de signature inaccessible ou fichier non valide dans %s.\n' "$file" >&2
        return 1
    fi
    digest=$(sha256sum < "$file")
    if [[ ${digest%% *} != "$expected_sha256" ]]; then
        printf 'Empreinte inattendue pour la clé de signature dans %s.\n' "$file" >&2
        return 1
    fi
}

if [[ -e "$keystore" || -L "$keystore" ]]; then
    verify_keystore "$keystore"
else
    verify_keystore "$backup"
    umask 077
    mkdir -p -- "$signing_dir"
    staged=$(mktemp "$signing_dir/.debug.keystore.XXXXXX")
    trap 'rm -f -- "$staged"' EXIT
    install -m 600 -- "$backup" "$staged"
    verify_keystore "$staged"
    if ! ln -T -- "$staged" "$keystore" 2>/dev/null; then
        verify_keystore "$keystore"
    fi
fi

chmod 600 -- "$keystore"
printf '%s\n' "$signing_dir"
