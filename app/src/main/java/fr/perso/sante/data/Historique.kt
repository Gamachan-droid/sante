package fr.perso.sante.data

import java.time.Instant
import java.time.LocalDate

/** Les tuiles de l'écran Jour qui ont un historique. */
enum class Mesure { FC, SOMMEIL, PAS, INTENSITE, ACTIVITE, DISTANCE, POIDS }

enum class Vue(val libelle: String, val jours: Long) {
    JOUR("Jour", 1),
    SEMAINE("Semaine", 7),
    MOIS("Mois", 30),
}

/**
 * Une journée dans les vues Semaine et Mois.
 * [valeur] : la valeur principale (FC au repos, heures de sommeil, pas, minutes, km, kg).
 * [bas] / [haut] : FC min et max du jour, ou masse grasse (%) dans [haut] pour le poids.
 * [segments] : minutes de chaque phase de sommeil (profond, léger, paradoxal, éveil).
 */
data class JourStat(
    val date: LocalDate,
    val valeur: Double?,
    val bas: Double? = null,
    val haut: Double? = null,
    val segments: List<Float>? = null,
    val detail: String? = null,
) : java.io.Serializable

/** Une phase de sommeil, pour l'hypnogramme. Type : 0 éveil, 1 léger, 2 profond, 3 paradoxal. */
data class PhaseNuit(val debut: Instant, val fin: Instant, val type: Int) : java.io.Serializable

/** Le détail d'une seule journée (vue Jour). */
data class DetailJour(
    val date: LocalDate,
    val courbe: List<PointH> = emptyList(),
    val parHeure: List<Double> = emptyList(),
    val phases: List<PhaseNuit> = emptyList(),
    val nuit: SleepNight? = null,
    val pesees: List<BodyMeasure> = emptyList(),
    val composition: BodyMeasure? = null,
    /** Chiffres clés affichés sous le graphique : libellé → valeur. */
    val resume: List<Pair<String, String>> = emptyList(),
) : java.io.Serializable
