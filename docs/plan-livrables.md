# Plan de construction — livrables

Ordre et statut (CDC : docs/cahier-des-charges.md, sections versions et §8).

| # | Livrable | Contenu | Version | Statut |
|---|----------|---------|---------|--------|
| 1 | Fondations | Projet Kotlin/Compose, permissions, écran Sources (cartographie des provenances, formats, sessions) + test de fusion des pas (D8/D10) | V0 + V1 | En cours — V0 (POC téléphone) livrée, V1 (écran Sources + test de fusion) à faire |
| 2 | Poids | Lecture, historique, saisie → écriture HC | V0/V3 | À faire |
| 3 | BMR | Profil + Katch-McArdle / Mifflin-St Jeor | V0 | À faire |
| 4 | Marche corrigée segmentée | Segments 5 min / 500 m / 250 m, MET par vitesse, calibration, édition + alertes | V0 | À faire |
| 5 | UI Google Fit-style | Périodes jour/semaine/mois/année, tuiles Calories/Distance/Pas, badges provenance, courbes poids/composition | V2 | À faire |
| 6 | Activités & classification | Déclassement « Entraînement » Hub, historique sport filtrable | V1/V2 | À faire |
| 7 | Déduplication | Anti double comptage (complète D10) | V3 | À faire |
| 8 | Musculation | MET ajustable (3,5–6,0, défaut 3,7), calories Decathlon ignorées | V0/V3 | À faire |
| 9 | Publication HC complète | D8 + file de validation + export CSV | V3 | À faire |
| 10 | Cartes & données GPS | Import tracés (ExerciseRoute), carte détail d'activité, carte du jour, OSM (osmdroid) / CoMaps (D11), optimisation batterie | V3 (avançable V2) | À faire |
| 11 | Phase 2 | Charge hebdo/mensuelle par filtre, appareils connectés (bracelet, montre sport) | V4+ | À faire |

Exigences transversales pour chaque livrable (CDC §0) : synchro fiable et idempotente, formats
Health Connect officiels, formules testées (JUnit), code en couches data/domain/ui avec Hilt,
UI avec unités et provenance visibles.

Chaque livrable est livré sur une branche dédiée avec une pull request.
