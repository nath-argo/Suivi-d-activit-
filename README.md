# Suivi d'activité & Calorie Tracker

Application Android de suivi d'activité et de calories (style Google Fit), interconnectée avec
Health Connect, Google Health et l'écosystème Decathlon. Écrite en Kotlin natif (Jetpack Compose).

## Documentation

- [Cahier des charges intégral (v2.0)](docs/cahier-des-charges.md) — organisé par versions
  V0 (socle téléphone) → V1 (import, triage multi-sources, correction) → V2 (interface détaillée
  et édition) → V3 (publication Health Connect, déduplication, musculation) → V4+ (phase 2).
- [Plan de construction](docs/plan-livrables.md) — livrables 1 à 10, version et statut.

## Principes

- Fiabilité : synchro idempotente, jamais de perte ni de double comptage (D10 : triage par
  fiabilité, pas d'addition naïve des sources).
- Formats : types officiels Health Connect, provenance toujours conservée.
- Qualité : formules testées, code en couches, données toujours traçables.
