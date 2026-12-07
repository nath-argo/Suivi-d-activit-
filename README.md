# APK — Suivi d'activité

APKs publiés par **Vibe Code** (ce canal). Rappel versioning : tant que c'est
Vibe Code qui publie, ce sont des versions **build** (`VX.Y… build`) — jamais
release ni audit, qui proviennent d'autres outils ayant accès au projet.

## Suivi-V1.4-beta-build.apk

- **Version** : V1.4-beta (build), versionCode 17 — publiée le 07/12/2026
- **SHA-256** : `7750b4bc867a5d8a92f52a7c0b11e00f207f6f7acf93d709cb5d9fafdb0c097c`
- **Contenu du cycle V1.4** :
  - tuiles indicateurs **compactes** (fini les grands blocs) ;
  - **double anneau de progression** style Google Health/Fit : le tour complet
    (360°) correspond à l'objectif du jour ; valeur colorée au centre,
    objectif affiché en retrait sous la valeur (« 9 873 / 13 000 »), sans le
    mot « Objectif » ;
  - couleur de la valeur appliquée à **tous** les indicateurs (énergie =
    tertiaire, pas = primaire, distance = secondaire, sport = primaire) ;
  - à l'atteinte de l'objectif : bascule animée de couleur + coche ;
  - case « Sport cette semaine » : « N / 7 par semaine », valeur en couleur,
    plus de rappel d'objectif ;
  - renfort **Material You** : formes extra-arrondies (tuiles, cartes,
    bannières), pastilles tonales derrière les icônes (visibles, teintées),
    transparences (piste d'anneau, bannières), animations (remplissage de
    l'anneau, transitions de couleur) ;
  - report V1.3 : fix bouton Synchro + « Connecter Santé Connect »,
    tirage vers le bas sur toutes les pages hors panneau latéral, tiroir en
    groupes avec séparateurs, surlignage corrigé.

## Installation

1. Télécharger `Suivi-V1.4-beta-build.apk`.
2. Vérifier le SHA-256 (fichier `SHA256SUMS`).
3. Autoriser l'installation d'APK de cette source, puis installer
   (si Play Protect affiche « Problème lors de l'analyse du package »,
   patienter puis réessayer — l'analyse peut prendre du temps).

Les versions antérieures (V1.0-beta à V1.3-beta) sont conservées dans
l'historique git de cette branche.
