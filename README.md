# APK — Suivi d'activité

APKs publiés par **Vibe Code** (ce canal). Rappel versioning : tant que c'est
Vibe Code qui publie, ce sont des versions **build** (`VX.Y… build`) — jamais
release ni audit, qui proviennent d'autres outils ayant accès au projet.

## Suivi-V1.6-beta-build.apk

- **Version** : V1.6-beta (build), versionCode 19 — publiée le 07/12/2026
- **SHA-256** : `1828f71319b07df10c64ec97678398da7215e135b6aa9ae99f4411cc6bd1aa28`
- **Contenu du cycle V1.6** :
  - **UI adaptative** (guide Android adaptive apps) : en fenêtre réduite
    (flottante / écran partagé) les tuiles rétrécissent et les chiffres
    s'auto-réduisent au lieu d'être coupés ; en paysage / fenêtre large
    (≥ 600 dp), les indicateurs s'empilent à gauche et les activités du
    jour passent à droite ;
  - **graphique du jour branché sur la couche résultat** : calories
    calculées par l'app (BMR lissé + MET marche + règle ±20 % des séances),
    répartition au prorata du temps des enregistrements longs (plus de
    barre géante à 00:00), repli du total pour les jours passés,
    étiquettes d'échelle alignées au pixel sur les graduations ;
  - **la randonnée compte comme sport** (jours de sport, séances, MET 6.0,
    pas soustraits de la marche) — seule la marche quotidienne est exclue ;
  - tuile « Sport cette semaine » : valeur / objectif, et derrière la
    fenêtre : N séance(s) synchronisée(s) cette semaine (hors marche) ;
  - icône Distance recentrée et agrandie (l'épingle était coupée) ;
  - retour visible dans l'onglet Synchro : bulles « Synchronisation en
    cours… » / « Déjà synchronisé à HH:mm », relance systématique après
    permissions, bouton sync plat coloré transparent, conteneurs tonaux
    Material You sur les tuiles de l'accueil.
- Contenu des cycles antérieurs (V1.5, V1.4, V1.3) : 3 indicateurs sur une
  ligne à double anneau, bouton « Aujourd'hui » discret, tiroir en groupes,
  tirage vers le bas généralisé.

## Installation

1. Télécharger `Suivi-V1.6-beta-build.apk`.
2. Vérifier le SHA-256 (fichier `SHA256SUMS`).
3. Autoriser l'installation d'APK de cette source, puis installer
   (si Play Protect affiche « Problème lors de l'analyse du package »,
   patienter puis réessayer — l'analyse peut prendre du temps).

Les versions antérieures (V1.0-beta à V1.4-beta) sont conservées dans
l'historique git de cette branche.
