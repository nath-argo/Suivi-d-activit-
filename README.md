# APK — Suivi d'activité

APKs publiés par **Vibe Code** (ce canal). Rappel versioning : tant que c'est
Vibe Code qui publie, ce sont des versions **build** (`VX.Y… build`) — jamais
release ni audit, qui proviennent d'autres outils ayant accès au projet.

## Suivi-V1.2-beta-build.apk

- **Version** : V1.2-beta (build), versionCode 15 — publiée le 07/12/2026
- **SHA-256** : `0c7cac3437b81f00cb8f7a392c132434ee020e46582a4cf8fb443cb66648ef3e`
- **Contenu du cycle V1.2** :
  - fix calories horaires : répartition des enregistrements longs (Google Fit)
    sur les créneaux couverts — plus de tout concentré à 00:00 ;
  - cartes Vitesse et Dénivelé (courbe de points, pas de barres) pour les
    sports et la marche > 30 min ; D+ par tranches (ElevationGained, seuil
    anti-bruit 0,5 m) — profil d'altitude continu indisponible en SDK 1.1.0 ;
  - pager plein écran sans prévisualisation (dezoom supprimé) ;
  - abscisse horaire détaillée : graduations toutes les 2 h (écran large)
    ou 3 h ;
  - squelette de chargement au style des barres du graphe (48 demi-heures) ;
  - tuiles accueil : remplissage complet de l'espace (plus de trous),
    icônes Material (pas, distance, flamme, haltère), rappel d'objectif ;
  - page **Objectifs** (menu latéral) en 2 parties : activités (pas, distance,
    énergie, jours de sport / semaine) et corporel (poids, masse grasse) ;
    raccourcis depuis Activités et Données corporelles ; format « 24,5 »
    imposé (rouge sinon) ;
  - marche quotidienne récapitulée en tête des activités du jour ; notes de
    calcul (foulée, MET) déplacées dans les pages détaillées pas/distance ;
  - page **Indications** (notice utilisateur) au menu latéral ;
  - page **Licences** + LICENCES.md (composants tiers, Apache 2.0) ;
  - version et date de publication affichées en bas du menu latéral
    (« Version V1.2-beta (build) »).

## Installation

1. Télécharger `Suivi-V1.2-beta-build.apk`.
2. Vérifier le SHA-256 (fichier `SHA256SUMS`).
3. Autoriser l'installation d'APK de cette source, puis installer.

Les versions antérieures (V1.0-beta, V1.1-beta) sont conservées dans
l'historique git de cette branche.
