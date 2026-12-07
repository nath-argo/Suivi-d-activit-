# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`.

## Téléchargement

Deux liens équivalents (fichier binaire identique) :

- `https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V1.18-beta-build.apk`
- `https://raw.githubusercontent.com/nath-argo/Suivi-d-activit-/apk/v0-poc/Suivi-V1.18-beta-build.apk`

## « Problème lors de l'analyse du package »

Message **normal et attendu** de Play Protect / Chrome pour tout APK installé
hors Play Store (l'app est signée d'un certificat de développement, non
référencée par Google). Il n'indique pas un fichier corrompu : le SHA-256
ci-dessous permet de vérifier l'intégrité.

Procédure qui fonctionne :

1. Télécharger l'APK (les deux liens ci-dessus ; si Chrome bloque le
   téléchargement, appuyer sur « Télécharger quand même » ou utiliser
   l'autre lien / un autre navigateur).
2. Ouvrir le fichier depuis l'application **Fichiers** (Téléchargements).
3. À l'avertissement Play Protect : « Plus de détails » → « Installer
   quand même ». L'analyse se termine et le message disparaît ensuite
   de lui-même.
4. Mise à jour depuis une version précédente : installer par-dessus,
   sans désinstaller (signature inchangée depuis V0).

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

145 tests unitaires verts · `apksigner verify` OK · `zipalign -c 4` OK ·
signature identique aux versions précédentes (mise à jour sans désinstallation) ·
`aapt2 dump badging` : versionCode='31' versionName='1.18-beta'
