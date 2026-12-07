# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.14-beta-build.apk (versionCode 27)

SHA-256 : `331716f4df92e8341d6f3204527c6978a5c2abaf1d34905f2acc2dcb16fadf55`

Contenu du cycle (listes fusionnées + navigation + semaines + icône) :

- **Onglet Pas** : suppression de la ligne « Marche quotidienne » de fin de
  liste (le total est déjà en tête) ; la liste fusionne **séances sportives et
  laps de marche quotidienne**, du **plus récent au plus ancien**, une ligne
  par entrée séparée par un trait, valeur seule (pas), clic → fiche d'activité.
- **Onglet Énergie** : ligne de référence en tête « Métabolisme de base
  (00:00 → heure actuelle) » avec la valeur calculée ; puis **toutes** les
  activités du jour par ligne (kcal), séparées, cliquables.
- **Onglet Distance** : ligne de référence « Marche du quotidien, hors
  séances » (distance mesurée sinon estimée par la foulée), puis activités
  par ligne en **km seulement**, cliquables.
- **Accueil** : tuile **Pas à gauche** (1ʳᵉ position) ; **point-curseur sur
  l'anneau de progression** à la position actuelle (couleur de la tuile ;
  couleur du contenu quand l'objectif est dépassé).
- **Retour depuis une fiche d'activité** → page d'origine (accueil → accueil,
  calories → calories, synchro → synchro) : navigation en pile simple, sans
  réinitialisation de la pile.
- **Sport cette semaine** : flèches ← / → pour naviguer vers les semaines
  précédentes (le futur est désactivé), libellé « Semaine du d MMM au d MMM » ;
  bouton « **Tous les entraînements** » ouvrant la liste complète des séances
  sportives (récent → ancien), avec filtre « Inclure la marche » qui se
  réinitialise à chaque fermeture de l'écran.
- **Fond de l'icône** : blanc en mode clair, gris très sombre en mode sombre.

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='27' versionName='1.14-beta'
