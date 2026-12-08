# Suivi de commandes

Application Android en français pour suivre les commandes de toute enseigne. Chaque commande a un descriptif, une date de commande, une date de livraison prévue, un lieu de livraison et, si renseigné, un montant en euros.

La liste affiche une ligne par commande avec la date de commande au format `30 nov`, le nombre de jours écoulés, l’enseigne, le début du titre et le montant. Le compteur s’arrête à la date de réception choisie. Sa couleur indique le statut de la livraison. Les commandes à recevoir sont triées par date de livraison, puis les commandes reçues par date de réception.

La fiche affiche le descriptif complet, le lieu et la date de livraison prévue. Elle permet de modifier les informations, d’enregistrer ou d’annuler la réception et de supprimer la commande. Le bouton **À propos** affiche la version et la date de compilation.

Les données sont conservées dans une base SQLite sur l’appareil. La saisie est manuelle et l’application fonctionne hors ligne. Elle est compatible avec Android 8.0 et les versions plus récentes.

## Compiler

Utiliser le JDK 17 ou 21 et le SDK Android 35. Renseigner `ANDROID_HOME` ou ouvrir le projet dans Android Studio, puis lancer :

```sh
./gradlew :app:assembleDebug :app:lintDebug
```

L’APK de débogage est généré dans `app/build/outputs/apk/debug/app-debug.apk`.

Pour produire un APK de mise à jour signé avec la clé utilisée pour les versions publiées, suivre la [procédure de signature](docs/signature-android.md).
