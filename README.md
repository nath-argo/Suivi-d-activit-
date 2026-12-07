# Suivi d'activité — APK V0.2.8 (release minifiée)

APK **release** (R8 minifié, signé clé debug) construit depuis la branche [`livrable-1`](https://github.com/nath-argo/Suivi-d-activit-/tree/livrable-1) (PR #1).

## Installation

1. Télécharger [Suivi-V0.2.8-release.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V0.2.8-release.apk)
2. L'ouvrir sur le téléphone (Android 9 / API 28 minimum) — s'installe par-dessus les 0.2.x (même signature, versionCode 11)
3. Vérifier l'empreinte SHA-256 : [SHA256SUMS](https://github.com/nath-argo/Suivi-d-activit-/blob/apk/v0-poc/SHA256SUMS)

Si « problème lors de l'analyse du package » : retélécharger (téléchargement incomplet).

## Contenu V0.2.8 (0.2.8-v0)

- **Graphe calories réparé (cause racine)** : la lecture Santé Connect était paginée
  à 1000 enregistrements (triés par heure croissante) — les calories actives étant
  publiées en petits deltas très nombreux, la lecture s'arrêtait vers 6 h. Pagination
  complète + diagnostic logcat (nombre d'enregistrements, heure de la dernière donnée).
- **Évolution composition corporelle** : nuage de points relié par courbes, double axe
  **poids (kg, gauche)** + **masse grasse (%, droite)**, style Basic-Fit.
- **Permissions d'écriture Santé Connect à la demande** : bouton dédié supprimé ;
  l'enregistrement écrit ce qui peut l'être (masse grasse incluse), popup seulement si
  des types ont été ignorés, puis complétion sans doublon (`clientRecordId`).
- **Synchro réorganisée** : barre du haut épurée (une icône synchro → écran Synchro
  avec lancement manuel + historique), entrée Synchro dans le menu latéral,
  **synchro par tirage vers le bas** sur l'écran Activités.
