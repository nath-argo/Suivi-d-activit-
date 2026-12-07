# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`.

## Téléchargement

Deux liens équivalents (fichier binaire identique) :

- `https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V1.21-beta-build.apk`
- `https://raw.githubusercontent.com/nath-argo/Suivi-d-activit-/apk/v0-poc/Suivi-V1.21-beta-build.apk`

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

## Suivi-V1.21-beta-build.apk (versionCode 34)

SHA-256 : `969933a8646a4adaecce39c4e84164c3073f0e8f877f8c150ba35e8ebfc69fd8`

Contenu du cycle :

- **Déduplication des séances importées** : une même activité écrite par
  plusieurs applications (téléphone, Google Fit, Google Health…) n'apparaît
  plus en duplicata dans les listes — une seule séance par événement, la plus
  longue puis la plus fiable selon la hiérarchie des sources. Jamais de
  fusion de valeurs ; le journal de synchro conserve tout le brut.
- **Correction dans la fiche d'activité** : chaque ligne (séances et laps de
  marche du quotidien) est cliquable vers sa fiche ; le « Corriger » (heure
  début/fin, distance) y vit. Les lignes des indicateurs (calories, distance,
  pas) reflètent les valeurs corrigées et les kcal recalculées ; correction
  persistée et réversible.
- Formule de marche R5.1 (plafond 1,0 kcal/km/kg) inchangée, en attente de
  validation.

### Vérification

154 tests unitaires verts (dont 6 nouveaux sur la déduplication) ·
`apksigner verify` OK · `aapt2 dump badging` : versionCode='34'
versionName='1.21-beta' · `zipalign -c 4` OK
