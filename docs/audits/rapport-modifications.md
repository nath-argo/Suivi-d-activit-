# Rapport intégral des modifications — branche `livrable-1` (PR #1)

- **Document vivant** : rempli **au fur et à mesure**, par l'auditeur (corrections appliquées sous GO du propriétaire), destiné à l'agent de code.
- **Référentiels** : [rapport-audit-v0.2.6.md](rapport-audit-v0.2.6.md) et [rapport-audit-v0.2.8.md](rapport-audit-v0.2.8.md) (constats sourcés `fichier:ligne`, justifications CDC).
- **Règle absolue du propriétaire** : *« Tu n'as pas le droit de créer un bug, tu dois corriger. »* Chaque modification : (1) corrige un constat référencé de l'audit, (2) ne régresse rien, (3) est vérifiée par le protocole ci-dessous avant d'être déclarée validée.

## ⚠️ État de la vérification (lu par l'agent de code : à faire avant merge)

Les corrections ci-dessous ont été **vérifiées par relecture statique** uniquement : l'environnement d'audit n'a ni JDK, ni SDK Android, ni accès réseau. **Aucune correction n'est déclarée validée** tant que ce protocole n'est pas passé :

```bash
./gradlew :domain:test          # 44 tests verts, aucun régressé
./gradlew :app:assembleDebug    # compilation OK
```

Vérifications appareil spécifiques à la passe 0.2.8 : cf. section « Vérification des corrections » du [rapport d'audit v0.2.8](rapport-audit-v0.2.8.md) — octroi des permissions d'écriture HC, absence de doublon à l'édition d'une mesure, somme des barres horaires ≈ tuile du jour, bascule après minuit, données conservées à la mise à jour.

Aucune correction ne touche au schéma Room ni aux formules du domaine testées — les 44 tests existants doivent rester verts **sans modification**.

## Journal des corrections

### Passe 1 — audit v0.2.6 (statuts recontrôlés à l'audit 0.2.8)

| ID | Titre | Statut | Commit | Vérification |
|---|---|---|---|---|
| B1.1 | Constante `POST_NO********IONS` corrompue (compilation) | ⛔ **Rétracté — faux positif** (artefact d'affichage de l'auditeur ; `od -c` prouve que le fichier contient bien `POST_NOTIFICATIONS`) | — aucun changement — | cf. audit v0.2.8 |
| B2.1 | Tiroir : « Activités » ne navigue pas | ✅ Corrigé | `16b6d8a` | statique ⚠️ |
| B2.2 | BMR proraté deux fois (barres horaires calories) | ✅ Corrigé | `74085c9` | statique ⚠️ + appareil |
| B2.3 | Tuile « aujourd'hui » figée après minuit | ✅ Corrigé | `24a4e02` | statique ⚠️ + appareil |
| B2.4 | Course condition écran Sources | ✅ Corrigé | `9ff94fc` | statique ⚠️ |
| B2.5 | Hiérarchie D10 (montre) ignorée des agrégats journaliers | ⏳ **Différé** — décision à consigner d'abord dans `docs/observations-sources.md` (données réelles du téléphone, CDC §2) ; coder sans observation = hypothèse interdite | — | — |
| B2.6 | Migration Room destructive | ✅ Corrigé (= N8) | `8ba6afa` | statique ⚠️ + appareil (upgrade) |
| B2.7 | Permissions HC lecture tout-ou-rien (17 exigées) | ⏳ **Différé** — refactor à risque sans compilation possible ; recommandation : scinder permissions core / permissions mapping | — | — |
| B2.8 | Pas perdus au reboot téléphone | ⏳ **Consignation demandée** — limite capteur `TYPE_STEP_COUNTER` (compteur non persistant), décision utilisateur | — | — |
| B2.9 | Cumul décroissant non gardé (`WalkSegmentFactory`) | ⏳ **Différé** — code non déclenché en pratique (une seule source capteur) ; garde + test recommandés au prochain passage du domaine | — | — |
| B2.10 | `backup_rules.xml` non référencé manifest | ⏳ **Différé** — sans gravité immédiate ; décision sauvegarde complète vs restreinte à prendre | — | — |
| B2.11 | Provenances affichées en noms d'enum bruts | ✅ Corrigé (= N4) | `475377d` | statique ⚠️ |
| B2.12 | `OTHER` = sport (effet de bord D4) | ⏳ **Consignation** dans `docs/regles-calcul-v1.md` (validation des règles prévue au CDC) | — | — |
| S1–S7 | Lisibilité (indentation, FQN, code mort, hack formatage…) | ⏳ **Différé** — aucun risque fonctionnel, à traiter en passe dédiée lisibilité | — | — |
| C1 | Release signée clé debug | ⏳ **Consignation** — décision avant toute diffusion | — | — |
| C3 | Synchro 15 min in-process vs WorkManager | ⏳ **Différé** — partiellement adressé par l'agent (pull-to-refresh, barre épurée) | — | — |

### Passe 2 — audit v0.2.8 (delta 9e9bdb8…f3c5bf9, GO « Audit sur la 2.8 »)

| ID | Titre | Statut | Commit | Vérification |
|---|---|---|---|---|
| N1 | 4 permissions d'écriture HC non déclarées → écriture inopérante | ✅ Corrigé — `AndroidManifest.xml` : `WRITE_WEIGHT`, `WRITE_HEIGHT`, `WRITE_BODY_FAT`, `WRITE_BONE_MASS` | `2537725` | statique ⚠️ + **appareil obligatoire** (octroi + écriture visible dans l'app Santé Connect) |
| N2 | Badges de provenance retirés des tuiles (régression CDC §0.4) | ✅ Corrigé — `ColoredMetricCard` reçoit `provenance` ; les 3 tuiles l'affichent | `475377d` | statique ⚠️ |
| N3 | clientRecordId basé sur l'horodatage → doublon HC à l'édition | ✅ Corrigé — `writeBodyEntry(entry, idBase)` ; id stable = id Room (`suivi-body-<id>`) | `4c7347d` | statique ⚠️ + **appareil obligatoire** (0 doublon après édition avec changement de date) |
| N4 | Provenances en noms d'enum bruts (report B2.11) | ✅ Corrigé — `DailyResult.provenanceLabel` traduit via `StatsProvenance.label` ; dataOrigin bruts inchangés | `475377d` | statique ⚠️ |
| N5 | `saveEntry` : HC indisponible → message mensonger + profil non mis à jour | ✅ Corrigé — écriture HC dans `runCatching`, isolée de la sauvegarde locale et de `updateProfileFromEntry` ; message « écrit / ignoré / indisponible » | `4c7347d` | statique ⚠️ |
| N6 | Validation mesures incohérente avec `Profile` → profil silencieusement non mis à jour | ✅ Corrigé — plages alignées (MG 2–60, muscle 10–70, osseuse 1–6 kg, eau 30–75) avec messages explicites | `4c7347d` | statique ⚠️ |
| N7 | Log info `BarChart` à chaque recomposition | ✅ Corrigé — niveau `debug` (filtré en release) | `d991ffc` | statique ⚠️ |
| N8 | `fallbackToDestructiveMigration()` malgré MIGRATION_2_3 | ✅ Corrigé — repli supprimé, échec explicite si base incompatible (CDC §0.1) | `8ba6afa` | statique ⚠️ + appareil (upgrade conservé) |

