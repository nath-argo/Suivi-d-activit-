# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.18-beta-build.apk (versionCode 31)

SHA-256 : `336b88e61b3bfcb9a99f5f57bc45cf8906bda273f1172e0a6ca204cfdddcf069`

Contenu du cycle (cause racine des tuiles disparues identifiée et corrigée) :

- **Tuiles indicateurs (pas, distance, calories) de retour, cause racine
  trouvée** : depuis V1.16, les tuiles portaient le modificateur
  `weight(1f, fill = false)` à l'intérieur d'une colonne scrollable. En
  Compose, un enfant pondéré d'une colonne scrollable reçoit l'espace
  *restant* — dès que la liste d'activités du jour dépasse la hauteur de
  l'écran (ou en paysage, fenêtre réduite, écran partagé), l'espace restant
  vaut 0 et les tuiles sont mesurées à **0 dp : invisibles**, alors que les
  données de la couche résultat étaient bien là (même source de données
  qu'en V0.2.9). Les tuiles ont de nouveau une **hauteur intrinsèque** :
  elles s'affichent toujours, quelle que soit la longueur de la liste ou la
  taille de la fenêtre.
- Aucun autre changement : listes par laps, graphes, navigation et synchro
  sont inchangés par rapport à la structure validée.

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='31' versionName='1.18-beta'
