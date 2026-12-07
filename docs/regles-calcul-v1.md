# Règles de calcul V1 — nettoyage, triage et calories (à valider ensemble)

Statut : **PROPOSITION — en attente de validation commune** (décision demandée par règle, cf. §7).

Ce document formalise, pour la V1, les règles de nettoyage/triage appliquées à la compilation des
données importées (CDC §4.2 D10, §4.3, §4.4) et les règles de calcul des calories par type
d'activité (CDC §3.2, D5, D6, D7). Chaque règle deviendra une fonction pure testée (JUnit) dans
`:domain` — aucune logique métier dans l'UI (CDC §0.3).

Constat de départ (CDC §2) : Health Connect ne reçoit pas d'enregistrements signés Decathlon ;
tout arrive agrégé sous provenance « Google ». D'où les deux choix actés :

1. **Triage en deux temps** : type d'enregistrement + métadonnées (nom de session, type
   d'exercice, présence GPS/FC, plages horaires), puis priorisation — la dataOrigin seule ne suffit pas.
2. **Recalcul de nos propres calories** à partir des données brutes (durée, distance, vitesse,
   fréquence cardiaque, poids) : les valeurs caloriques importées de Google Health / Google Fit /
   Google Coach servent de contrôle et de comparaison, jamais d'affichage direct.
   Exception envisagée : course à pied via Decathlon Coach dans un second temps (D5), sous réserve
   d'un écart < ±20 % avec notre recalcul.

---

## 1. Chaîne de traitement V1 (pipeline)

```
Import brut Health Connect (lecture seule)
   →  R1 triage par fiabilité (D10)            [1 valeur retenue par type × intervalle]
   →  R2 nettoyage (chevauchements, trous, aberrances, idempotence)
   →  R3 classification de l'activité (déclassement « Entraînement »)
   →  R4 choix du jeu de MET pour l'activité
   →  R5 recalcul calorique (formules pures : MET × poids × durée, BMR déduit)
   →  consolidation journalière (calories nettes/brutes/BMR, pas, distance)
   →  affichage (unité + badge de provenance systématique)
```

Invariants transverses (CDC §0.1) : synchro idempotente sans perte ni doublon ; types officiels
Health Connect uniquement ; provenance d'origine conservée même après triage ou correction ;
aucune addition naïve entre sources.

---

## 2. R1 — Hiérarchie de fiabilité par type de donnée (D10)

Principe : pour chaque type de donnée et chaque plage horaire, on identifie toutes les sources
disponibles, on les classe, on retient la plus fiable. Les sources écartées sont tracées (valeur,
source, raison — visible au détail de la donnée).

Hiérarchie par défaut (CDC §4.2), affinée par type :

| Type de donnée | Ordre de fiabilité (1 = retenu) | Justification |
|---|---|---|
| Distance (session sport) | 1. Trace GPS (ExerciseRoute) → 2. capteur dédié / montre → 3. podomètre téléphone → 4. estimation d'app | Le GPS mesure la trajectoire ; le podomètre l'estime par foulée |
| Pas | 1. podomètre du téléphone (comptage continu) → 2. montre/bracelet → 3. estimation d'app | Le podomètre matériel est la source primaire ; les apps re-publient souvent les mêmes pas |
| Calories d'activité | 1. **recalcul de l'app (R5)** → 2. valeur GPS d'une session fiable (D5, écart < ±20 %) → 3. valeur importée (contrôle uniquement) | Décision actée : on recalcule nous-mêmes |
| BMR | Toujours **calcul de l'app** (Katch-McArdle si % MG connu, sinon Mifflin-St Jeor) | Constante physiologique du profil, pas une « donnée » |
| Fréquence cardiaque | 1. capteur ceinture/montre → 2. estimation optique téléphone (rare) | Capteur dédié > estimation |
| Vitesse / puissance | 1. capteur dédié (cadence, puissance) → 2. dérivée distance/durée GPS → 3. dérivée podomètre | Même logique que la distance |
| Calories totales importées | Jamais affichées directement ; utilisées comme **repère d'écart** (seuils D5 et R2-4) | Double comptage systémique entre écosystèmes |

Règles de combinaison (CDC §4.2 point 4) : combiner des éléments de sources différentes uniquement
si pertinent (ex. distance GPS + FC d'une ceinture ; complétion d'un trou horaire par le
podomètre). Jamais la somme de deux mesures du même instant, jamais le double comptage d'un même
événement.

## 3. R2 — Nettoyage / triage à la compilation

Règles appliquées dans l'ordre, par type de donnée et fenêtre d'import :

