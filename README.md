# APK — Suivi d'activité

APKs publiés par **Vibe Code** (ce canal). Rappel versioning : tant que c'est
Vibe Code qui publie, ce sont des versions **build** (`VX.Y… build`) — jamais
release ni audit, qui proviennent d'autres outils ayant accès au projet.

## Suivi-V1.3-beta-build.apk

- **Version** : V1.3-beta (build), versionCode 16 — publiée le 07/12/2026
- **SHA-256** : `e023d4bb3e6a839d27b6610f50c817e1578d7f746e9dd43e186b776251612589`
- **Contenu du cycle V1.3** :
  - fix onglet **Synchro** : le bouton synchro a désormais un retour visible ;
    si Santé Connect est indisponible ou que les permissions de lecture
    manquent, la carte de statut l'affiche avec un bouton
    « Connecter Santé Connect » (demande de permissions, puis relance
    automatique de la synchro en cas d'accord) ; état rafraîchi à l'ouverture ;
  - **tirage vers le bas** pour lancer la synchro sur toutes les pages hors
    panneau latéral : Synchro, Activités, Données corporelles, Historique
    (pas/calories/distance), Fiche d'activité, Sport de la semaine
    (Sources, Objectifs, Indications et Licences exclues) ;
  - menu latéral réorganisé en **groupes avec séparateurs** :
    - Groupe 1 : Activités, Données corporelles, Activités sportives,
      Objectifs, Historique des déplacements ;
    - Groupe 2 « Synchronisation et données » : Synchro, Santé Connect,
      Sources ;
    - Groupe 3 : Indications, Licences ;
  - fix surlignage du tiroir : sur Activités ou Données corporelles, un seul
    des deux éléments est surligné (selon la page du pager), plus les deux ;
  - icônes Material sur chaque entrée du tiroir ;
  - report du cycle précédent : objectifs en commit différé OK/Annuler
    (menu latéral uniquement), tuiles agrandies (valeur lisible),
    encart Santé Connect retiré de l'accueil.

## Installation

1. Télécharger `Suivi-V1.3-beta-build.apk`.
2. Vérifier le SHA-256 (fichier `SHA256SUMS`).
3. Autoriser l'installation d'APK de cette source, puis installer.

Les versions antérieures (V1.0-beta à V1.2-beta) sont conservées dans
l'historique git de cette branche.
