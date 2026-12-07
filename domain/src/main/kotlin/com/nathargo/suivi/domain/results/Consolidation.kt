package com.nathargo.suivi.domain.results

import com.nathargo.suivi.domain.activity.ActivityType
import com.nathargo.suivi.domain.history.StatMetric
import java.time.LocalDate

/**
 * Règles de consolidation (couche résultat) : à partir des données importées
 * (agrégat journalier + sessions) et du comptage téléphone, produit le
 * [DailyResult] nettoyé d'une journée.
 *
 * Règles appliquées (docs/regles-calcul-v1.md) :
 * - C1 : l'agrégat journalier importé (Health Connect) prime sur le comptage
 *   téléphone pour les jours passés ; le jour courant reste l'estimation
 *   continue du téléphone tant qu'aucun import ne le couvre ;
 * - C2 (D4) : les pas enregistrés pendant une session sportive sont soustraits
 *   de la marche quotidienne (jamais comptés deux fois) ;
 * - R5 (V1, remplace C3) : calories d'activité recalculées par l'app — marche
 *   depuis la distance (MET × poids × durée, vitesse supposée 4,5 km/h sur la
 *   journée) + sessions sportives (source adoptée dans ±20 % du recalcul, sinon
 *   recalcul) ; la valeur ActiveCaloriesBurned importée ne sert que de repli
 *   (pas de poids ou pas de distance) et de contrôle ;
 * - C4 : les provenances de toutes les sources contributrices sont conservées ;
 * - C5 : une journée sans aucune source n'est pas un zéro : hasData = false.
 */
object Consolidation {

    /** Donnée brute journalière (agrégat importé ou estimation téléphone). */
    data class ImportedDay(
        val date: LocalDate,
        val steps: Int,
        val distanceKm: Double,
        val netKcal: Double,
        val grossKcal: Double,
        val bmrKcal: Double,
        val provenanceLabel: String,
    )

    /** Session importée (Health Connect), valeur déjà agrégée sur sa plage. */
    data class SessionInfo(
        val startMillis: Long,
        val endMillis: Long,
        val type: ActivityType,
        val steps: Int,
        val distanceKm: Double,
        val activeKcal: Double,
        val totalKcal: Double,
        val origin: String,
        val avgSpeedKmh: Double = 0.0,
    ) {
        val durationMinutes: Long get() = (endMillis - startMillis).coerceAtLeast(0L) / 60000
    }

    /**
     * Calories effectives d'une session sportive (D5/D7) : la valeur source est
     * conservée dans ±20 % du recalcul MET, sinon remplacée par le recalcul.
     * Sans profil (poids inconnu), la valeur source est gardée telle quelle.
     */
    fun effectiveSessionKcal(session: SessionInfo, weightKg: Double?, bmrPerHour: Double): Double {
        if (!session.type.isSport || weightKg == null || weightKg <= 0.0) return session.activeKcal
        val recalculated = com.nathargo.suivi.domain.calories.SportCalories.netKcal(
            type = session.type,
            speedKmh = if (session.avgSpeedKmh > 0.0) session.avgSpeedKmh
            else if (session.distanceKm > 0.0 && session.durationMinutes > 0) {
                session.distanceKm / (session.durationMinutes / 60.0)
            } else {
                0.0
            },
            weightKg = weightKg,
            bmrPerHour = bmrPerHour,
            durationMinutes = session.durationMinutes,
        )
        return com.nathargo.suivi.domain.calories.SportCalories.adoptSourceOrRecalculated(
            session.activeKcal,
            recalculated,
        )
    }

    /**
     * Brut et net d'affichage d'une session (règle R5.2, « brut et net ») :
     * - brut = TotalCaloriesBurned de la source (BMR inclus) ;
     * - net = ActiveCaloriesBurned si la source le publie ; sinon déduit du
     *   brut : net = brut − BMR horaire × durée, jamais négatif. Le cas
     *   « totales 196, active 0 » de Google Fit (la source n'écrit pas le
     *   séparé) tombe ici : le 196 contient le BMR de la période, il n'est pas
     *   une énergie d'activité.
     * Sessions sportives : la règle D5 (±20 %) s'applique au net comme avant.
     */
    fun sessionDisplayKcal(
        session: SessionInfo,
        weightKg: Double?,
        bmrPerHour: Double,
    ): Pair<Double, Double> {
        val hours = session.durationMinutes / 60.0
        return if (session.type.isSport) {
            val net = effectiveSessionKcal(session, weightKg, bmrPerHour)
            val brut = session.totalKcal.takeIf { it > 0.0 } ?: (net + bmrPerHour * hours)
            net to brut
        } else {
            val brut = session.totalKcal.takeIf { it > 0.0 } ?: session.activeKcal
            val net = session.activeKcal.takeIf { it > 0.0 }
                ?: (brut - bmrPerHour * hours).coerceAtLeast(0.0)
            net to brut
        }
    }

