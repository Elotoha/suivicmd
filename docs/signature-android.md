# Signature Android

L’application `fr.elotoha.suivicommandes` utilise la même clé de débogage pour les APK 1.0.0 et 1.1.0. Les prochaines mises à jour distribuées par ce dépôt doivent conserver ce certificat pour s’installer sur ces versions.

La sauvegarde se trouve dans l’environnement Codex Cloud d’origine, dans `/workspace/private/suivicmd-signing-backup/debug.keystore`. Le script de restauration vérifie son SHA-256 et l’installe dans le répertoire Android dédié au projet. Un fichier local présent est vérifié avant utilisation. Si la clé est introuvable ou si son empreinte diffère, le script échoue. Utiliser alors l’environnement qui contient la sauvegarde pour compiler la mise à jour.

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