| # | Règle | Détail |
|---|---|---|
| R2-1 | Idempotence | Clé d'unicité = (type, heure début, heure fin, dataOrigin). Ré-importer la même fenêtre ne crée ni doublon ni perte ; les lignes déjà présentes sont mises à jour, pas ajoutées. |
| R2-2 | Chevauchement intra-source | Deux enregistrements de la **même** source qui se chevauchent : on garde la couverture union, sans additionner la zone commune (les apps publient parfois des tranches qui se recouvrent). |
| R2-3 | Chevauchement inter-sources | Résolu par R1 : la source la plus fiable couvre l'intervalle ; l'autre est écartée et tracée. |
| R2-4 | Exclusion session (D4) | Les pas pendant une session Decathlon (recoupée via nom de session / horaires / type) sont **exclus** du total de marche du jour — pas de double comptage marche + session. |
| R2-5 | Trous | Un trou horaire dans le podomètre est complété par la source suivante de R1 ; si rien n'existe, le trou reste un zéro « sans donnée » (distinct d'un vrai 0 — cf. affichage). |
| R2-6 | Aberrances rejetées | Point écarté (non corrigé) si : vitesse hors 0–25 km/h pour une session pédestre/cycliste ; calories d'activité > 20 kcal/min (seuil §5.2) ; pas/jour > 40 000 ; durée négative ou > 24 h. |
| R2-7 | Cohérence foulée | Distance vs pas : foulée hors 0,3–1,0 m → la distance dérivée des pas est marquée « peu fiable » (baisse de rang dans R1 pour l'intervalle concerné). |
| R2-8 | Tracé des décisions | Chaque écart/correction est journalisé (valeur retenue, source, sources écartées, raison) et consultable au détail de la donnée (CDC §0.1, §4.2 point 5). |

Valeurs zéro : un jour sans donnée importée s'affiche « pas de donnée » (pas 0 kcal / 0 pas) tant
qu'aucune source ne couvre la période — un 0 affiché doit toujours être un 0 mesuré ou calculé.

## 4. R3 — Classification des activités

1. Type officiel de l'ExerciseSession si renseigné sérieusement ( RUNNING, WALKING, BIKING, HIKING…).
2. Sinon recoupement métadonnées : nom de session (Decathlon Coach / Outdoor / Kiprun Pacer),
   présence GPS, FC, vitesse moyenne → type probable, tracé.
3. Déclassement systématique des sessions « Entraînement » (label générique du Hub) vers le vrai
   type déduit des métadonnées (CDC §4.4).
4. Contrôle de cohérence : vitesse moyenne > 8 km/h classée « marche » → propose reclassification
   course (alerte non bloquante, §5.2).

## 5. R4 — Règles MET par type d'activité

Formule générique (CDC §3.2) : **calories brutes = MET × poids(kg) × durée(h)** ; calories nettes
= brutes − BMR × durée. Le poids utilisé est celui **à la date de l'activité** (recalcul
rétroactif si un poids passé est corrigé).

### 5.1 Marche (déjà codée, MetTable) — intervalles demi-ouverts

| Vitesse | MET |
|---|---|
| < 3 km/h | 2,4 |
| 3–4 km/h | 2,8 |
| 4–5 km/h | 3,3 |
| 5–6 km/h | 4,0 |
| 6–6,5 km/h | 4,8 |
| > 6,5 km/h (marche rapide) | 5,5 *(proposition à valider)* |

Contrôle intégré conservé : ≈ 0,5 kcal/km/kg net à 5 km/h ; calibration automatique du jeu de MET
si écart systématique (CDC §3.2).

**Application v1.0 (R5 marcherie — acté)** : les calories d'activité affichées sont recalculées
par l'app, jamais lues directement dans `ActiveCaloriesBurned`. Constat v0.2.9 sur appareil :
Google Fit publie dans Santé Connect des calories actives gravement sous-estimées
(21 km de marche → 192 kcal au lieu de ~970 attendus au repère 0,5 kcal/km/kg). Règle codée :

- marche du jour = `WalkingCalories.dayWalk(distanceMarche, poids, BMR/h)` — distance de la
  source de référence moins les distances des sessions sportives (D4) ; vitesse supposée
  4,5 km/h au niveau journalier (durée réelle inconnue) ; MET par la table §5.1 ;
  net = MET × poids × durée − BMR × durée, ≥ 0 ;
- sans distance mesurée (0 km importé) : distance dérivée des pas (foulée 0,413 × taille) ;
- sessions non sportives sans distance (yoga…) : calories source ajoutées telles quelles ;
- **repli uniquement** (poids ou distance inconnus) : valeur `ActiveCaloriesBurned` importée,
  qui reste en base comme contrôle de comparaison ;
