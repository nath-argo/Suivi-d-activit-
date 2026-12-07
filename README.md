# Suivi d'activité — APK publiés

APK signés (release) de la branche `livrable-1`. Installez en autorisant
l'installation depuis cette source ; Play Protect peut afficher
« Problème lors de l'analyse du package » juste après l'installation :
ce message disparaît de lui-même une fois l'analyse terminée.

## Suivi-V1.11-beta-build.apk (versionCode 24)

SHA-256 : `231729fe8ac13d9a11a0c22f0ed52e41d96dc3f346158d52bd237983a9086e01`

Contenu du cycle (indicateurs du jour débloqués) :

- **Indicateurs journaliers qui restaient figés** : cause trouvée — une ligne
  du jour d'origine Santé Connect bloquait définitivement le recomptage du
  téléphone (verrou sans expiration) ; si les sources de référence ne
  publiaient plus ensuite, pas / distance / calories restaient sur la valeur
  du matin toute la journée. Désormais le verrou ne s'applique que si la
  ligne Santé Connect est fraîche (fenêtre de 10 min, règle pure
  `DayLinePolicy` testée) ; au-delà, le podomètre du téléphone reprend le
  comptage, et Santé Connect reprend la main dès qu'il republie (une seule
  source à la fois, jamais de somme).
- Conservé : graphes et listes du jour (laps de pas détaillés, séances +
  marche quotidienne + total, barres horaires 30 min), compteur rafraîchi
  périodiquement (3 min) avec garde anti-écrasement, synchro sans silence
  (raison affichée, timeout 60 s), tuiles sans double cercle avec
  enroulement continu, logo cœur + éclair adaptatif.

### Vérification

145 tests unitaires verts · `apksigner verify` OK ·
`aapt2 dump badging` : versionCode='24' versionName='1.11-beta'
