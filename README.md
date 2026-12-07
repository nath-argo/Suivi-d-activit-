# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.13-beta-build.apk (versionCode 26)

SHA-256 : `0374cd149e267d4a3da3b52437aace76e205bedbbf56a6f110ed0f6aab93c21a`

Contenu du cycle (faux problème de synchro + listes par laps + navigation) :

- **Faux « problème de synchro » corrigé** : la synchro était bloquée parce
  que les 18 permissions Santé Connect étaient toutes exigées ; certains
  appareils n'exposent pas tous les types comme accorderables séparément
  (ex. calories actives absentes de la page Activité). La synchro n'est plus
  bloquée que par les 5 permissions essentielles (pas, distance, exercice,
  calories totales, BMR) ; les 18 restent demandées. Les calories actives
  sont lues en optionnel, avec repli total − basal. **C'est ce blocage qui
  vidait les listes d'activités** (aucune session importée).
- **Listes par laps restaurées** (style V0.2.8) : onglet Pas = une ligne par
  lap de temps, séparée par un trait, horaires + pas seulement ; chaque lap
  rattaché à une séance ouvre sa fiche au clic. Distance / Calories = lignes
  de séances + « Marche quotidienne », total du jour en tête. Accueil :
  liste du plus récent au plus ancien avec horaires, durée, kcal, pas /
  distance / vitesse moy.
- **Geste retour** : ferme le menu latéral s'il est ouvert ; depuis Données
  corporelles, revient sur Activités.
- **Adaptatif** : les deux volets (indicateurs à gauche, activités à droite)
  sont réservés aux fenêtres ≥ 840 dp ; entre 600 et 840 dp la colonne
  unique est conservée (redimensionnement plus stable).

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='26' versionName='1.13-beta'
