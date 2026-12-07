# Rapport d'audit externe — branche `livrable-1` (V0.2.6, PR #1)

- **Date d'audit** : 2026-12-07
- **Auditeur** : Vibe Code (agent de contrôle/audit — aucun droit d'écriture sur le code)
- **Périmètre** : 110 fichiers, ~8 200 lignes — module `domain` (formules pures + 20 classes de test), couche `data` (Health Connect, synchronisation, Room, DataStore), UI Compose (7 écrans), `AndroidManifest.xml`, configuration Gradle.
- **Méthode** : revue statique intégrale, croisement avec le CDC v2.1 (`docs/cahier-des-charges.md`) et le plan de livrables (`docs/plan-livrables.md`). Limitation d'environnement : ni JDK ni SDK Android ni accès réseau disponibles → build et tests **non exécutés** dans ce cadre ; la vérification d'exécution relève du protocole de validation (cf. rapport de modifications).
- **Référentiel d'exigences** : CDC §0 (principes transversaux : 0.1 synchro fiable/idempotente, 0.2 types HC officiels, 0.3 code maintenable, 0.4 UI compréhensible), décisions D1–D11, §3 (V0), §4 (V1).

---

## Synthèse

| Severité | Nombre | Résumé |
|---|---|---|
| 🔴 Bloquant | 1 | Identifiant de permission corrompu → le projet ne compile plus — **⚠️ RÉTRACTÉ (faux positif, cf. note B1.1)** |
| 🟠 Bugs fonctionnels | 12 | Calcul BMR dupliqué, navigation cassée, course condition, migration destructive, permissions tout-ou-rien… |
| 🟡 Lisibilité / style | 7 | Indentation cassée dans `MainActivity`, FQN inline, code dupliqué, hack de formatage |
| 🔵 Améliorations UI/UX | 7 | Aucune animation dans l'app ; APIs Compose/Material 3 officielles déjà présentes mais inutilisées |
| ✅ Points solides | — | Architecture en couches respectée, formules testées, idempotence réelle, erreurs HC jamais fatales |

Le détail complet, sourcé (`fichier:ligne`) et justifié (référence CDC), suit.

---

## 🔴 B1. Bloquant — compilation

### B1.1 Identifiant de permission corrompu
> ⚠️ **RÉTRACTÉ le 2026-12-07 (cf. rapport d'audit v0.2.8)** : constat **FAUX POSITIF**. Vérification octet par octet (`od -c`) : le fichier contient bien `Manifest.permission.POST_NOTIFICATIONS` ; les astérisques ci-dessous venaient d'un artefact d'affichage des outils de lecture de l'auditeur, pas du code. Le projet compilait, aucune correction n'était nécessaire. Conservé ici pour la traçabilité et la leçon de méthode : tout constat « bloquant » doit être confirmé au niveau des octets bruts avant d'être annoncé.
- **Fichier** : `app/src/main/kotlin/com/nathargo/suivi/ui/home/HomeScreen.kt:92`
- **Constat** (vérifié octet par octet) :
  ```kotlin
  add(Manifest.permission.POST_NO********IONS)
  ```
  `POST_NO********IONS` n'existe pas dans `android.Manifest.permission` → **erreur de compilation certaine**.
- **Conséquence** : la PR ne peut pas produire d'APK. Le « BUILD SUCCESSFUL » revendiqué dans la description de la PR date d'avant cette corruption (modification postérieure au dernier build validé).
- **Correction attendue** :
  ```kotlin
  add(Manifest.permission.POST_NOTIFICATIONS)
  ```
- **Référence CDC** : §3.1 (permissions demandées à l'exécution, refus géré proprement) — ce bloc construit justement la liste des permissions à demander.

---

## 🟠 B2. Bugs fonctionnels

### B2.1 Tiroir : l'entrée « Activités » ne navigue pas
- **Fichier** : `app/src/main/kotlin/com/nathargo/suivi/MainActivity.kt:298`
- **Constat** : `DrawerEntry("Activités", currentRoute == Destinations.HOME, onClose)` — le clic **ferme seulement le tiroir**. Toutes les autres entrées appellent `onNavigate(Destinations.X)`.
- **Conséquence** : depuis Profil / Synchro / Sources, cliquer « Activités » dans le menu ne ramène pas à l'accueil. Navigation imprévisible — contraire au CDC §0.4 (« navigation prévisible »).
- **Correction attendue** : passer `onClose` **et** `onNavigate(Destinations.HOME)` (ou réutiliser le handler `openHome` existant, qui gère déjà `popUpTo(0)` + `launchSingleTop`).

### B2.2 BMR proraté deux fois dans les barres horaires (vue Jour, calories)
- **Fichiers** : `app/src/main/kotlin/com/nathargo/suivi/ui/detail/DetailViewModel.kt` (bloc « Calories : BMR lissé par demi-heure », ~l. 330) et `app/src/main/kotlin/com/nathargo/suivi/data/results/DailyResultsRepository.kt:58-63`
- **Constat** : `DailyResultsRepository.observeRange` applique déjà `Consolidation.prorateBmrToDayProgress` au résultat du jour (BMR = journalier × n/48, n = demi-heures écoulées). `DetailViewModel.buildDayDetail` **re-divise ensuite** ce BMR déjà proraté par 48 et l'ajoute aux `n` premiers créneaux :
  ```
  somme des barres = (BMR_jour × n/48) / 48 × n = BMR_jour × (n/48)²
  ```
- **Conséquence chiffrée** : à 12 h (n = 24), les barres affichent 25 % du BMR journalier au lieu de 50 % — écart ×2 avec la tuile Accueil, que le commentaire du code promet pourtant de refléter. Sur la journée complète (n = 48), pas d'écart : le bug n'est visible que **pendant** la journée, ce qui explique qu'il ait pu passer inaperçu.
- **Correction attendue** : la prorotation ne doit être appliquée **qu'à un seul endroit**. Soit (recommandé) `buildDayDetail` reçoit le BMR journalier **non proraté** (reconstitué depuis l'entité, ou paramètre séparé), soit la répartition par créneau part du journalier : `bmrPerSlot = BMR_journalier / 48`, `n` premiers créneaux. Ajouter un test unitaire : somme des barres = BMR proraté, quel que soit n.

### B2.3 Tuile « aujourd'hui » figée après minuit
- **Fichier** : `app/src/main/kotlin/com/nathargo/suivi/ui/home/HomeViewModel.kt:145`
- **Constat** : `dailyResultsRepository.observeDay(LocalDate.now())` — la date est **capturée une fois** à la construction du flux. L'ancre hebdomadaire a au contraire un mécanisme de recalcul à minuit (`mondayAnchor`, l. 108-117) ; l'ancre du jour n'en a pas.
- **Conséquence** : si l'app reste vivante après 00 h 00, la tuile « Calories/Pas/Distance du jour » continue d'afficher la veille jusqu'à recréation du ViewModel.
- **Correction attendue** : même mécanisme que `mondayAnchor` — un flux qui réémet à chaque changement de jour (minuit local) et pilote `flatMapLatest { observeDay(it) }`.

### B2.4 Course condition sur l'écran Sources
- **Fichier** : `app/src/main/kotlin/com/nathargo/suivi/ui/sources/SourcesViewModel.kt:86-99` (`refresh()`)
- **Constat** : `val date = state.value.selectedDate` est lu **au lancement**, et le résultat est écrit dans l'état **à la complétion**, sans vérifier que `selectedDate` n'a pas changé entre-temps. Deux `refresh()` rapides (double-clic sur ◀ / ▶, `shiftDay`) peuvent finir **hors ordre** : la réponse la plus lente écrase la plus récente et l'écran affiche les totaux **du mauvais jour** (avec son libellé de date, d'où incohérence date/données visible).
- **Correction attendue** (au choix, la 1re est la plus simple) :
  1. garder un compteur de génération (`val requestId = ++currentRequest`) et n'appliquer le résultat que si `requestId == currentRequest && state.value.selectedDate == date` ;
  2. ou annuler le job précédent (`refreshJob?.cancel()`) ;
  3. ou passer par `flatMapLatest` sur un flux `selectedDate`.

### B2.5 Hiérarchie D10 non appliquée aux agrégats journaliers
- **Fichiers** : `app/src/main/kotlin/com/nathargo/suivi/data/healthconnect/HealthConnectRepository.kt:104-160` (`readDailyAggregates`) vs `domain/src/main/kotlin/com/nathargo/suivi/domain/results/SourceHierarchy.kt:33-45`
- **Constat** : `readDailyAggregates` boucle sur `SourceHierarchy.WALKING_REFERENCE_ORIGINS` (Google Fit → hub Santé Connect → services Google). La fonction `SourceHierarchy.pickOrigin`, qui donne **priorité à la montre** (« wear », 1re ligne de la hiérarchie documentée), n'est utilisée **que** dans `readDayTimeline` (barres horaires).
- **Conséquence** : un jour où seules les données de la montre sont présentes (origine « wear ») est **ignoré** par l'import journalier, alors que la hiérarchie déclarée le place en tête et que les barres horaires du même jour, elles, le retenaient — incohérence tuile/graphique possible.
- **Correction attendue** : arbitrage explicite — soit intégrer les origines « wear » dans `WALKING_REFERENCE_ORIGINS` (et documenter pourquoi), soit faire appel à `pickOrigin` dans les deux chemins. Les origines réellement observées sur le téléphone (CDC §2, écran Sources) doivent trancher : **à consigner dans `docs/observations-sources.md` avant de coder**.

### B2.6 Migration Room destructive = perte de données garantie
- **Fichier** : `app/src/main/kotlin/com/nathargo/suivi/di/AppModule.kt:43` (`provideDatabase`)
- **Constat** : `Room.databaseBuilder(...).fallbackToDestructiveMigration()` sur une base déjà en **version 2**.
- **Conséquence** : chaque future évolution de schéma **efface tout l'historique** (stats journalières, sessions, journal de synchro). Contraire au CDC §0.1 (« ne jamais perdre ») et à l'esprit du produit (historique = valeur principale).
- **Correction attendue** : supprimer `fallbackToDestructiveMigration()` et écrire les migrations explicites (`Migration(2, 3) { … }`) ; ajouter les tests de migration Room correspondants quand le schéma évolue.

### B2.7 Permissions Health Connect tout-ou-rien
- **Fichiers** : `app/src/main/kotlin/com/nathargo/suivi/data/healthconnect/HealthConnectRepository.kt:52-71` (`requiredPermissions`, `hasAllPermissions`), `ui/home/HomeScreen.kt:383-395`
- **Constat** : 17 permissions demandées, dont glycémie, température corporelle, SpO₂, fréquence respiratoire, hydratation, puissance — **aucune exploitée en V0/V1**. `hasAllPermissions()` exige les 17 ; un refus unique ⇒ `syncNow` ignore la synchro (cf. `SyncManager.syncNow`) et la carte « Connecter Santé Connect » reste affichée en boucle.
- **Conséquence** : l'utilisateur qui refuse une seule permission « par prudence » perd **toute** la synchro, y compris les données qu'il avait acceptées. Mauvaise dégradation — contraire au CDC §0.4 (alertes qui n'excluent pas, expliquent) et au principe de moindre demande.
- **Correction attendue** : scinder en `corePermissions` (réellement lues aujourd'hui : Steps, Distance, ExerciseSession, TotalCaloriesBurned, ActiveCaloriesBurned, BasalMetabolicRate, Weight, Height, BodyFat, HeartRate) et `mappingPermissions` (le reste, demandé séparément ou non demandé tant que non exploité) ; `hasAllPermissions` porte sur `corePermissions` ; l'écran Sources peut signaler les manquantes sans bloquer.

### B2.8 Redémarrage du téléphone : pas du matin perdus
- **Fichiers** : `domain/src/main/kotlin/com/nathargo/suivi/domain/steps/DailySteps.kt:21-30`, `app/src/main/kotlin/com/nathargo/suivi/data/steps/DailyStepsRepository.kt:62-77`
- **Constat** : si `baseline > cumulativeSinceBoot` (le téléphone a redémarré en cours de journée), `DailySteps.today` retourne `(0, cumulative)` — les pas comptés **avant** le redémarrage sont perdus pour la journée.
- **Analyse** : comportement intrinsèque à `TYPE_STEP_COUNTER` (compteur remis à zéro au reboot) ; le code le gère « sans pas négatifs », ce qui est le choix prudent. Mais le CDC §0.1 exige de ne rien perdre — cette limite doit être **consignée et assumée** (ou compensée plus tard via Health Connect).
- **Action attendue** : documenter le cas dans `docs/observations-sources.md` (limitation capteur), pas de changement de code sans décision utilisateur.

### B2.9 `WalkSegmentFactory` : cumul décroissant non gardé
- **Fichier** : `domain/src/main/kotlin/com/nathargo/suivi/domain/steps/WalkSegmentFactory.kt:42-46`
- **Constat** : `stepsInBucket = lastInBucket.cumulativeSteps - carriedCumulative` — si le capteur a été réinitialisé (cumul décroissant) ou si deux sources sont mélangées, `stepsInBucket` peut être **négatif** → distance et vitesse négatives → MET calculé sur vitesse négative (`MetTable.walking` exige `>= 0` → crash `IllegalArgumentException`).
- **Correction attendue** : garder `val steps = (raw).coerceAtLeast(0)` (ou sauter l'échantillon et re-baser la référence, comme `DailySteps.today` le fait), + test unitaire du cas « cumul décroissant ».

### B2.10 Règles de sauvegarde Android inactives
- **Fichiers** : `app/src/main/AndroidManifest.xml` (bloc `<application>`), `app/src/main/res/xml/backup_rules.xml`
- **Constat** : `android:allowBackup="true"` est déclaré, `backup_rules.xml` existe dans `res/xml/`, mais le manifest ne référence **ni** `android:dataExtractionRules="@xml/backup_rules"` (API 31+) **ni** `android:fullBackupContent="@xml/backup_rules"` (API ≤ 30). Le fichier est mort : la sauvegarde transfère tout, sans règle.
- **Correction attendue** : référencer les deux attributs (ou supprimer le fichier si l'intention est la sauvegarde complète — mais alors l'assumer explicitement).

### B2.11 Provenances affichées en noms d'enum bruts
- **Fichiers** : `domain/src/main/kotlin/com/nathargo/suivi/domain/results/DailyResult.kt:35-40` (`provenanceLabel`), `ui/home/HomeScreen.kt:115,143,155`
- **Constat** : `provenances` contient les valeurs de la colonne Room `provenance` — c'est-à-dire `"PHONE"` / `"HEALTH_CONNECT"` (noms d'enum). `provenanceLabel` les joint tels quels → l'utilisateur lit « HEALTH_CONNECT ». Or `StatsProvenance.label` fournit déjà les libellés FR (« Téléphone », « Health Connect ») et `HomeScreen` utilise par ailleurs « Téléphone » en repli.
- **Conséquence** : badge technique anglais/brut à l'écran — contraire au CDC §0.4 (libellés clairs) et à l'exigence « aucun chiffre sans provenance lisible ».
- **Correction attendue** : mapper `provenance` → `StatsProvenance` → `label` (avec repli « inconnue ») avant affichage, dans `DailyResult.provenanceLabel` ou à l'entrée UI.

### B2.12 `ActivityType.OTHER` = sport : effet de bord D4
- **Fichier** : `domain/src/main/kotlin/com/nathargo/suivi/domain/activity/ActivityType.kt:15`
- **Constat** : `OTHER("Autre activité", true)`. Toute session de type inconnu (dont « Entraînement » du Hub Decathlon, qui atterrit en OTHER via `ExerciseTypeMapper.fromCode`) est traitée comme sportive : ses pas sont **soustraits** de la marche du jour (règle C2/D4 dans `Consolidation.consolidate`) **et** son jour compte dans « Sport cette semaine ».
- **Analyse** : voulu pour « Entraînement » (éviter le double comptage), mais si une application tierce publie une session générique **de marche** typée OTHER, ses pas sortent de la marche et la journée compte un sport fantôme.
- **Action attendue** : consigner la règle dans `docs/regles-calcul-v1.md` (déjà prévu pour la validation D10/D5/D6) ; le déclassement fin du « Entraînement » Hub (CDC §4.4, livrable 6) tranchera. Pas de changement de code immédiat sans observation réelle.

---

## 🟡 B3. Lisibilité / style (pour un humain)

| # | Fichier | Problème | Correction |
|---|---|---|---|
| S1 | `MainActivity.kt:140-250` | Indentation du bloc `Scaffold` cassée (4 niveaux désalignés après les `CompositionLocalProvider`) — le fichier le plus lu du projet | Réindenter ; l'extraction des blocs `topBar`/`bottomBar`/`NavHost` en composables privés rendrait le fichier lisible |
| S2 | `Consolidation.kt:80,95,105` ; `DetailViewModel.kt` (`java.time.LocalTime` inline) ; `DetailScreen.kt:520` | FQN inline au lieu d'imports (`com.nathargo.suivi.domain.calories.SportCalories.netKcal(...)`, `java.time.LocalTime.now()`, `com.nathargo.suivi.ui.common.OriginLabels.label`) | Imports propres en tête de fichier |
| S3 | `HomeViewModel.kt:60-63` | `TodayActivityRow` : deux KDoc orphelines successives (la première ne documente aucun champ) | Fusionner/attribuer les commentaires aux bons champs |
| S4 | `BarChart.kt:195-205` (`axisText`) | Hack de chaîne `replace(".0k","k").replace(",0k","k")` fragile | Formatter sans hack (brancher sur `scaled` avant formatage) |
| S5 | `domain/.../StatsAggregation.kt:52-93` vs `DetailViewModel.kt:260-300` | `dailyBuckets` / `monthlyBuckets` **dupliqués** : la version testée du domaine existe, le ViewModel a réimplémenté les siennes | Supprimer les doublons du ViewModel (ou du domaine — un seul endroit, testé) |
| S6 | `DailyStatsRepository.kt:64` | `todayStats()` non utilisé (mort) | Supprimer ou câbler |
| S7 | `HomeScreen.kt:73-79` | `Unavailable` traité comme « permission accordée » pour masquer la bannière — intentionnel mais trompeur | Commentaire d'intention ou renommage explicite |

## 🟡 B4. Configuration / sécurité

| # | Fichier | Problème | Décision recommandée |
|---|---|---|---|
| C1 | `app/build.gradle.kts:26-27` | Release **signée avec la clé debug** | Acceptable en dev perso (usage constaté : installation directe) ; à consigner, à changer avant toute diffusion |
| C2 | `app/src/main/AndroidManifest.xml` | 17 permissions HC déclarées (cf. B2.7) | Aligner manifest et `requiredPermissions` sur la scission core/mapping |
| C3 | `SuiviApplication.kt:31-37` | Boucle de synchro toutes les 15 min tant que le process vit + relance dans `HomeViewModel.init` | Fonctionnel (mutex dans `SyncManager` = pas de doublon) ; WorkManager serait l'outil Google idiomatique, mais hors périmètre immédiat — consigner |

---

## 🔵 B5. Améliorations UI / animations / style (APIs officielles Google)

**Constat global** : l'application ne contient **aucune animation** (aucun `AnimatedVisibility`, `AnimatedContent`, `Crossfade`, `animate*AsState` ; `NavHost` sans transitions personnalisées ; `ChartKey` créé pour animer les graphiques puis abandonné — le commentaire de `BarChart.kt:19-22` explique l'abandon après le bug V0.2.4/V0.2.5).

Propositions, **toutes** avec les dépendances déjà présentes (Compose BOM 2024.12.01, Navigation Compose 2.8, Material 3) — aucune nouvelle dépendance :

1. **Transitions de navigation** — `composable(route, enterTransition = { slideInHorizontally { it / 4 } + fadeIn() }, popExitTransition = { slideOutHorizontally { it / 4 } + fadeOut() })` sur `MainActivity` : natif dans Navigation Compose 2.8 déjà présent. Cible : entrée/détail d'activité, drill-down.
2. **`AnimatedContent` piloté par `ChartKey`** (déjà défini, `DetailViewModel.kt:88-92`) pour la transition entre graphiques au changement de période/métrique/drill-down — `fadeIn + slideInVertically` / `fadeOut`, clé = `ChartKey(metric, period, anchor)`.
3. **`AnimatedVisibility`** (`fadeIn + expandVertically` / `shrinkVertically`) sur les bannières de `HomeScreen` (permissions, profil absent, Santé Connect) : apparition/disparition douce au lieu du pop.
4. **`Modifier.animateContentSize()`** sur les cartes et tuiles dépliables (résumés, liste d'activités du jour).
5. **Bulles du calendrier** (`DetailScreen.CalendarDayBubble`) : `animateDpAsState(bubbleSize)` + `animateFloatAsState(alpha)` — effet « Google Fit » garanti, risque nul (état purement local).
6. **`PullToRefreshBox`** (Material 3) sur les écrans Sources et Synchro — geste d'actualisation standard Android.
7. **BarChart animé** — **prudence** : le correctif V0.2.6 (barres statiques) est sain. Si animation : `Animatable(0f)` + `LaunchedEffect(chartKey) { snapTo(0f); animateTo(1f, tween(300)) }` dessiné à `height * progress`, avec repli `snapTo(1f)` immédiat en cas d'interruption. Le bug historique venait d'une progression jamais exécutée — toute réintroduction doit être couverte par ce mécanisme précis.
8. **Material 3 motion** : garder les couleurs dynamiques actuelles (déjà conforme Material You Android 12+, repli statique minSdk 28 — conforme D1) ; option : définir `shapes` cohérents (extraLarge pour cartes) dans le thème plutôt que par écran.

---

## ✅ Points solides constatés (à préserver)

- **Architecture conforme D1/D2** : `domain` = module Kotlin pur sans dépendance Android, formules pures ; `data` isolée ; UI sans logique métier. La note « `LocalDate.datesUntil` interdit (Java 9, absent sur Android < 34) » dans `Period.kt` et `StatsAggregation.kt` est un excellent réflexe minSdk 28.
- **Formules CDC vérifiées au code** : table MET conforme §3.2 (2,4 / 2,8 / 3,3 / 4,0 / 4,8), Katch-McArdle prioritaire puis Mifflin-St Jeor (§3.2/D3), march segmentée 5 min/500 m/250 m avec bascule sur écart-type > 30 %, contrôle repère 0,5 kcal/km/kg (±20 %), musculation MET 3,7 ajustable [3,5 ; 6,0] (D6), règle D5 ±20 % implémentée dans `SportCalories.adoptSourceOrRecalculated`.
- **Idempotence réelle** : clés métier (`uid = TYPE|jour`, `metadata.id` HC) sur tous les upserts, transaction Room dans `SyncManager`, mutex anti-réentrance.
- **Erreurs Health Connect jamais fatales** : chaque lecture/agrégat est bornée (`runCatching` + `SuiviLog` + repli vide), chaque cas capteur explicite (`StepSensorState` : Reading / Unavailable / PermissionDenied).
- **Provenance conservée** partout (colonne Room, `provenances: Set<String>` du `DailyResult`, badge systématique à l'écran — à corriger du libellé brut, cf. B2.11).
- **Tests** : 20 classes / 44 tests domaine, cas chiffrés du CDC, edge cases (segments incomplets, échantillons non triés, bornes MET). Revus en lecture : cohérents avec l'implémentation.

---

## Protocole de vérification (pour l'agent de code)

Obligatoire après chaque correction, dans cet ordre :

```bash
./gradlew :domain:test          # 44 tests verts, aucun régressé
./gradlew :app:assembleDebug    # compilation (B1.1 doit d'abord être corrigé pour que ce soit possible)
```

Toute correction d'un bug B2 doit être accompagnée, quand c'est testable au niveau `domain`, d'un **test unitaire qui échoue avant le correctif et passe après** (B2.2 double proration, B2.9 cumul décroissant notamment). Les corrections touchant `data`/`ui` (non testables unitairement ici) sont vérifiées par compilation + relecture.

Règle absolue donnée par le propriétaire du projet : **aucun bug ne doit être introduit — toute modification doit corriger, jamais régresser.**
