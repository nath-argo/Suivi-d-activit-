# Suivi d'activité — APK V0.2.9 (release minifiée)

APK **release** (R8 minifié, signé clé debug) construit depuis la branche [`livrable-1`](https://github.com/nath-argo/Suivi-d-activit-/tree/livrable-1) (PR #1).

## Installation

1. Télécharger [Suivi-V0.2.9-release.apk](https://github.com/nath-argo/Suivi-d-activit-/raw/apk/v0-poc/Suivi-V0.2.9-release.apk)
2. L'ouvrir sur le téléphone (Android 9 / API 28 minimum) — s'installe par-dessus les 0.2.x (même signature, versionCode 12)
3. Vérifier l'empreinte SHA-256 : [SHA256SUMS](https://github.com/nath-argo/Suivi-d-activit-/blob/apk/v0-poc/SHA256SUMS)

Si « problème lors de l'analyse du package » : retélécharger (téléchargement incomplet).

## Contenu V0.2.9 (0.2.9-v0)

- **Saisie au format strict « 24,5 »** : chiffres et virgule décimale uniquement —
  point décimal, espace ou autre caractère interdit ⇒ champ en rouge et
  enregistrement bloqué (les mesures pré-remplies s'affichent aussi à virgule).
- **Calories de marche recalculées par lap** : pour chaque lap de la vue Jour —
  distance mesurée (enregistrements de distance chevauchants) sinon estimée
  (foulée 0,413 × taille), kcal nettes = MET (vitesse réelle du lap) × poids × durée
  − BMR × durée (jamais négatif, cf. CDC D7).
- **Sport cette semaine listé** : la carte affiche la liste des séances sportives
  de la semaine (hors marche et randonnée) — type, jour, horaire début-fin,
  distance, calories, pas ; cliquable vers la fiche d'activité.
- **Listes élargies** : séparateurs entre les activités (accueil + détail du jour),
  lignes plus aérées.
- **Âge importable depuis le profil du téléphone** : Santé Connect n'expose pas
  la date de naissance ; lecture `ContactsContract.Profile` (permission Contacts
  demandée uniquement au geste, refus géré proprement).
- **Corrections d'audit v0.2.8 intégrées** (N1–N8) : permissions d'écriture
  déclarées, écriture idempotente sans doublon, BMR par créneau corrigé,
  ancre du jour réactive à minuit, migration non destructive.