    fun consolidate(
        day: ImportedDay?,
        sessions: List<SessionInfo>,
        weightKg: Double? = null,
        bmrPerHour: Double = 0.0,
        heightCm: Double? = null,
    ): DailyResult {
        val sportSessions = sessions.filter { it.type.isSport }

        val importedSteps = day?.steps ?: 0
        val steps = if (importedSteps > 0) importedSteps else sessions.sumOf { it.steps }
        val walkingSteps = (steps - sportSessions.sumOf { it.steps }).coerceAtLeast(0)

        val importedDistance = day?.distanceKm ?: 0.0
        val distanceKm = if (importedDistance > 0.0) importedDistance else sessions.sumOf { it.distanceKm }

        // R5 (regles-calcul-v1 §5.1/§2) : les calories d'activité affichées sont
        // TOUJOURS recalculées par l'app quand c'est possible. Constat v0.2.9 :
        // ActiveCaloriesBurned de Google Fit est gravement sous-estimé dans
        // Santé Connect (21 km de marche publiés pour 192 kcal au lieu de ~970,
        // repère 0,5 kcal/km/kg) — la valeur importée ne sert que de repli et
        // de contrôle, jamais d'affichage direct.
        val sportDistanceKm = sportSessions.sumOf { it.distanceKm }
        val walkingDistanceKm = when {
            importedDistance > 0.0 -> (importedDistance - sportDistanceKm).coerceAtLeast(0.0)
            heightCm != null && heightCm > 0.0 ->
                com.nathargo.suivi.domain.steps.StepMetrics.distanceKm(walkingSteps, heightCm)
            else -> 0.0
        }
        val walk = weightKg?.takeIf { it > 0.0 && walkingDistanceKm > 0.0 }
            ?.let {
                com.nathargo.suivi.domain.calories.WalkingCalories.dayWalk(
                    distanceKm = walkingDistanceKm,
                    weightKg = it,
                    bmrPerHour = bmrPerHour,
                )
            }

        // Sessions non sportives sans distance (yoga, renforcement…) : ni la
        // marche recalculée ni le sport ne les couvre — leurs calories sont
        // ajoutées telles quelles (provenance conservée).
        val extraSessions = sessions.filter { !it.type.isSport && it.distanceKm <= 0.0 }
        val extraNet = extraSessions.sumOf { it.activeKcal }
        val extraGross = extraSessions.sumOf { it.totalKcal.takeIf { t -> t > 0.0 } ?: it.activeKcal }

        val importedNet = day?.netKcal ?: 0.0
        val importedGross = day?.grossKcal ?: 0.0
        val sportNet = sportSessions.sumOf { effectiveSessionKcal(it, weightKg, bmrPerHour) }
        val netKcal = when {
            walk != null -> walk.netKcal + sportNet + extraNet
            importedNet > 0.0 -> importedNet
            else -> sessions.sumOf { session ->
                if (session.type.isSport) {
                    effectiveSessionKcal(session, weightKg, bmrPerHour)
                } else {
                    session.activeKcal
                }
            }
        }
        val grossKcal = when {
            walk != null -> {
                val sportGross = sportSessions.sumOf {
                    it.totalKcal.takeIf { t -> t > 0.0 } ?: effectiveSessionKcal(it, weightKg, bmrPerHour)
                }
                walk.grossKcal + sportGross + extraGross
            }
            importedGross > 0.0 -> importedGross
            else -> sessions.sumOf { it.totalKcal }.takeIf { it > 0.0 } ?: netKcal
        }

        val provenances = buildSet {
            day?.provenanceLabel?.takeIf { it.isNotBlank() }?.let { add(it) }
            sessions.forEach { session -> session.origin.takeIf { it.isNotBlank() }?.let { add(it) } }
        }

        return DailyResult(
            date = day?.date ?: LocalDate.MIN,
            steps = steps,
            walkingSteps = walkingSteps,
            walkingDistanceKm = walkingDistanceKm,
            distanceKm = distanceKm,
            netKcal = netKcal,
            grossKcal = grossKcal,
            bmrKcal = day?.bmrKcal ?: 0.0,
            sportSessions = sportSessions.size,
            sportKcal = sportSessions.sumOf { session -> effectiveSessionKcal(session, weightKg, bmrPerHour) },
            sportMinutes = sportSessions.sumOf { it.durationMinutes },
            provenances = provenances,
            hasData = day != null || sessions.isNotEmpty(),
        )
    }

    /**
     * Jour en cours : BMR lissé par demi-heure (1/48 du jour par créneau écoulé).
     * Les pas, la distance et les calories d'activité sont des compteurs réels
     * déjà partiels — seul le BMR est proraté. Les jours passés gardent le BMR
     * complet (règle C6).
     */
    fun prorateBmrToDayProgress(result: DailyResult, minuteOfDay: Int): DailyResult =
        result.copy(
            bmrKcal = com.nathargo.suivi.domain.calories.Bmr.elapsedKcal(result.bmrKcal, minuteOfDay),
        )
}

/** Lecture d'un résultat consolidé par métrique (graphiques, tuiles, stats). */
fun StatMetric.valueOf(result: DailyResult): Double = when (this) {
    StatMetric.STEPS -> result.steps.toDouble()
    StatMetric.DISTANCE_KM -> result.distanceKm
    StatMetric.CALORIES_TOTAL -> result.totalKcal
    StatMetric.CALORIES_BMR -> result.bmrKcal
    StatMetric.CALORIES_ACTIVE_NET -> result.netKcal
    StatMetric.CALORIES_ACTIVE_GROSS -> result.grossKcal
}
