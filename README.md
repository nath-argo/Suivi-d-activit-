# Suivi d'activité — APK V0.2.6 (Activités, synchro auto, détail dynamique)

APK construit depuis la branche [`livrable-1`](https://github.com/nath-argo/Suivi-d-activit-/tree/livrable-1) (PR #1).

## Contenu V0.2.6b — APK allégé (0.2.6-v0, versionCode 9) — À INSTALLER EN PRIORITÉ

1. Télécharger [Suivi-V0.2.6-release.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V0.2.6-release.apk) — **3,9 Mo** (au lieu de 67 Mo)
2. L'ouvrir sur le téléphone — s'installe par-dessus les versions 0.2.x (même signature, données conservées)

- **Règle l'erreur « problème lors de l'analyse du package » / blocage Play Protect** : l'APK debug de 67 Mo dépassait les limites du scan ; la version release est minifiée (R8) et 17× plus légère.
- **Écran Sources aligné sur Santé Connect** : totaux **par journée** (minuit local), calculés par l'API d'agrégation de Santé Connect (même fusion des enregistrements qui se chevauchent que l'app Santé Connect) — flèches ←/→ pour changer de jour, « Revenir à aujourd'hui ».

## Contenu V0.2.6 (0.2.6-v0, versionCode 9) — version debug lourde


1. Télécharger [Suivi-V0.2.6-debug.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V0.2.6-debug.apk)
2. L'ouvrir sur le téléphone (Android 9 / API 28 minimum) — s'installe par-dessus (versionCode 9)

- **Barres des graphes réparées** (cause trouvée : animation jamais exécutée → barres de hauteur nulle ; supprimée, barres dessinées directement).
- **Échelles étiquetées avec graduations** : axe vertical 0 → max (5 graduations, grille pointillée), axe horaire 0h → 24h sur la vue jour.
- **Import Santé Connect prioritaire** : l'agrégat importé (source de référence) gagne aussi aujourd'hui ; purge des anciennes lignes doublées ; synchro périodique 15 min.
- **Calories sportives par MET (D5)** : table MET par type/vitesse, kcal nettes, règle ±20 % source/recalculé — le total tuile reflète la consolidation.
- **Lignes d'activités de l'accueil cliquables** vers la fiche activité ; repli « journée » quand la granularité horaire manque.

## Installation

1. Télécharger [Suivi-V0.2.3-debug.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V0.2.3-debug.apk)
2. L'ouvrir sur le téléphone (Android 9 / API 28 minimum) — s'installe par-dessus (versionCode 6)

## Contenu V0.2.3 (0.2.3-v0)

- **Accueil renommé « Activités »** : 4 tuiles Material You — Calories (détail BMR +
  activité), Pas, Distance, et **jours de sport dans la semaine** (lun→dim, hors
  marche et randonnée).
- **Synchronisation automatique Health Connect** au démarrage (60 jours d'agrégats +
  sessions), idempotente sans doublon ; bouton synchro + historique de synchro en
  haut à gauche de l'écran Activités.
- **Historique de synchro** filtrable : par type (pas, activité…), par journée, par
  source (applications écrivant dans Health Connect), provenance conservée sur
  chaque ligne.
- **Détail dynamique style Google Fit** pour Pas / Distance / Calories :
  chips Jour / Semaine / Mois / 3 mois / 6 mois / Année, flèches précédent/suivant,
  sélecteur de date, **drill-down au clic** (barre de semaine → jour, barre d'année →
  mois), **vue calendrier du mois**, totaux par journée / par mois sous les
  graphiques.
- **Vue Jour par demi-heure** (48 créneaux) + sources conservées sous le graphique :
  laps de pas utiles, sessions avec horaires début-fin, ligne marche du téléphone ;
  clic sur une session (hors marche) → **détail d'activité complet** (type Google
  Health : horaires, durée, distance, calories, pas, vitesse moyenne, source).
- **Menu latéral** (3 barres en haut à droite) : navigation + Réglages (Paramètres
  Health Connect, Sports suivis (bientôt), **Historique des déplacements (V1)**).
- **Architecture 2 couches de données** : couche import (Health Connect → Room) et
  couche résultat (consolidation pure, règles C1–C5) ; 89 tests unitaires domaine verts.

SHA-256 : `13988eb5a2bc55a858b8a6a40bbf5cdf3fd620632f1ac0268e72f6dc4d5cb50f`

## Versions précédentes

- [Suivi-V0.2.2-debug.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V0.2.2-debug.apk)
  — SHA-256 `c0cd1c00c47a55d2e56a3b6927339d025860746903b6e5500bef406a4b639233`
