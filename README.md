# Suivi d'activité — APK V0.2.7 (release minifiée)

APK **release** (R8 minifié, signé clé debug) construit depuis la branche [`livrable-1`](https://github.com/nath-argo/Suivi-d-activit-/tree/livrable-1) (PR #1).

## Installation

1. Télécharger [Suivi-V0.2.7-release.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V0.2.7-release.apk)
2. L'ouvrir sur le téléphone (Android 9 / API 28 minimum) — s'installe par-dessus la V0.2.6 (même signature, versionCode 10)
3. Vérifier l'empreinte SHA-256 : [SHA256SUMS](https://github.com/nath-argo/Suivi-d-activit-/blob/apk/v0-poc/SHA256SUMS)

Taille : ~4,0 Mo (au lieu de 67 Mo en debug non minifié — règle « problème lors de l'analyse du package »).

## Contenu V0.2.7 (0.2.7-v0)

- **Graphes réparés (cause racine)** : le canevas des barres était mesuré avec une
  hauteur de 0 pixel (Modifier.weight sans fillMaxHeight) depuis V0.2.2. Barres
  visibles, échelle 5 graduations, grille pointillée, diagnostic logcat.
- **BMR corrigé** : si la masse grasse est renseignée → Katch-McArdle
  (84,4 kg / 15 % MG / 191 cm / 25 ans ⇒ ≈ 1919 kcal/jour, lissé sur 24 h).
  Repli : valeur Santé Connect, sinon Mifflin-St Jeor.
- **Données corporelles refaites** : affichage compact de la dernière mesure,
  bouton **+** pour ajouter une mesure avec **date et heure modifiables**,
  historique éditable/supprimable, **graphique d'évolution du poids** (type
  Basic-Fit). Chaque mesure est stockée dans l'app **et écrite dans Santé
  Connect** (poids, taille, masse grasse, masse osseuse — types officiels,
  provenance conservée). Muscle % et eau % restent locaux.
- **UI** : noir true AMOLED en mode sombre, accents Material You, tuiles d'accueil
  épurées (valeur + unité), date du jour en tête d'accueil.
- Bouton « Importer la dernière mesure de Santé Connect » (pré-remplit une mesure
  à valider) + demande de permissions d'écriture dédiée.

## Versions précédentes

Supprimées de cette branche (une seule version de référence conservée) ;
l'historique complet reste dans les commits.
