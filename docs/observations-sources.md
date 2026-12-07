# Observations — Sources & fusion (données réelles du téléphone)

Consigne CDC §2 et §4.6 : ce fichier ne contient que des observations réelles
mesurées sur l'appareil, jamais d'hypothèse.

## Test de fusion des pas (CDC D8)

**Objectif** : déterminer si Santé Connect **additionne** ou **fusionne**
(déduplique) les enregistrements de pas qui se chevauchent — décide de la
stratégie d'écriture de V3.

**Procédure in-app** : écran Sources → carte « Test de fusion des pas (D8) » →
« Lancer le test ». L'app écrit 500 pas de test sur la fenêtre de pas la plus
fournie du jour, relit le total de la fenêtre, puis supprime la sonde et revérifie.

| Date | Fenêtre | Pas avant | Sonde | Pas après | Interprétation | Nettoyage OK |
|---|---|---|---|---|---|---|
| _à compléter depuis l'appareil_ | — | — | — | — | — | — |

**Stratégie d'écriture V3 (à acter après le test)** :
- si ADDITION → écrire uniquement les écarts (fenêtres sans chevauchement) ;
- si FUSION → écrire des enregistrements correctifs chevauchants sans risque de
  double comptage.

## Flux Decathlon Hub (observation réelle, décembre 2026)

**Constat utilisateur (téléphone)** : Decathlon Hub **n'écrit pas dans Santé
Connect (Health Connect)**, contrairement à ce qui est annoncé. Il
n'interagit qu'avec Google Health / Google Fit.

**Conséquences (confirme et précise CDC §2)** :
- les activités sportives Decathlon arrivent dans Health Connect uniquement
  via le relais Google (agrégées sous provenance Google) ;
- le triage doit donc s'appuyer sur les métadonnées de session (nom, type,
  GPS, FC, plages horaires) et non sur la dataOrigin pour les activités
  Decathlon ;
- à revalider à chaque mise à jour des apps Decathlon : relancer la
  cartographie à l'écran Sources (dataOrigins observées, types écrits).

## Bracelet Google Fitbit Air (préparation, réception à venir)

**Constat / annonce utilisateur** : le bracelet fonctionnera avec Google
Health (pas directement avec Health Connect).

**Notes pour une version suivante (intégration à définir à la réception)** :
- les données transmises par Google/Fitbit Air passeront par le même flux
  Health Connect (agrégatées sous provenance Google) ;
- pistes retenues : **tuile BPM** (fréquence cardiaque du jour / repos) et
  **onglet Santé** regroupant BPM et les autres données du bracelet (SpO2,
  respiration, sommeil… selon ce que Google écrit effectivement dans HC) ;
- `HeartRateRecord` est déjà dans le périmètre de permissions de l'app ;
  étendre à `OxygenSaturationRecord`, `RespiratoryRateRecord`,
  `SleepSessionRecord` selon le contenu réel observé (jamais d'hypothèse :
  cartographier à l'écran Sources à la réception du bracelet).

## Condition de retrait de Google Fit (décision utilisateur)

Retrait de Google Fit accepté **si et seulement si** l'app compte de manière
**fiable** par elle-même : pas, distance et calories de la marche quotidienne
+ métabolisme de base (BMR). Tant que cette fiabilité n'est pas démontrée
(tests de comparaison avec les sources Google), Google Fit reste une source
de référence pour le triage D10.