- la vue Jour détaille la même règle par lap (`WalkingCalories.netLap`, vitesse réelle du lap).

### 5.2 Course à pied (proposition, référentiel Compendium of Physical Activities)

| Vitesse | Allure | MET |
|---|---|---|
| 6,5–8 km/h | ≥ 8:30 min/km | 8,0 |
| 8–9,7 km/h | 7:30–6:10 | 8,3 |
| 9,7–11,3 km/h | 6:10–5:18 | 9,8 |
| 11,3–12,9 km/h | 5:18–4:39 | 10,5 |
| 12,9–14,5 km/h | 4:39–4:08 | 11,8 |
| > 14,5 km/h | < 4:08 | 12,8 |

Variantes prévues : trail (ajustement +15 % si D+ significatif issu du GPS, à calibrer) ;
tapis roulant = table standard. Second temps possible (D5) : calories Decathlon Coach conservées
si écart < ±20 % avec le recalcul, sinon recalcul.

### 5.3 Vélo (proposition)

| Vitesse | MET |
|---|---|
| < 16 km/h (loisir) | 4,0–6,8 selon effort ressenti |
| 16–19 km/h | 6,8 |
| 19–22,5 km/h | 8,0 |
| 22,5–25,7 km/h | 10,0 |
| 25,7–30,6 km/h | 12,0 |

### 5.4 Autres (proposition, valeurs par défaut ajustables dans l'app)

| Activité | MET | Référence |
|---|---|---|
| Randonnée / marche en terrain | 6,0 | Compendium « hiking cross country » |
| Musculation (D6) | **3,7** défaut, ajustable 3,5–6,0 ; calories Decathlon ignorées | CDC §3.2, D6 |
| VTT / gravel | 8,0 | Compendium « mountain biking » |
| Natation | 6,0–9,8 selon nage | Compendium |
| Football / sport collectif | 7,0–10,0 | Compendium |
| Session générique sans métadonnées | Estimée par la vitesse si disponible, sinon 3,5 (effort modéré, sous-estimation préférée) | CDC §4.3 |

Règle transverse : en cas de doute, **légère sous-estimation préférée** (CDC §4.3) ; chaque MET
défaut est consultable/modifiable dans l'app (réglages, CDC §4.2 dernier point).

## 6. R5 — Recalcul des calories (politique V1)

1. Entrées brutes : durée de session/intervalle, distance (source R1), vitesse moyenne/segments,
   FC si disponible, poids à la date.
2. Marche quotidienne : calcul segmenté existant (segments 5 min / 500 m / 250 m selon fiabilité,
   MetTable) — inchangé.
3. Sessions sportives : MET par type (R4) × poids × durée → calories brutes ; nettes = brutes −
   BMR × durée (BMR Katch-McArdle prioritaire, sinon Mifflin-St Jeor).
4. Calories importées (Google Health/Fit/Coach) : comparées au recalcul pour contrôle d'écart ;
   jamais affichées comme valeur principale. Affichage éventuel en « valeur d'origine » dans le
   détail, toujours avec badge de provenance.
5. Cas particulier course (D5, second temps) : si l'écart Decathlon vs recalcul < ±20 %, valeur
   Decathlon conservée et affichée (provenance explicite) ; sinon recalcul de l'app.
6. Toutes les formules = fonctions pures dans `:domain`, tests chiffrés JUnit (CDC §0.3, D7).

## 7. Points à valider ensemble (décisions demandées)

| # | Question | Option A | Option B |
|---|---|---|---|
| Q1 | MET marche > 6,5 km/h | 5,5 (proposé) | autre valeur |
| Q2 | Seuil de reclassification marche→course | 8 km/h (seuil alerte §5.2) | seuil plus bas (7,2 km/h ≈ course lente) |
| Q3 | Trail : +15 % MET si D+ GPS | oui, si dénivelé fiable | table trail dédiée |
| Q4 | Calories importées affichées | uniquement au détail comme « valeur d'origine » | jamais affichées |
| Q5 | Natation / sports collectifs | valeurs par défaut du tableau 5.4 | laissées à l'ajustement manuel |
| Q6 | Trou horaire « sans donnée » vs 0 mesuré | distinction affichée (proposé R2) | simple 0 |

Un « OK » par ligne (ou un ajustement) suffit ; les règles validées seront codées en fonctions
pures testées dans `:domain` avec tests chiffrés, comme les formules V0 déjà en place (63 tests).
