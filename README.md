# Suivi d'activité — APK V0.2.2 (fix crash détail + menu historique)

APK debug construit depuis la branche [`livrable-1`](https://github.com/nath-argo/Suivi-d-activit-/tree/livrable-1) (PR #1).

## Installation

1. Télécharger [Suivi-V0.2.2-debug.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V0.2.2-debug.apk)
2. L'ouvrir sur le téléphone (Android 9 / API 28 minimum) — s'installe par-dessus (versionCode 5)

## Contenu V0.2.2 (0.2.2-v0)

- **Crash des écrans de détail corrigé et vérifié sur émulateur Android 9** : chaque
  tuile (Calories, Pas, Distance) ouvre son détail, chips Jour / Semaine / Mois /
  3 mois / 6 mois / Année, graphique, moyenne, provenances.
- **Menu latéral (hamburger)** : Accueil, Historique — Pas / Distance / Calories, Profil.
- **Podomètre** : état réel du capteur affiché ; si le capteur est inaccessible,
  le jour courant est lu depuis Health Connect (Google Fit…).
- **Health Connect** : périmètre de lecture complet (Activité, Constantes, Données
  corporelles, Nutrition), lecture seule ; poids / taille / masse grasse pré-remplissent
  le profil si non saisis ; bouton d'installation si l'app Health Connect est absente.
- 3 tuiles Material You, calories = indicateur global du jour (détail BMR + activité),
  suivi 100 % continu, chaque donnée avec unité et provenance.

SHA-256 : `c0cd1c00c47a55d2e56a3b6927339d025860746903b6e5500bef406a4b639233`
