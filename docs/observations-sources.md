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
