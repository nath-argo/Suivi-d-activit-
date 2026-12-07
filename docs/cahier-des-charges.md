# Cahier des charges — Suivi d'activité & Calorie Tracker (v2.1, réorganisé par versions)

Application Android de suivi d'activité et de calories, dans l'esprit de Google Fit/Health,
interconnectée avec Health Connect, Google Health et l'écosystème Decathlon (Hub, Coach,
Kiprun Pacer, Outdoor). Document autoporteur destiné à guider le développement de bout en bout.

Organisation : une section par version (V0, V1, V2, V3, V4+), précédée des principes transversaux
et du flux de données réel. Les décisions actées sont numérotées D1 à D11.

---

## 0. Principes transversaux (exigences de qualité, toutes versions)

Ces exigences s'appliquent à chaque version et à chaque livrable. Elles ont priorité sur la vitesse.

### 0.1 Fiabilité de la synchro
- La synchro ne doit jamais perdre ni doubler une donnée : file d'attente locale persistante,
  relance avec backoff exponentiel, gestion explicite de chaque code d'erreur Health Connect.
- Toutes les opérations de lecture/écriture sont idempotentes (clé = type de donnée + intervalle
  horaire + source). Une interruption ou un redémarrage ne crée ni doublon ni trou.
- Chaque erreur de synchro est visible dans l'app (écran Sources/diagnostics), jamais silencieuse.