## Détail des corrections appliquées (passe 0.2.8)

### N1 — Permissions d'écriture Santé Connect
- **Constat** : `HealthConnectRepository.bodyWritePermissions` demande 4 permissions d'écriture, `writeBodyEntry` écrit ces types, mais le manifest n'en déclarait **aucune** → HC n'accorde jamais une permission non déclarée → tous les types en `skipped`, fonctionnalité d'écriture morte en silence.
- **Modification** : 4 `uses-permission` ajoutées dans `AndroidManifest.xml` (avec commentaire d'intention).
- **Ce qui n'a pas changé** : les permissions de lecture existantes, la logique de demande à l'exécution (CDC §3.1), le flux d'écran.
- **Pourquoi** : c'est la condition sine qua non de la fonctionnalité livrée en 0.2.7/0.2.8.

### N2 + N4 — Provenance visible et lisible sur l'écran principal
- **Constat** : `ColoredMetricCard` avait perdu ses paramètres `detail`/`provenance` (régression CDC §0.4) ; en outre les libellés affichaient des noms d'enum bruts (`PHONE`).
- **Modification** : paramètre `provenance` restauré sur les 3 tuiles (`stats?.provenanceLabel` / `state.todayResult?.provenanceLabel`, repli « Téléphone ») ; `DailyResult.provenanceLabel` traduit via `StatsProvenance.valueOf(...).label` avec repli sur la valeur brute.
- **Ce qui n'a pas changé** : les dataOrigin bruts (paquets) restent tels quels — la traduction en nom d'app relève de l'UI ; aucune dépendance ajoutée.

### N3 + N5 + N6 — Écriture corporelle fiabilisée
- **Constat** : (a) clientRecordId dérivé de l'horodatage → éditer une mesure en changeant sa date créait un doublon HC (contraire à l'idempotence CDC §0.1) ; (b) l'écriture HC était dans le même `try` que la sauvegarde locale → HC indisponible = message « échec » mensonger et profil jamais mis à jour ; (c) le brouillon acceptait des valeurs hors des plages exigées par `Profile` → profil silencieusement non mis à jour.
- **Modification** : (a) `writeBodyEntry(entry, idBase)` — l'appelant passe `idBase = "suivi-body-<id Room>"`, stable par mesure et indépendant de la date ; repli historique sur l'horodatage conservé si absent. (b) écriture HC isolée dans `runCatching` dans `saveEntry` et `onWritePermissionResult`, messages distinguant « écrite / ignorés (permission) / indisponible », accès null-safe à `writeResult`. (c) contrôles du brouillon alignés sur les plages de `Profile`.
- **Ce qui n'a pas changé** : schéma Room, entités, sémantique `writtenToHealthConnect`, complétion idempotente existante.

