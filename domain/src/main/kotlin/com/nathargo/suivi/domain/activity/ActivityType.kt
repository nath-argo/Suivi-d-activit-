package com.nathargo.suivi.domain.activity

/**
 * Types d'activité (CDC §4.4, D4) : classification utilisée pour les jours de
 * sport de la semaine (la marche quotidienne seule est exclue, la randonnée
 * compte comme sport — demande utilisateur) et pour le libellé des sessions
 * importées.
 *
 * Le mapping depuis les codes ExerciseSession de Health Connect est fait dans
 * la couche data (les codes vivent dans le SDK Android, pas dans :domain).
 */
enum class ActivityType(val label: String, val isSport: Boolean) {
    WALKING("Marche", false),
    HIKING("Randonnée", true),
    RUNNING("Course à pied", true),
    BIKING("Vélo", true),
    SWIMMING("Natation", true),
    STRENGTH_TRAINING("Musculation", true),
    OTHER_SPORT("Autre sport", true),
    OTHER("Autre activité", true),
}