### 0.2 Compatibilité Health Connect
- Utiliser exclusivement les types officiels du SDK : Steps, Distance, TotalCaloriesBurned,
  ActiveCaloriesBurned, BasalMetabolicRate, Weight, BodyFat, LeanBodyMass, ExerciseSession,
  ExerciseRoute (tracé GPS d'une session), HeartRate, HeartRateVariability, Speed, Vo2Max,
  RestingHeartRate.
- Unités SI, horaires en UTC avec offset, metadata complète (dataOrigin, horaires de la mesure).
- La provenance d'origine est toujours conservée en base locale, même après triage ou correction.

### 0.3 Code maintenable et débogable
- Kotlin, séparation data / domain / ui ; un package (ou module) par bloc fonctionnel ;
  injection de dépendances (Hilt) ; pattern repository pour chaque source de données.
- Chaque formule de calcul est une fonction pure, isolée, couverte par des tests unitaires avec
  cas chiffrés (JUnit) : BMR, MET, marche segmentée, corrections, alertes de cohérence.
- Journalisation structurée (niveau debug activable), nommage explicite, règles métier commentées.
- Aucune logique métier dans les composants UI.

### 0.4 Interface compréhensible
- Aucun chiffre affiché sans unité ni badge de provenance (app/appareil d'origine).
- Libellés clairs, navigation prévisible, mêmes codes couleur pour une même donnée.
- Tout écran est utilisable sans documentation ; les alertes expliquent pourquoi, sans bloquer.

---

## 1. Stack & architecture (D1, D2)

- **D1 — Stack** : Kotlin natif + Jetpack Compose + Health Connect SDK
  (androidx.health.connect:connect-client), minSdk 28.
- **D2 — Architecture « B + publication »** : centre d'analyse indépendant du reste de l'app ;
  Google/Decathlon sont des entrants via Health Connect ; l'app calcule ses propres valeurs et,
  à partir de V3, publie ses valeurs corrigées dans Health Connect.

## 2. Flux de données réel (constaté, à revalider à l'écran Sources)

Chaîne réelle : Decathlon Coach / Outdoor / Kiprun Pacer → **Decathlon Hub** → **Google** → Health Connect.
Malgré la synchro, HC ne reçoit pas d'enregistrements signés Decathlon : tout arrive agrégé sous
provenance Google.

**Observation confirmée (déc. 2026)** : Decathlon Hub n'écrit **pas** directement dans Health
Connect ; il n'interagit qu'avec Google Health / Google Fit. Voir docs/observations-sources.md.

Conséquences :
- La priorité par dataOrigin seule ne suffit pas. Triage en deux temps : type d'enregistrement +
  métadonnées (nom de session, type d'exercice, présence GPS/fréquence cardiaque, plages horaires),
  puis priorisation.
- HC et Google sont traités comme un seul flux « écosystème Google » ; l'origine réelle est devinée
  par recoupements (ex. session nommée par Outdoor, type rando, GPS → « Decathlon Outdoor probable »).
- L'écran Sources cartographie précisément quelles provenances écrivent quoi, à quels formats, avec
  quels noms/types de sessions. Les observations réelles sur le téléphone servent à coder les règles
  de triage — pas d'hypothèse.

---

## 3. V0 — Socle téléphone (sans aucun import)

Objectif : une application utile seule, uniquement avec les données du téléphone et le profil.

### 3.1 Permissions et données
- Permissions Android : activité physique (reconnaissance d'activité), position, capteurs corps.
- Données produites : pas, distance, durée d'activité, détection marche/course.

### 3.2 Calories (D3, D7)
Trois valeurs calculées et toutes affichées : métabolisme de base (BMR), activité brute, activité nette.

- **BMR** : si un % de masse grasse est connu (saisi), formule Katch-McArdle prioritaire :
  370 + 21.6 × masse maigre ; sinon Mifflin-St Jeor (poids, taille, âge, sexe).
- Toutes les formules d'activité utilisent le **poids à la date de l'activité** : si un poids passé
  est saisi/corrigé, les calories de la période correspondante se recalculent rétroactivement.
- Composition (% MG, masse maigre) exploitée dès qu'elle est indiquée, sinon ignorée silencieusement.
- **Marche — calcul segmenté** : segments de 5 minutes par défaut ; 500 m quand la distance est
  fiable (GPS) ; 250 m si la vitesse varie fortement (écart-type > 30 %).
  MET brut par vitesse : < 3 km/h → 2,4 ; 3–4 → 2,8 ; 4–5 → 3,3 ; 5–6 → 4,0 ; 6–6,5 → 4,8.
  Calories nettes du segment = MET × poids × durée − BMR × durée ; somme = total de la sortie.
  Contrôle intégré : total proche du repère ≈ 0,5 kcal/km/kg net à 5 km/h (calibration automatique
  du jeu de MET si écart systématique).
- **Musculation (D6)** : brut = MET × poids × durée, MET défaut 3,7 (ajustable 3,5–6,0),
  ≈ 140 kcal/30 min brut à 75 kg.

### 3.3 Interface (basique, style Google Fit)
- Écran Accueil : tuiles Pas / Distance / Calories (brut, net, BMR).
- Écran Profil : poids, taille, âge, sexe, % MG optionnel.
- Pas de lecture Health Connect, pas d'écriture, pas d'import : le socle de calcul doit être
  validé (tests chiffrés) avant toute connexion.

---

## 4. V1 — Import, triage multi-sources et correction (lecture seule)

Objectif : voir l'écosystème Google/Decathlon dans l'application, avec des données corrigées.

### 4.1 Connexions
- Health Connect et Google Health en lecture seule.
- Import des activités (y compris Decathlon Coach si labellisé autrement que « Entraînement »).

### 4.2 D10 — Triage multi-sources (règle centrale, remplace toute somme naïve)
Les données de Google Health, Google Fit, du téléphone (appareil) et des applications ne sont
**jamais additionnées telles quelles**.

Pour chaque type de donnée et chaque plage horaire :
1. Identifier toutes les sources disponibles pour ce type et cet intervalle.
2. Les classer par fiabilité selon une hiérarchie explicite, par défaut :
   GPS (session avec trace) > capteur dédié / montre > podomètre du téléphone > estimation d'app.
   La hiérarchie peut être affinée par type (ex. fréquence cardiaque : capteur > estimation).
3. Retenir la source la plus fiable comme valeur de référence.
4. Combiner des éléments de sources différentes uniquement si pertinent (ex. distance GPS +
   fréquence cardiaque d'un capteur, complétion d'un trou horaire), sans jamais sommer deux
   mesures du même instant ni double-compter un même événement.
5. Tracer la décision : valeur retenue, source, sources écartées, raison (visible au détail
   de la donnée).

Ces règles de fiabilité sont codées à partir des observations réelles de l'écran Sources,
pas d'hypothèses, et restent consultables/modifiables dans l'app.

### 4.3 Correction
- Objectif : être au plus proche de la réalité, avec **légère sous-estimation préférée** en cas
  de doute, mais toujours cohérent (pas de corrections qui rendent les données incohérentes).
- Priorité : distance parcourue et calories (base et activité).

### 4.4 Classification des activités
- Déclassement des sessions « Entraînement » (Hub) vers le vrai type d'activité.
- **D4** : les pas pendant une session Decathlon sont exclus du total de marche du jour.
- **D5** : calories GPS (course, rando) : valeur Decathlon conservée sauf écart > ±20 % → recalcul.

### 4.5 Détails d'activité (format Health Connect)
- Vitesse moyenne, vitesse min-max, allure, fréquence cardiaque (graphique), VO2max si disponible.
- Les données GPS des activités (tracé ExerciseRoute) sont importées et stockées dès V1 ;
  leur affichage cartographique arrive en V3 (cf. §6.3), avançable en V2 selon l'avancement.

### 4.6 Écran Sources (livrable 1 renforcé)
- Cartographie des provenances (qui écrit quoi, formats, noms/types de sessions).
- Test empirique de fusion des intervalles de pas : vérifier si Health Connect/Google additionne
  ou fusionne des enregistrements qui se chevauchent ; le résultat décide de la stratégie
  d'écriture de V3 (pas complets vs deltas).

---

## 5. V2 — Interface détaillée et édition manuelle

### 5.1 Navigation et affichage (D9)
- Navigation par période sur toutes les données : Jour (par heure) / Semaine (par jour) /
  Mois (par jour ou semaine) / Année (par mois).
- Tuiles Calories / Distance / Pas, dépliables :
  - Calories : répartition BMR + Activité (détail par sport/activité), provenance de chaque composante ;
  - Distance : par activité (marche, course, rando…) + provenance (GPS, téléphone, Google) ;
  - badge de provenance systématique sur chaque donnée affichée.
- Évolution poids et données corporelles : courbes (jour → année), moyenne glissante 7 j,
  plage cible, % MG et masse maigre en parallèle.
- Sport : historique filtrable par type d'activité.

### 5.2 Édition manuelle et cohérence
- Toute donnée est modifiable : pas, distance, calories, durée, type d'activité, poids, composition —
  avec valeur d'origine conservée (historique avant/après, date, raison).
- Alertes de cohérence (avertissement + confirmation, jamais de blocage) :
  - poids : variation > 5 % en moins de 7 jours ;
  - % MG hors 3–60 % ;
  - pas/jour > 40 000 ;
  - distance vs pas : foulée hors 0,3–1,0 m ;
  - calories d'activité > 20 kcal/min ;
  - vitesse > 8 km/h classée « marche » → propose reclassification course ;
  - session muscu > 180 min.

---

## 6. V3 — Publication Health Connect, fiabilisation, cartes

- **Écriture HC** : poids, composition, BMR, calories nettes corrigées systématiques ;
  pas et distance corrigés publiés (**D8**) avec toggle par type de donnée dans les réglages,
  stratégie ajustée selon le test de fusion de V1 (pas complets vs deltas).
- **Déduplication** anti double comptage (complète le D10 côté lecture).
- **Musculation** : calories Decathlon ignorées ; formule MET ajustable (D6).
- File de validation des écritures + export CSV.

### 6.3 Cartes & données GPS (D11)

Placées en V3 ; peuvent être avancées en V2 si l'écran de détail d'activité est prêt plus tôt.

- **Données** : tracés GPS des activités (ExerciseRoute de Health Connect, sessions Decathlon) ;
  aucune saisie de tracé par l'app en phase 1 : elle lit des traces déjà enregistrées.
- **Vue détail d'activité** : carte avec le tracé de la session, marqueurs départ/arrivée,
  points kilométriques ; synchronisation du curseur avec le graphique de fréquence cardiaque/vitesse.
- **Carte du jour** : superposition des tracés du jour, couleur par type d'activité, accès direct
  depuis l'écran Jour.
- **Fond de carte (D11) — ordre de préférence** :
  1. **OpenStreetMap embarqué** via osmdroid (tuiles en cache, mode hors-ligne), sans dépendance
     Google : solution par défaut ;
  2. **Réutilisation de CoMaps** (déjà installée sur le téléphone) via intents/deep links :
     ouverture du tracé (export GPX/KML temporaire ou URI geo) pour éviter de dupliquer une carte
     complète ; retenue si simple et fiable, l'app reste l'écran principal avec osmdroid ;
  3. **Google Maps SDK en dernier recours** (comme Google Fit / Decathlon Coach) ou Maps.me
     (comme Decathlon Outdoor) : uniquement si osmdroid et CoMaps échouent, isolé derrière une
     interface MapProvider pour pouvoir être remplacé sans toucher au reste du code.
- **Optimisation batterie** :
  - l'app n'active jamais le GPS en arrière-plan en phase 1 ; elle ne fait que lire des tracés ;
  - osmdroid : cache de tuiles local, pas de re-téléchargement systématique, tuiles vectorielles
    ou zoom limité quand la batterie est faible ;
  - si un enregistrement propre est ajouté plus tard (V4+ appareils) : position par lots,
    minUpdateDistance élevé, arrêt automatique hors session active, aucune écoute continue.

---

## 7. V4+ — Phase 2 (versions suivantes)

- Charge hebdomadaire/mensuelle par filtre (heures par sport, heures actives, distances courues/marchées).
- Appareils connectés : bracelet (Fitbit Air), montre sport (Kiprun Race 500).
  Le Fitbit Air passe par Google Health (pas d'écriture directe dans HC) :
  intégration à définir à la réception — pistes : **tuile BPM** (FC du jour /
  repos) et **onglet Santé** (BPM, SpO2, respiration, sommeil…) alimentés
  par ce que Google écrit effectivement dans HC (cartographier à l'écran
  Sources, jamais d'hypothèse). Voir docs/observations-sources.md.
- Retrait de Google Fit : possible uniquement si l'app compte de manière
  **fiable** pas, distance et calories de la marche quotidienne + BMR
  (décision utilisateur) ; sinon Google Fit reste référence du triage D10.
- Objectifs personnalisés, extensions VO2max/allure, enregistrement GPS propre si utile
  (avec les règles batterie du §6.3), et toute évolution définie après retour d'usage.
- **Objectifs par type de sport** (V2/V3, demande utilisateur) : objectif total de
  séances + sous-objectifs par discipline (N musculation, N course à pied, N vélo…),
  chaque objectif étant hebdomadaire ou mensuel au choix ; éventuellement un planning
  des séances prévues (à cadrer plus tard). La randonnée compte comme sport depuis
  V1.6 (seule la marche quotidienne est exclue).

---

## 8. Correspondance versions ↔ livrables (ordre de construction)

| Livrable | Contenu | Version |
|----------|---------|---------|
| 1 | Fondations : projet Kotlin/Compose, permissions, écran Sources (cartographie + test de fusion des pas) | V0 + V1 |
| 2 | Poids : lecture, historique, saisie → écriture HC | V0 (lecture/saisie), V3 (écriture HC) |
| 3 | BMR : profil + Katch-McArdle / Mifflin-St Jeor | V0 |
| 4 | Marche corrigée segmentée (calculs, édition, alertes) | V0 |
| 5 | UI Google Fit-style : périodes + tuiles détaillées + courbes poids/composition | V2 |
| 6 | Activités & classification (déclassement « Entraînement » Hub) + historique sport filtrable | V1/V2 |
| 7 | Déduplication anti double comptage | V3 |
| 8 | Musculation (MET ajustable, calories Decathlon ignorées) | V0 (formule) / V3 |
| 9 | Publication HC complète (D8) + file de validation + export CSV | V3 |
| 10 | Cartes & données GPS (tracés, carte du jour, OSM/CoMaps, batterie) | V3 (avançable V2) |
| 11 | Phase 2 : charge hebdo/mensuelle, appareils connectés | V4+ |

Le détail opératoire et le statut sont dans docs/plan-livrables.md.

---

## 9. Décisions actées (D1 → D11)

| # | Décision | Choix |
|---|----------|-------|
| D1 | Stack | Kotlin natif + Compose + Health Connect SDK, minSdk 28 |
| D2 | Architecture | B + publication : centre d'analyse indépendant, Google/Decathlon = entrants via HC, écriture de valeurs corrigées (V3) |
| D3 | Calories | Nettes + brutes + BMR, toutes affichées |
| D4 | Pas Decathlon | Pas pendant une session Decathlon exclus du total de marche du jour |
| D5 | Calories GPS | Decathlon conservé sauf écart > ±20 % → recalcul |
| D6 | Musculation | Calories Decathlon ignorées ; MET 3,7 défaut (3,5–6,0) |
| D7 | Chiffres | Coefficients, seuils et matrices spécifiés dans ce document |
| D8 | Publication pas/distance | Publiés dans HC avec toggles par type ; stratégie (complets vs deltas) décidée par le test de fusion de V1 |
| D9 | UI | Progressive : écrans simples d'abord, périodes + tuiles détaillées ensuite |
| D10 | Triage multi-sources | Jamais d'addition naïve entre Google Health, Google Fit, téléphone et apps : classement par fiabilité, sélection de la source la plus fiable, combinaison uniquement si pertinent, décision tracée |
| D11 | Cartes | Fond OSM prioritaire (osmdroid), réutilisation de CoMaps via intents si pertinent, Google Maps/Maps.me en dernier recours derrière une interface MapProvider ; GPS en lecture de tracés existants, jamais en arrière-plan en phase 1 |

---

## 10. Hors périmètre (phase 1)

- Compte utilisateur, cloud, synchronisation hors Health Connect.
- Rappels, coaching, réseaux sociaux.
- Toute prédiction ou recommandation « IA ».

---

## 11. Notes pour la prochaine version (recueil utilisateur, à traiter en V1.19+)

### Correctifs UI / libellés

- **Mini-activités de marche non labellisées** : dans les onglets Calories et
  Distance, certaines petites périodes de marche apparaissent sans le
  libellé « Marche » — l'horaire début-fin apparaît en premier et le type
  n'est pas identifiable. À corriger : libellé du type visible en tête de
  ligne pour toutes les lignes d'activité (laps comme séances).
- **Distance totale qui déborde du cadre** : sur la page Distance, le total
  journalier dépasse de son encadré. À corriger (contrainte de largeur /
  auto-ajustement du texte).

### Nouvelle page « Sport »

- 3e page dans la navigation, **entre Activité et Données corporelle**.
- En haut : cases indicateurs de la **semaine** (lundi → dimanche) :
  - nombre de **séances de musculation** ;
  - **distance parcourue en course à pieds** ;
  - **calories consommées sur la semaine / objectif hebdo** (objectif
    journalier × 7).
- En dessous : **liste simple des activités sportives** (hors marche
  quotidienne), du plus récent au plus ancien.

### V1.20 — édition manuelle des lignes d'activité et révision de la formule de marche

Implémenté (en attente de validation utilisateur pour la formule) :

- **Édition des lignes d'activité** : chaque ligne (accueil, onglets Pas /
  Distance / Énergie) expose « Corriger » — heure de début, heure de fin,
  distance (« 24,5 » uniquement, vide = inchangée). La correction est
  persistée (table `activity_overrides`, Room v5), réversible (« Supprimer
  la correction » restaure les données importées) et l'app recalcule les
  kcal avec la formule. Corrections incluses dans le regroupement existant
  (StepLaps fusionne les laps consécutifs ≤ 10 min).
- **Brut et net affichés** : quand le brut diffère du net de plus de 0,5
  kcal, la ligne affiche « brut X » à côté du net. Cas des séances Google
  Fit « totales 196, active 0 » : la source n'écrit pas
  ActiveCaloriesBurned (le total contient le BMR) → net déduit =
  brut − BMR × durée (R5.2, `Consolidation.sessionDisplayKcal`).
- **Formule de marche révisée (R5.1, proposition à valider)** :
  - brut = MET(vitesse réelle du lap) × poids × durée(h) — inchangé ;
  - net = min(brut − BMR×durée ; **1,0 kcal/km/kg × distance × poids**)
    quand la distance est connue, jamais négatif
    (`WalkingCalories.SLOW_WALK_CAP_KCAL_PER_KM_PER_KG`).
  - Justification (anomalie constatée : 480 m en 30 min → 76 kcal) : le
    MET×durée surestime les laps mêlant arrêt et marche ; le plafond
    1,0 kcal/km/kg reste généreux (la marche très lente coûte réellement
    plus que le repère 0,5) et n'est jamais actif aux vitesses usuelles
    (4,5 km/h → 0,52 ; 6 km/h → 0,64 ; 2 km/h → 0,92 kcal/km/kg).

### V1.21 — correction dans la fiche d'activité et déduplication des séances

Retour utilisateur sur V1.20 :

- **Le « Corriger » quitte les listes** (accueil, onglets) : chaque ligne est
  cliquable vers la fiche d'activité — séances Health Connect comme laps de
  marche du quotidien (nouvelle fiche « lap », même pipeline StepLaps). La
  correction (heure début/fin, distance) se fait dans la fiche ; les lignes
  des indicateurs (calories, distance, pas) reflètent les valeurs corrigées
  et les kcal recalculées (fonctions pures, persistées dans
  `activity_overrides`, réversibles).
- **Déduplication des séances importées** (constat : 3 lignes commençant à
  15:29 pour un seul entraînement, écrites par des applications différentes) :
  règle pure `SessionDeduplication` — deux séances se chevauchant sur ≥ 50 %
  de la plus courte sont le même événement ; on conserve la plus longue,
  puis la plus fiable (hiérarchie des sources), déterminisme par id. Jamais
  de fusion de valeurs ; l'import reste idempotent, le journal de synchro
  conserve tout le brut.

### V1.22 (à venir) — révision des formules marche + musculation, et récap des jours précédents

- **Révision des formules de calories (marche, musculation)** : mise en accord
  avec l'utilisateur avant tout codage. Données de référence : homme 25 ans,
  191 cm, 84,4 kg, 15 % de masse grasse (BMR Katch-McArdle ≈ 1 920 kcal/j,
  80 kcal/h). Constat : les séances de marche importées affichent les
  **valeurs de la source** (ex. 121 brut / 64 net pour 3,04 km en 58 min)
  alors que le recalcul app donne ≈ 228 brut / 151 net (MET 2,8 à
  3,1 km/h) — décider : recalculer les séances de marche comme les laps
  (source conservée à titre indicatif dans la fiche). Musculation : MET
  actuel 4,5 fixe (compendium) — à revoir ensemble (durée effective vs
  durée de séance, séries/repos).
- **Récap à 0 pour les jours précédents** : la ligne « Marche du quotidien,
  hors séances » (vue Jour, entre le graphique et les lignes d'activités)
  et le BMR du jour affichent 0 pour les jours passés — la consolidation
  walking (laps/recap, D10) n'est calculée que pour le jour courant.
  À faire : calculer les totaux de marche du quotidien pour tous les jours
  historisés, pas seulement aujourd'hui.

### Rappel des reports antérieurs (déjà consignés)

- Test de fusion des pas (D8) : en attente du retour appareil →
  docs/observations-sources.md.
- Structure du recalcul des calories (net/brut, adopté vs recalculé) :
  à rediscuter et figer ensemble avant modification (R5/D5).
- Objectifs par type de sport (total séances + sous-objectifs par sport,
  semaine ou mois), éventuellement planning : V2/V3.
- Fitbit Air : tuile BPM + onglet Santé (BPM et constantes) : après
  réception du bracelet.
- Sauvegarde physique et en ligne automatique : V2.
- Carte des déplacements du jour (osmdroid, tracés ExerciseRoute) : V3
  (livrable 10).
