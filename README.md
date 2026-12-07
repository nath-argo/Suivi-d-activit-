# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.7-beta-build.apk (versionCode 20)

SHA-256 : `c2126de9e7bf07a607da294217f969cc7b5577e6592fe117c6a6f3a892ae5bbe`

Contenu du cycle :

- **Logo de l'app** : cœur agrandi avec éclair (couleur du fond, effet découpé),
  fond adaptatif jour/nuit, monochrome Material You conservé.
- **Tuiles indicateurs** : double cercle intérieur supprimé ; l'anneau continue
  de s'enrouler au-delà de l'objectif (tour complet + reliquat visible au 2ᵉ tour).
- **Détail du jour** : la carte « Détail de la journée » affiche désormais son
  état vide quand il n'y a rien à lister, et liste les laps de marche
  (horaires, pas, distance, kcal nettes) pour les calories et la distance,
  en cohérence avec les barres du graphique.
- **Santé Connect** : ouverture des réglages via l'action officielle du SDK
  (le bouton/entrée de menu ouvre réellement l'app Santé Connect).

### Vérification
`apksigner verify` OK · `aapt2 dump badging` : versionCode='20' versionName='1.7-beta'
