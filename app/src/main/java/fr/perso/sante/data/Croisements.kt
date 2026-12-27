package fr.perso.sante.data

import java.time.Instant
import java.time.LocalDate

/** Une nuit et ce qui l'entoure, pour les vues croisées. */
data class NuitInfo(
    /** Jour du réveil. */
    val reveil: LocalDate,
    val coucher: Instant,
    val sommeilH: Double,
    val profondMin: Long,
    /** FC au repos du jour du réveil. */
    val fcRepos: Double?,
    /** Une séance s'est terminée dans les 12 h avant le coucher. */
    val apresSeance: Boolean,
) : java.io.Serializable

/** Moyennes du lundi au vendredi face au samedi et dimanche. */
data class SemaineWeekend(
    val pasSemaine: Double?,
    val pasWeekend: Double?,
    val sommeilSemaine: Double?,
    val sommeilWeekend: Double?,
    /** Heure de coucher moyenne, en heures depuis midi la veille (ex. 11,5 = 23 h 30). */
    val coucherSemaine: Double?,
    val coucherWeekend: Double?,
) : java.io.Serializable

/** Score et VFC d'une nuit (jour du réveil), pour croiser avec le journal. */
data class NuitNote(val score: Int, val vfc: Double?) : java.io.Serializable

/** Un groupe de journées et la moyenne des nuits qui les suivent. */
data class GroupeNuits(
    val nom: String,
    val jours: Int,
    val score: Double?,
    val dureeH: Double?,
    val profondMin: Double?,
    val pasMoy: Double? = null,
    val activiteMoy: Double? = null,
) : java.io.Serializable

/** Activité de la journée et séances, face au score de la nuit suivante (90 jours). */
data class ActiviteSommeil(
    /** Journées calmes, moyennes et actives (tiers selon tes pas et minutes d'activité). */
    val parActivite: List<GroupeNuits>,
    /** Séance le soir, séance en journée, pas de séance. */
    val parSeance: List<GroupeNuits>,
    /** Score et VFC de chaque nuit, par jour du réveil. */
    val notes: Map<LocalDate, NuitNote>,
) : java.io.Serializable
