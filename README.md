# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`.

## Téléchargement

Deux liens équivalents (fichier binaire identique) :

- `https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V1.20-beta-build.apk`
- `https://raw.githubusercontent.com/nath-argo/Suivi-d-activit-/apk/v0-poc/Suivi-V1.20-beta-build.apk`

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

 (versionCode 33)

SHA-256 : `ae8713cf0d59e18ac3a60dfa4b66f250e080af2fb62c1128f7c6a918d40accdc`

Contenu du cycle :

- **Édition des lignes d'activité** : chaque ligne (accueil, onglets Pas /

  Distance / Énergie) propose « Corriger » — heure de début, heure de fin,

  distance (format « 24,5 », vide = inchangée). L'app recalcule les kcal

  avec la formule ; correction persistée et réversible.

- **Formule de marche révisée (en attente de validation)** : net plafonné à

  1,0 kcal/km/kg × distance × poids (ex. 480 m / 30 min : 76 → 40,5 kcal).

- **Brut et net affichés** sur les lignes quand ils diffèrent ; les séances

  sans calorie active (ex. Google Fit « 196 total / 0 actif ») affichent un

  net déduit = brut − BMR × durée.

- Synchro et affichages V1.19 inchangés.

### Vérification

148 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='33' versionName='1.20-beta'
