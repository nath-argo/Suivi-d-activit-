# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.12-beta-build.apk (versionCode 25)

SHA-256 : `089bf619c30983c96654e3598e971e9a338af9562007acca906c81e52c9a956e`

Contenu du cycle (listes d'activités du jour) :

- **Accueil** : la carte « Activités du jour » liste les activités du plus
  récent au plus ancien ; chaque ligne affiche les horaires début–fin, la
  durée, les calories, puis les pas, la distance et la vitesse moyenne si
  applicables. Clic sur une séance → fiche d'activité complète.
- **Onglets détail (Pas, Distance, Calories)** : total du jour en tête de
  liste, puis une valeur seule par ligne (horaires + valeur). Les autres
  données (distance, kcal, vitesse, provenance) sont visibles uniquement
  dans la fiche d'activité, ouverte au clic. Onglet Pas : séances contenant
  des pas + laps libres de la marche du quotidien (horaires + pas).
- Conservé : graphes horaires 30 min au-dessus des listes, déverrouillage
  du compteur du jour (fenêtre de fraîcheur D10, V1.11), synchro sans
  silence, tuiles à double anneau avec enroulement continu.

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='25' versionName='1.12-beta'
