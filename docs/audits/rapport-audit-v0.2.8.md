# Rapport d'audit V0.2.8 — branche `livrable-1` (delta 0.2.6 → 0.2.8)

- **Date** : 2026-12-07 · **Auditeur** : Vibe Code (audit + corrections validées par GO du propriétaire)
- **Périmètre du delta** : 11 commits (9e9bdb8…f3c5bf9) — 15 fichiers, +1 358/−303 : composition corporelle historisée (Room v3 + migration), écriture Santé Connect à la demande, pagination des lectures HC, réorganisation synchro (pull-to-refresh), thème AMOLED, BarChart réécrit.
- **Méthode** : revue statique du delta + re-contrôle des constats 0.2.6 (cf. [rapport-audit-v0.2.6.md](rapport-audit-v0.2.6.md)). Build/tests non exécutables dans l'environnement d'audit (ni JDK ni SDK ni réseau) — la vérification d'exécution reste au protocole du rapport de modifications.

---

## ⚠️ Rétractation d'un constat de l'audit 0.2.6

**B1.1 (`POST_NO********IONS`) était un FAUX POSITIF.** Vérification octet par octet (`od -c`) : le fichier `HomeScreen.kt` contient bien `Manifest.permission.POST_NOTIFICATIONS`. Les astérisques venaient d'un artefact d'affichage des outils de lecture de l'auditeur, pas du code. Le projet compilait. Aucune correction n'était nécessaire. Leçon consignée : tout constat « bloquant » doit être confirmé au niveau des octets bruts.

---

## Nouveaux constats 0.2.8 (avant correction)

### N1 🔴 — Permissions d'écriture Health Connect non déclarées (fonctionnalité d'écriture inopérante)
- **Constat** : `HealthConnectRepository.bodyWritePermissions` demande 4 permissions d'écriture (poids, taille, masse grasse, masse osseuse) et `writeBodyEntry` écrit ces types, mais le manifest ne contient **aucune** déclaration `WRITE_*` (vérifié : `grep -c WRITE` = 0). Santé Connect n'accorde pas une permission non déclarée dans le manifest.
- **Conséquence** : à l'enregistrement d'une mesure, **tous les types atterrissent en `skipped`** → popup de permissions qui ne peut rien accorder → rien ne s'écrit jamais dans Santé Connect. La fonctionnalité vedette de 0.2.7/0.2.8 est morte en silence.
- **Correction appliquée** : déclaration des 4 `uses-permission` (`WRITE_WEIGHT`, `WRITE_HEIGHT`, `WRITE_BODY_FAT`, `WRITE_BONE_MASS`) dans `AndroidManifest.xml`.
- **Référence CDC** : §0.2 (types officiels), §6/V3 (écriture HC) — note : l'écriture anticipée ici (V3 → fait dès 0.2.7) doit rester sous toggles par type en V3 (D8), à surveiller.

### N2 🟠 — Régression CDC §0.4 : badges de provenance retirés des tuiles
- **Constat** : `ColoredMetricCard` (HomeScreen) a perdu ses paramètres `detail` et `provenance` — les trois tuiles du jour n'affichent plus la provenance.
- **Conséquence** : « Aucun chiffre affiché sans unité ni badge de provenance » (CDC §0.4) n'est plus respecté sur l'écran principal.
- **Correction appliquée** : paramètre `provenance` restauré (ligne discrète sous la valeur) sur les 3 tuiles ; `provenanceLabel` traduit en libellés lisibles (cf. N4).

### N3 🟠 — clientRecordId basé sur l'horodatage → doublon Santé Connect à l'édition
- **Constat** : `metadataFor` dérivait le clientRecordId de `entry.timestampMillis`. Éditer une mesure **en changeant sa date** génère un nouvel id → l'ancien enregistrement HC reste + le nouveau est inséré = **doublon**, contraire à l'idempotence (CDC §0.1).
- **Correction appliquée** : `writeBodyEntry(entry, idBase)` — l'appelant passe `idBase = "suivi-body-<id Room>"` (stable par mesure, indépendant de la date) ; repli conservé sur l'horodatage si absent.

### N4 🟡 — Provenances affichées en noms d'enum bruts (reporté de l'audit 0.2.6, B2.11)
- **Correction appliquée** : `DailyResult.provenanceLabel` traduit `PHONE` → « Téléphone », `HEALTH_CONNECT` → « Health Connect » via `StatsProvenance.label` ; dataOrigin bruts (paquets) inchangés (traduction en nom d'app = rôle de l'UI).

### N5 🟠 — `saveEntry` : indisponibilité Santé Connect = message mensonger + profil non mis à jour
- **Constat** : l'écriture HC était dans le même `try` que la sauvegarde locale. `HealthConnectClient.getOrCreate` lève si HC est indisponible → catch global → note « échec d'enregistrement » **alors que la mesure est déjà sauvegardée localement**, et `updateProfileFromEntry` n'est jamais appelé (BMR incohérent).
- **Correction appliquée** : écriture HC isolée dans `runCatching` ; l'échec HC n'invalide ni l'enregistrement local ni la mise à jour du profil ; le message distingue « écrit / ignoré (permission) / indisponible ».