### B2.2 — Double proratation du BMR (barres horaires)
- **Constat** : pour aujourd'hui, `DailyResultsRepository` prorate déjà le BMR (journalier × créneaux écoulés / 48) ; `DetailViewModel` red divisait par 48 → barres = BMR × (n/48)² (la somme des barres ≈ moitié de la tuile en début de soirée).
- **Modification** : `bmrPerSlot = dayResult.bmrKcal / créneaux écoulés` — redonne exactement BMR journalier / 48 par créneau, dans les deux cas (jour en cours proraté, jour passé complet).
- **Pourquoi** : cohérence barres ⇔ tuile, exigence d'affichage CDC §0.4 ; aucune formule du domaine touchée (correction côté présentation du même agrégat).

### B2.3 — Tuile du jour figée après minuit
- **Constat** : `combine(dailyResultsRepository.observeDay(LocalDate.now()), …)` capturait la date à la création du ViewModel.
- **Modification** : `dayAnchor` (flux réémis au prochain minuit local, borné 1 min–24 h, même mécanique que `mondayAnchor`) + `todayResults = dayAnchor.flatMapLatest { observeDay(it) }`.
- **Ce qui n'a pas changé** : le reste du `combine`, les délais de synchro, `mondayAnchor`.

### B2.4 — Course condition écran Sources
- **Constat** : deux `refresh()` rapides (double-clic flèche) pouvaient finir hors ordre → totaux du mauvais jour affichés.
- **Modification** : compteur d'ordre `refreshRequest` + garde à l'application du résultat (`requestId != refreshRequest || selectedDate != date` → rejet).
- **Ce qui n'a pas changé** : aucun refresh automatique ajouté, état d'erreur inchangé.

### B2.6 / N8 — Migration destructive
- **Constat** : `fallbackToDestructiveMigration()` restait malgré l'écriture de `MIGRATION_2_3` → toute future rupture de schéma effacerait l'historique.
- **Modification** : suppression du repli dans `AppModule` ; migration explicite conservée.
- **Pourquoi** : CDC §0.1 (aucune perte de données) — échouer bruyamment plutôt que perdre silencieusement.

## Améliorations UI/animations (B5) — plan d'exécution proposé (non appliqué)

À appliquer **après** validation des corrections, une par commit, sans introduire de risque (principe : ne jamais reproduire le bug d'animation V0.2.4/V0.2.5) :

| Ordre | Amélioration | API (déjà dans les dépendances) | Risque |
|---|---|---|---|
| 1 | Transitions de navigation | `composable(enterTransition/popExitTransition)` — Navigation Compose 2.8 | Faible |
| 2 | Bannières HomeScreen | `AnimatedVisibility` (fadeIn + expandVertically) | Faible |
| 3 | Bulles calendrier | `animateDpAsState` / `animateFloatAsState` | Nul |
| 4 | Transition de graphiques | `AnimatedContent` clé `ChartKey` | Faible |
| 5 | Tuiles/cartes | `Modifier.animateContentSize()` | Faible |
| 6 | ~~Pull-to-refresh Sources/Synchro~~ | `PullToRefreshBox` — ✅ **fait par l'agent** (0.2.8, accueil) | — |
| 7 | BarChart animé | `Animatable` + `LaunchedEffect(chartKey)` + repli `snapTo(1f)` | **Moyen** — ne faire qu'en dernier, mécanisme imposé par l'audit |

## Suivi de bout en bout

| Date | Événement | Acteur |
|---|---|---|
| 2026-12-07 | Audit statique complet v0.2.6, rapport publié | Auditeur |
| 2026-12-07 | Rapport de modifications créé (structuré, corrections en attente GO) | Auditeur |
| 2026-12-07 | GO du propriétaire reçu (« Audit sur la 2.8, GO ») | Propriétaire |
| 2026-12-07 | Delta 0.2.6 → 0.2.8 audité (9 commits, constats N1–N8) ; **B1.1 rétracté (faux positif, vérification octet par octet)** | Auditeur |
| 2026-12-07 | Corrections N1–N8 + B2.1/B2.2/B2.3/B2.4/B2.6/B2.11 appliquées en 9 commits (`2537725`…`d991ffc`) | Auditeur (sous GO) |
| 2026-12-07 | Rapports 0.2.6 (rétractation annotée) et 0.2.8 publiés, rapport des modifications actualisé | Auditeur |
| — | **Protocole de vérification (à faire avant merge)** : `:domain:test` + `:app:assembleDebug` + vérifications appareil | Agent de code |
| — | Items différés (B2.5, B2.7–B2.10, B2.12, S1–S7, C1, C3, B5) — au fil des prochains passages | Agent de code |
