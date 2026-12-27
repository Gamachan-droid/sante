# Santé : montre et balance réunies, sans cloud

<img src="fastlane/metadata/android/fr-FR/images/icon.png" width="96" align="right" alt="Icône de Santé">

**Santé** rassemble au même endroit ce que mesurent ta montre, ta balance et ton téléphone :
sommeil, cœur, activité, poids et forme du jour. L'appli lit **Health Connect** et
**tes données ne quittent jamais ton téléphone** : elle n'a même pas la permission d'accéder à Internet.

*English: Santé shows your watch, scale and phone data side by side (sleep, heart, activity, weight),
read from Health Connect. No Internet permission, no account, no tracking. Interface in French for now.*

<p>
<img src="fastlane/metadata/android/fr-FR/images/phoneScreenshots/1.png" width="200" alt="Écran Jour">
<img src="fastlane/metadata/android/fr-FR/images/phoneScreenshots/2.png" width="200" alt="Forme du jour">
<img src="fastlane/metadata/android/fr-FR/images/phoneScreenshots/3.png" width="200" alt="Tendances">
<img src="fastlane/metadata/android/fr-FR/images/phoneScreenshots/4.png" width="200" alt="Croisées">
</p>

## Ce que fait l'appli
- **Jour** : FC au repos et écart sur 7 jours, variabilité cardiaque, SpO2, nuit dernière et phases de sommeil,
  pas, dernière pesée, dernière séance, forme du jour.
- **Tendances** : poids et masse grasse, sommeil, FC au repos par semaine, mois ou année, VO2max, âge physiologique.
- **Croisées** : poids face aux pas, sommeil face à la FC au repos, semaine face au week-end.
- **Séances** : zones cardiaques (ceinture comprise), progression, liste sur 90 jours.
- **Et aussi** : widget, notifications locales, journal d'habitudes, pesées manuelles, import d'historique
  (Garmin, Withings, Samsung Health), sauvegarde des réglages dans un fichier.

Fonctionne avec toute source qui écrit dans Health Connect : montre via Gadgetbridge ou l'appli du fabricant,
balance connectée, le téléphone lui-même. **Android 14 ou plus.**

## Installer
- **Obtainium** (mises à jour automatiques) : dans [Obtainium](https://github.com/ImranR98/Obtainium),
  *Ajouter une appli*, puis colle l'adresse de ce dépôt : `https://github.com/Gamachan-droid/sante`
- **À la main** : télécharge le fichier `.apk` de la [dernière version](https://github.com/Gamachan-droid/sante/releases/latest).

Au premier lancement, touche *Autoriser* et coche les données à partager, historique compris.

## Confidentialité
Lecture seule de Health Connect, rien n'est écrit. Pas de permission Internet, pas de compte,
pas de publicité, pas de statistiques. Détails : [politique de confidentialité](docs/confidentialite.md).

**Avertissement** : Santé est une appli de bien-être. Elle ne pose aucun diagnostic et ne remplace pas
l'avis d'un professionnel de santé.

## Compiler soi-même
Ouvre le dossier dans Android Studio et choisis la variante `fdroidRelease`
(*Build > Select Build Variant*), ou en ligne de commande :

```
./gradlew assembleFdroidRelease
```

La variante `play` ajoute l'abonnement Google Play et n'est pas distribuée ici.
Notes de développement : [LISEZMOI.md](LISEZMOI.md).

## Soutenir le projet
L'appli est gratuite. Les adresses de don (Lightning, Monero) sont dans ⚙ Réglages > *Soutenir le projet*.

## Licence
Logiciel libre sous [GPL-3.0](LICENSE).
