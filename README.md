# Suivi de commandes

Application Android en français pour suivre les commandes de toute enseigne. Chaque commande a un descriptif, une date de commande, une date de livraison prévue, un lieu de livraison et, si renseigné, un montant en euros.

Chaque carte affiche le titre sur deux lignes au besoin, le montant, la date de commande au format `30 nov` et l’enseigne. Les commandes reçues portent un tampon vert **OK**. Leur compteur s’arrête à la date de réception choisie.

**Filtrer** permet d’afficher toutes les commandes, celles à recevoir, celles en retard ou celles reçues. **Trier** permet de choisir la priorité de livraison, la date de commande ou le prix. Les deux choix sont mémorisés. Le tri par priorité affiche les commandes à recevoir par date de livraison prévue, puis les commandes reçues par date de réception.

La fiche affiche le descriptif complet, le lieu et la date de livraison prévue. Elle permet de modifier les informations, d’enregistrer ou d’annuler la réception et de supprimer la commande. Le bouton **À propos** affiche la version et la date de compilation.

Les données sont conservées dans une base SQLite sur l’appareil. La saisie est manuelle et l’application fonctionne hors ligne. Elle est compatible avec Android 8.0 et les versions plus récentes.

## Compiler

Utiliser le JDK 17 ou 21 et le SDK Android 35. Renseigner `ANDROID_HOME` ou ouvrir le projet dans Android Studio, puis lancer :

```sh
./gradlew :app:assembleDebug :app:lintDebug
```

L’APK de débogage est généré dans `app/build/outputs/apk/debug/app-debug.apk`.

Pour produire un APK de mise à jour signé avec la clé utilisée pour les versions publiées, suivre la [procédure de signature](docs/signature-android.md).
