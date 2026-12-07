package com.nathargo.suivi.data.healthconnect

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.nathargo.suivi.domain.activity.ActivityType

/**
 * Mapping des codes ExerciseSession Health Connect vers les types du domaine.
 * Les codes vivent dans le SDK Android ; ce mapper est le seul endroit qui les connaît.
 */
object ExerciseTypeMapper {

    fun fromCode(code: Int): ActivityType = when (code) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> ActivityType.WALKING
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> ActivityType.HIKING
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
        -> ActivityType.RUNNING

        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY,
        -> ActivityType.BIKING

        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        -> ActivityType.SWIMMING

        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING,
        -> ActivityType.STRENGTH_TRAINING

        else -> ActivityType.OTHER
    }
}
