# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.9-beta-build.apk (versionCode 22)

SHA-256 : `938affb200d1eb9f362062db3d36fce0132eda70d8ec5a35cfc45659274d28b3`

Contenu du cycle (debug + audit complet : données, graphiques, sync, Material You, UI adaptative) :

- **Compteur du jour qui ne s'actualisait plus** : cause trouvée — la priorité
  à la source de référence (D10) figeait la ligne du jour jusqu'à la prochaine
  synchro. Ajout d'un rafraîchissement périodique depuis Health Connect
  (3 min) et protection : un agrégat vide ne remet plus le compteur à zéro.
- **Listes du jour unifiées** (Pas, Distance, Calories) : total journalier en
  tête, puis une ligne par activité (heure début–fin + la valeur seule) ;
  toutes les autres valeurs sont visibles au clic dans le détail de
  l'activité. Les laps de pas sont rattachés à l'activité qui les recouvre
  (nom de l'activité + ouverture de son détail au clic).
- **Boutons de synchronisation** : plus de silence — si la synchro est
  ignorée, la raison s'affiche (permissions incomplètes N/M ou indisponibilité
  Santé Connect) ; délai maximal de 60 s pour qu'un appel bloqué ne rende plus
  tous les boutons muets.
- Conservé : graphes/détails de la version de base, logo cœur + éclair
  adaptatif, tuiles sans double cercle avec enroulement continu, ouverture
  Santé Connect via l'action officielle du SDK.

### Vérification
139 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='22' versionName='1.9-beta'
