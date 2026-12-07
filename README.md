# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.8-beta-build.apk (versionCode 21)

SHA-256 : `ff637f86f43d0e259c88272fc9db2f1a619fc80297d45a4759dc049c34d8241c`

Contenu du cycle :

- **Retour aux graphes et détails de la version de base** (la refonte V1.6
  donnait des valeurs fausses) : barres horaires simples, laps de pas et de
  distance par source, laps de calories, avec l'activité correspondante.
- Corrections conservées de V1.7 : logo (cœur + éclair, fond adaptatif
  jour/nuit), tuiles sans double cercle avec anneau continu au dépassement
  d'objectif, ouverture des réglages Santé Connect via l'action officielle du
  SDK, état vide de la carte « Détail de la journée » corrigé.

### Vérification
`apksigner verify` OK · `aapt2 dump badging` : versionCode='21' versionName='1.8-beta'
