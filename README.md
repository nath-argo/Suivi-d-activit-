# Suivi d'activité — APK V1.1-beta (release minifiée)

APK **release** (R8 minifié, signé clé debug) construit depuis la branche [`livrable-1`](https://github.com/nath-argo/Suivi-d-activit-/tree/livrable-1) (PR #1).

## Installation

1. Télécharger [Suivi-V1.1-beta.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V1.1-beta.apk)
2. L'ouvrir sur le téléphone (Android 9 / API 28 minimum) — s'installe par-dessus les versions précédentes (même signature, versionCode 14)
3. Vérifier l'empreinte SHA-256 : [SHA256SUMS](https://github.com/nath-argo/Suivi-d-activit-/blob/apk/v0-poc/SHA256SUMS)

Si « problème lors de l'analyse du package » : retélécharger (téléchargement incomplet).

## Contenu V1.1-beta (versionCode 14)

**Versioning** : V1.0-beta est une version **build** (vibe code) — V0 = alpha, V1 = beta ;
les versions audit et release du même numéro seront créées par l'outil d'audit puis le
3ᵉ vérificateur.

- **R5 — calories d'activité recalculées par l'app** : la marche journalière est
  recalculée (MET selon vitesse supposée 4,5 km/h, net = MET×poids×h − BMR×h) sur
  la distance importée hors sessions sportives (D4), sinon dérivée des pas
  (foulée 0,413×taille) ; valeur importée en repli uniquement. 21 km ne donnent
  plus 192 kcal mais ≈ 970 kcal nettes (cf. `docs/regles-calcul-v1.md` §5.1).
- **Sport de la semaine** : la case affiche un indicateur « N j / 7 » (jours
  distincts avec séance sportive, hors marche et randonnée) ; la liste complète
  des séances (type, jour, horaire, km, kcal, pas) est dans un écran dédié,
  cliquable vers la fiche d'activité.
- **Données corporelles** : profil réduit au résumé (« 25 ans · Homme »), édition
  dans le menu ⋮ ; deux graphes séparés Poids (kg) et Masse grasse (%), abscisse
  = dates, tracé animé ; provenance « saisie manuelle ».
- **Graphes animés (style Google Health)** : barres qui montent à chaque
  changement, transition fondu + glissement entre graphes, transitions de pages
  (glissement + fondu) dans toute l'app, squelette de barres ondulantes pendant
  le chargement d'une période.
- **Vue Mois** : tronquée au jour en cours (pas de bulles pour les jours futurs).
- **Accueil** : tuiles « Énergie dépensée / Nombre de pas / Distance parcourue »
  sans badge de provenance, ouverture directe sur la vue JOUR du détail ;
  bouton « Aujourd'hui » dans le détail ; tirer-pour-actualiser fiable.
- **Nouveau logo** : coureur dont la tête est un cœur, dégradé Material You sur
  fond uni, icône thémée Android 13+.
- **Base V0.2.9** : saisie « 24,5 » stricte, kcal nettes par lap, âge importable
  depuis le profil du téléphone, corrections d'audit v0.2.8.

### Ajouts V1.1-beta

- **Test de fusion des pas (CDC D8)** : carte « Lancer le test » dans l'écran
  Sources — sonde de 500 pas écrite sur la fenêtre la plus fournie du jour,
  total relu avant/après, sonde supprimée. Interprétation affichée
  (ADDITION / FUSION / PARTIEL) → décide de la stratégie d'écriture de V3 ;
  résultat à consigner dans `docs/observations-sources.md`.
- **Graphes Poids / Masse grasse** : échelle du bas vers le haut, abscisse =
  date réelle des enregistrements, mesure unique = point seul (courbe reliée
  dès 2 mesures).
- **Swipe horizontal** entre Activités ↔ Données corporelles, avec
  prévisualisation de l'écran voisin (menu latéral inutile pour changer).
- **Total en valeur** : pastille ronde colorée, valeur grande et en gras
  (jour, semaine, mois, année) ; totaux des listes en gras.
