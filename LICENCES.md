# Licences

**Suivi d'activité** est un projet personnel (© 2026, tous droits réservés).
Le code source de l'application n'utilise aucune dépendance Google directe
hors Santé Connect (CDC §0) ; aucun service Google n'est appelé par l'app.

## Composants tiers utilisés

| Composant | Licence |
|---|---|
| AndroidX / Jetpack — Compose, Room, Navigation, Lifecycle, Security Crypto | Apache License 2.0 |
| `androidx.health.connect:connect-client` (Santé Connect) | Apache License 2.0 |
| Dagger Hilt (injection de dépendances) | Apache License 2.0 |
| Kotlin & kotlinx.coroutines (JetBrains) | Apache License 2.0 |
| Android Gradle Plugin / Kotlin Gradle Plugin (outillage de build) | Apache License 2.0 |

Les licences complètes sont disponibles dans les dépôts respectifs de ces
bibliothèques (https://androidx.dev, https://dagger.dev, https://kotlinlang.org).
À partir de la V1.2, cette liste est également consultable dans l'application :
panneau latéral → « Licences ».

## Données

Les données de santé importées via Santé Connect restent sur l'appareil et
appartiennent à l'utilisateur ; la provenance d'origine est conservée pour
chaque enregistrement (traçabilité CDC §0.1).
