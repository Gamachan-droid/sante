# Santé : montre et balance réunies, sans cloud

Appli Android personnelle qui lit **Health Connect** et affiche ensemble :
- la montre Garmin Venu 2S (via Gadgetbridge) : FC au repos, VFC, SpO2, sommeil, pas, séances ;
- la balance Withings Body Scan (via l'appli Withings) : poids et composition.

**Aucune permission Internet** (retirée explicitement dans `AndroidManifest.xml`) et **lecture seule** de Health Connect.

## Écrans
| Écran | Contenu |
|---|---|
| Jour | FC au repos (écart sur 7 j), VFC, SpO2, nuit dernière et phases, pas, dernier poids, dernière séance |
| Tendances | 1. Poids et masse grasse 2. Sommeil 3. FC au repos, sur semaine, mois ou année |
| Croisées | Poids face aux pas (12 semaines), nuage sommeil face à FC au repos, avec une phrase de synthèse |
| Séances | Dernière séance avec zones cardiaques (ceinture comprise), puis la liste sur 90 jours |
| Composition | Touche le poids sur l'écran Jour : poids, gras, maigre, os, eau, métabolisme de base |

## Installer sur le Pixel (depuis Windows)
1. Installer **Android Studio** (developer.android.com/studio), puis l'ouvrir une première fois pour qu'il télécharge le SDK.
2. *File > Open* et choisir ce dossier `appli-sante`. Laisser la synchronisation Gradle se terminer.
   S'il propose de mettre à jour le plugin Android ou Kotlin, accepter.
3. Sur le Pixel : *Paramètres > À propos du téléphone*, toucher 7 fois *Numéro de build*,
   puis *Options pour les développeurs > Débogage USB* (ou *Débogage sans fil*).
4. Brancher le Pixel, le choisir en haut d'Android Studio, cliquer sur ▶ *Run*.
5. Dans l'appli, toucher *Autoriser* et cocher toutes les données (y compris l'historique).

## Réglages
`app/src/main/java/fr/perso/sante/ui/Reglages.kt` : FC max pour les zones (185 par défaut) et objectif de pas.

## Limites connues
- Le détail par membre et le gras viscéral de la Body Scan ne passent pas par Health Connect.
- Historique : ⚙ Réglages > carte « Importer un historique » lit l'export de données de Withings,
  Garmin Connect ou Samsung Health (le zip tel quel, reconnu automatiquement). Poids, pas, sommeil et
  FC au repos restent dans l'appli, comblent les jours absents de Health Connect sans doublon, et sont
  inclus dans le fichier de sauvegarde. Samsung n'exporte pas de FC au repos : l'appli prend le minimum du jour.
- Si Gadgetbridge n'envoie pas de « FC au repos », l'appli prend la plus basse mesure de chaque jour.
- Health Connect ne fournit pas de score de sommeil : l'appli affiche la durée et les phases.

## Deux versions : Play et F-Droid
Le même code donne deux appli (menu *Build > Select Build Variant* dans Android Studio) :

| Variante | Contenu |
|---|---|
| `fdroidDebug` / `fdroidRelease` | Tout est débloqué, carte « Soutenir le projet » (Lightning, Monero) dans Réglages, aucune bibliothèque Google. |
| `playDebug` / `playRelease` | Écran Jour, séances et widget gratuits. Tendances et Croisées demandent l'abonnement « version complète ». |

- **Dons** : adresses Lightning et Monero à renseigner en haut de `app/build.gradle.kts`
  (`donLightning`, `donMonero`). Chacune a un bouton « Copier » et un bouton « Portefeuille »
  (ouvre l'appli de portefeuille installée). Laissée vide, elle n'apparaît pas.
- **Abonnement** : tout est dans `app/src/play/.../abonnement/Abonnement.kt`. Pas de serveur : l'appli demande
  au Play Store du téléphone si l'abonnement est actif, et garde le dernier état connu.
- **Internet** : la permission reste retirée dans les deux versions (`AndroidManifest.xml`). Pour la version Play,
  c'est à vérifier en test : si le paiement échoue sans elle, il faudra la rendre à cette version seulement.
- **Licence** : GPLv3 (fichier `LICENSE`).

### Dans la Play Console (une fois)
1. *Monétiser > Profil de paiement* : créer le compte marchand.
2. *Monétiser > Produits > Abonnements > Créer* : identifiant **`complet_mensuel`**, nom « Version complète ».
3. Ajouter un **forfait de base** : renouvellement automatique, mensuel, 1,49 €.
4. Dans ce forfait, ajouter une **offre** : éligibilité « nouveaux clients », phase « essai sans frais » de **7 jours**.
5. Activer le forfait et l'offre.
6. Pour tester sans payer : *Paramètres > Test de licence*, ajouter ton adresse Gmail. Les achats de test
   se renouvellent toutes les 5 minutes au lieu de chaque mois.
