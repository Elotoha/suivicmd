# Signature Android

L’application `fr.elotoha.suivicommandes` utilise la même clé de débogage pour les APK 1.0.0 et 1.1.0. Les prochaines mises à jour distribuées par ce dépôt doivent conserver ce certificat pour s’installer sur ces versions.

La sauvegarde durable se trouve dans le namespace Cloudflare KV privé `SUIVICMD_PRIVATE_SIGNING`, sous l’objet `android-debug-keystore-v1`. L’environnement Codex Cloud d’origine dispose aussi d’une copie locale dans `/workspace/private/suivicmd-signing-backup/debug.keystore`.

Le script vérifie la clé déjà installée ou restaure la copie locale. Si les deux fichiers sont absents, il récupère la sauvegarde Cloudflare avec `CLOUDFLARE_API_TOKEN`. Dans une nouvelle session, utiliser le secret injecté par l’environnement Codex, avec le droit **Workers KV Storage Read** sur le compte Cloudflare du projet. Le script vérifie le SHA-256 du fichier et s’arrête si la clé est inaccessible ou si l’empreinte diffère.

## Restaurer et compiler

Depuis la racine du dépôt, après avoir configuré le SDK Android et le JDK, exécuter dans Bash :

```bash
signing_dir="$(bash scripts/restore-android-signing.sh)" &&
  ANDROID_USER_HOME="$signing_dir" ./gradlew :app:assembleDebug
```

Avant la publication, vérifier l’APK avec :

```bash
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --print-certs \
  app/build/outputs/apk/debug/app-debug.apk
```

L’empreinte SHA-256 du certificat doit être `ca9a363ed9945276e1e49fbae15a0a9eac9d1d5283c95808121ccc4387deead8`. Garder le keystore et les secrets hors du dépôt, des versions publiées et des journaux.
