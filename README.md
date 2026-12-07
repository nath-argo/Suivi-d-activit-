# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.17-beta-build.apk (versionCode 30)

SHA-256 : `c3dd48fb1e3e77a429e2a65ee4b4f9e8d53c41f6df36f97a3cb008a2c73a88cc`

Contenu du cycle (régression V1.16 corrigée) :

- **Indicateurs (pas, distance, calories) restaurés sur l'accueil** : depuis
  V1.16, l'émission de tout l'état de l'accueil était bloquée derrière la
  lecture de la timeline Santé Connect (appel lent ou suspendu = tuiles
  jamais mises à jour). La timeline est désormais **découplée** (valeur
  initiale null, timeout 5 s) : les tuiles, leurs anneaux et leurs pages
  dédiées s'affichent immédiatement, sans dépendre de la lecture HC.
- **Blindage de la liste du jour** : en cas de cas limite de parsing des
  laps, repli automatique sur le recap + les séances seules (journalisé),
  la liste ne peut plus casser l'écran d'accueil.
- La structure validée en V1.16 est conservée : « Marche quotidienne total »
  en tête, puis laps de marche et séances ligne par ligne, du plus récent au
  plus ancien, sans chevauchement ; pas réservés à la famille marche.

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='30' versionName='1.17-beta'
## Suivi-V1.16-beta-build.apk (versionCode 29)

SHA-256 : `a05c117e24223f665c5aedf6fb5cadcd049748bd9808c3e0ad893e8e4b13a871`

Contenu du cycle (accueil sans doublon + pas réservés à la marche) :

- **Liste « Activités » (accueil) restructurée, zéro doublon** :
  1. **« Marche quotidienne total »** en tête (recap : pas, distance, kcal de
     tous les laps de marche, couche résultat) ;
  2. puis **chaque activité ligne par ligne**, du plus récent au plus ancien :
     **laps de marche** (début-fin, pas, kcal, distance) et **séances
     importées** (nom de l'entraînement s'il existe, début-fin, kcal,
     distance) ; un lap couvert par une séance n'est **jamais répété** —
     aucune superposition d'horaire.
- **Le pas réservé à la famille marche** (marche, randonnée) dans toutes les
  listes et fiches : pour musculation, course, vélo… la ligne porte kcal,
  distance, horaires — le comptage de pas doublonnant le podomètre n'est plus
  affiché.
- **Onglets de détail alignés** : un lap couvert par n'importe quelle séance
  n'est plus répété ; la séance porteuse représente sa période (Pas inclut
  toute séance avec des pas, Énergie toutes les séances, Distance les km).

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='29' versionName='1.16-beta'
## Suivi-V1.15-beta-build.apk (versionCode 28)

SHA-256 : `b678a3e8eb2c28f1e0f51efc0392cc6ff89d06a1c4a35dbae3388039b1073a31`

Contenu du cycle (listes exhaustives + pull-to-refresh + fiches) :

- **Chaque donnée compilée conservée a sa ligne** (onglets de détail, du plus
  récent au plus ancien) : en **Énergie**, les kcal nettes de chaque lap de
  marche apparaissent sous les séances ; en **Distance**, les km de chaque lap
  de marche apparaissent aussi ; en **Pas**, tous les laps (même quelques pas).
- **Tirer vers le bas pour actualiser** restauré sur la page Activités :
  l'accueil utilise désormais le composant partagé identique aux autres pages.
- **Fiche d'activité** : les pas ne sont plus affichés pour les entraînements
  hors marche/randonnée (comptage doublonnant le podomètre, moins fiable que
  distance/vitesse) ; distance, calories, vitesse et allure restent affichés.

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='28' versionName='1.15-beta'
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
