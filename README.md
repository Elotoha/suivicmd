# Suivi de commandes

Application Android en français pour saisir et suivre les commandes Amazon et Fnac. Chaque commande a un descriptif, une date de commande, une date de livraison prévue et un lieu de livraison.

La liste affiche les dates au format `jour/mois`. Les commandes à recevoir sont triées par date de livraison, puis les commandes reçues par date de réception. Une commande passe en retard le lendemain de la date prévue. Sa fiche permet de modifier les informations, d’enregistrer ou d’annuler la réception et de supprimer la commande du suivi sur le téléphone. Le bouton **À propos** affiche la version et la date de compilation.

Les données sont conservées dans une base SQLite sur l’appareil. La saisie est manuelle et l’application fonctionne hors ligne. Elle est compatible avec Android 8.0 et les versions plus récentes.

## Compiler

Utiliser le JDK 17 ou 21 et le SDK Android 35. Renseigner `ANDROID_HOME` ou ouvrir le projet dans Android Studio, puis lancer :

```sh
./gradlew :app:assembleDebug :app:lintDebug
```

L’APK de débogage est généré dans `app/build/outputs/apk/debug/app-debug.apk`.