### N6 🟡 — Validation des mesures incohérente avec `Profile` → mise à jour du profil silencieusement ignorée
- **Constat** : le brouillon acceptait MG 0–100, masse osseuse/musculaire/eau quelconques, alors que `Profile` exige MG 2–60, osseuse 1–6 kg, muscle 10–70 %, eau 30–75 %. Une mesure hors plage était enregistrée, puis `Profile(...)` levait dans `updateProfileFromEntry` → profil **jamais** mis à jour, sans message compréhensible.
- **Correction appliquée** : contrôles du brouillon alignés sur les plages de `Profile`, avec messages explicites ; le chemin « profil silencieusement non mis à jour » devient inatteignable pour une saisie validée.

### N7 🟡 — Diagnostic `BarChart` en niveau info à chaque recomposition
- **Constat** : `SideEffect { SuiviLog.i(...) }` — `i` n'est pas filtré en release ; à chaque frame/état, spam du logcat.
- **Correction appliquée** : niveau `debug` (filtré par `SuiviLog.debugEnabled = BuildConfig.DEBUG`), commentaire d'intention.

### N8 🟠 — `fallbackToDestructiveMigration()` toujours présent malgré la MIGRATION_2_3
- **Constat** : la migration 2→3 a été écrite (bien), mais le repli destructeur reste : toute future rupture de schéma effacerait l'historique (CDC §0.1).
- **Correction appliquée** : repli supprimé. Toute base v1 résiduelle (uniquement des builds de dev antérieurs à la 0.2.6, jamais diffusés) provoquera désormais une erreur explicite au lieu d'une perte silencieuse — comportement conforme au CDC (échouer bruyamment plutôt que perdre des données).

---

## Constats 0.2.6 toujours présents en 0.2.8 — état après GO

| ID | Constat | État après corrections |
|---|---|---|
| B2.1 | Tiroir « Activités » ne navigue pas | ✅ Corrigé (`onNavigate(HOME)`) |
| B2.2 | BMR proraté deux fois (barres horaires calories) | ✅ Corrigé (`bmrPerSlot = bmrKcal / créneaux écoulés` — formule exacte dans les deux cas, jour en cours proré comme jour passé) |
| B2.3 | Tuile « aujourd'hui » figée après minuit | ✅ Corrigé (`dayAnchor` réémis à minuit, `flatMapLatest` — même mécanique que `mondayAnchor`) |
| B2.4 | Course condition écran Sources | ✅ Corrigé (compteur d'ordre + garde `selectedDate`) |
| B2.5 | Hiérarchie D10 (montre « wear ») ignorée des agrégats journaliers | ⏳ Différé — **décision à consigner d'abord dans `docs/observations-sources.md`** (données réelles du téléphone, CDC §2) ; codé sans observation = hypothèse interdite |
| B2.6 | Migration destructive | ✅ Corrigé (N8) |
| B2.7 | Permissions HC lecture tout-ou-rien (17 exigées) | ⏳ Différé — refactor à risque sans compilation possible ; recommandation conservée (scinder core/mapping) |
| B2.8 | Pas perdus au reboot du téléphone | ⏳ Consignation demandée (limite capteur `TYPE_STEP_COUNTER`, décision utilisateur) |
| B2.9 | Cumul décroissant non gardé (`WalkSegmentFactory`) | ⏳ Différé — code actuel non déclenché en pratique (une seule source capteur) ; garde + test recommandés au prochain passage du domaine |
| B2.10 | `backup_rules.xml` non référencé | ⏳ Différé (sans gravité immédiate ; décision sauvegarde complète vs restreinte à prendre) |
| B2.12 | `OTHER` = sport (effet de bord D4) | ⏳ Consignation dans `docs/regles-calcul-v1.md` (validation des règles prévue au CDC) |
| S1–S7, C1, C3 | Lisibilité / config | ⏳ Non traités dans cette passe (aucun risque fonctionnel) ; C3 partiellement adressé par l'agent (pull-to-refresh, barre épurée) |

---

## Améliorations UI (B5) — état

- ✅ **Pull-to-refresh** (`PullToRefreshBox` Material 3) fait par l'agent sur l'accueil (0.2.8).
- ⏳ Restantes (transitions NavHost, `AnimatedContent`/`ChartKey`, `AnimatedVisibility` bannières, `animateContentSize`, bulles calendrier animées) — proposées, non prioritaires vs corrections.

---

## Vérification des corrections (à exécuter par l'agent de code, obligatoire avant merge)

```bash
./gradlew :domain:test          # 44 tests verts, aucun régressé
./gradlew :app:assembleDebug    # compilation
```

Points de vigilance spécifiques à cette passe :
1. **N1** : sur appareil — demander les permissions d'écriture, enregistrer une mesure, vérifier dans l'app Santé Connect que poids/taille/MG/osseuse apparaissent avec provenance « suivi d'activité ».
2. **N3** : enregistrer une mesure, puis l'éditer en changeant la date → dans Santé Connect, **aucun doublon** (les mêmes enregistrements sont mis à jour).
3. **B2.2** : vue Jour calories avant 18 h → la somme des barres ≈ tuile du jour (avant : moitié environ).
4. **B2.3** : laisser l'app ouverte après minuit → les tuiles basculent sur le nouveau jour.
5. **N8** : mettre à jour depuis 0.2.8 → données conservées (migration explicite, plus de wipe possible).

Aucune correction ne modifie le schéma Room ni les formules du domaine testées — les 44 tests existants doivent rester verts sans modification.
