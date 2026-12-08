#!/usr/bin/env bash
set +x
set -euo pipefail

signing_dir=${1:-/workspace/private/suivi-commandes-android-user}
keystore="$signing_dir/debug.keystore"
backup=${SUIVICMD_SIGNING_BACKUP:-/workspace/private/suivicmd-signing-backup/debug.keystore}
expected_sha256=8506e9731fa166fcf21146e4bcdf2834fd469ac04d4bc5aa62638bb338b21ea8
cloud_backup=https://api.cloudflare.com/client/v4/accounts/9a466c5c64e7a67e05c08a3b7cd56f32/storage/kv/namespaces/f0b486f573e144b8a43dc6f06965d97a/values/android-debug-keystore-v1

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

download_keystore() {
    local file=$1
    if [[ -z ${CLOUDFLARE_API_TOKEN:-} ]]; then
        printf 'Sauvegarde locale absente. Configurer CLOUDFLARE_API_TOKEN pour lire la sauvegarde privée.\n' >&2
        return 1
    fi
    printf 'Authorization: Bearer %s\n' "$CLOUDFLARE_API_TOKEN" |
        curl -q --header @- --fail --silent --show-error --proto '=https' \
            --retry 2 --max-time 30 --retry-max-time 35 --output "$file" "$cloud_backup"
}

if [[ -e "$keystore" || -L "$keystore" ]]; then
    verify_keystore "$keystore"
else
    umask 077
    mkdir -p -- "$signing_dir"
    staged=$(mktemp "$signing_dir/.debug.keystore.XXXXXX")
    trap 'rm -f -- "$staged"' EXIT
    if [[ -e "$backup" || -L "$backup" ]]; then
        verify_keystore "$backup"
        install -m 600 -- "$backup" "$staged"
    else
        download_keystore "$staged"
    fi
    verify_keystore "$staged"
    if ! ln -T -- "$staged" "$keystore" 2>/dev/null; then
        verify_keystore "$keystore"
    fi
fi

chmod 600 -- "$keystore"
printf '%s\n' "$signing_dir"
