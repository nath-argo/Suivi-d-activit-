# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`.

## Téléchargement

Deux liens équivalents (fichier binaire identique) :

- `https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V1.19-beta-build.apk`
- `https://raw.githubusercontent.com/nath-argo/Suivi-d-activit-/apk/v0-poc/Suivi-V1.19-beta-build.apk`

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

## Suivi-V1.19-beta-build.apk (versionCode 32)

SHA-256 : `60cec0d3a22806804b47c8de6b7aa84eba30cf45f4e75f8a3408e55711bf8499`

Contenu du cycle :

- **Fin de la « synchro en boucle »** : l'indicateur de rafraîchissement n'est
  visible que pour un tirage vers le bas initié par l'utilisateur. Les
  synchros automatiques (démarrage, puis toutes les 15 min) continuent
  d'alimenter les données en silence ; les synchros redondantes à
  l'ouverture des pages (onglet Synchro, écran d'accueil) sont supprimées.
- **Chiffres dans les anneaux** : décimales adaptatives pour la distance
  (2 décimales sous 10 km, 1 au-delà, 0 au-delà de 100 km) et repli
  typographique renforcé — la valeur ne sort plus jamais du cercle.
- Calculs inchangés (le modèle calories est expliqué dans la PR ; toute
  modification attend ton go).

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='32' versionName='1.19-beta'
