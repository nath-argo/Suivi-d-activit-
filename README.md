# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.10-beta-build.apk (versionCode 23)

SHA-256 : `d05913e57009455119a1afd089d94be758373b6ef1a972ee8832c7d9b794e8e0`

Contenu du cycle (retour à l'état validé pour les graphes et les listes) :

- **Graphes et listes du jour restaurés à l'état exact V1.4** : laps de pas
  détaillés (horaires, pas, km, kcal nettes) pour l'onglet Pas ; séances
  (« Marche quotidienne » incluse) avec horaires début–fin et valeur pour
  distance et calories ; total du jour en bas des listes. Barres horaires
  de 30 min construites depuis les enregistrements des sources.
- Conservé de V1.8/V1.9 : compteur du jour rafraîchi périodiquement (3 min)
  avec garde anti-écrasement (un agrégat vide ne remet plus le compteur à
  zéro) ; synchro sans silence (raison affichée si ignorée, délai maximal
  60 s) ; tuiles sans double cercle avec enroulement continu au dépassement
  d'objectif ; logo cœur + éclair adaptatif (jour/nuit) ; ouverture de
  Santé Connect via l'action officielle du SDK.

### Vérification

139 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='23' versionName='1.10-beta'
