package fr.perso.sante.ui

import androidx.health.connect.client.records.ExerciseSessionRecord as E

fun nomSport(type: Int, titre: String?): String = when (type) {
    E.EXERCISE_TYPE_RUNNING, E.EXERCISE_TYPE_RUNNING_TREADMILL -> tx("Course à pied", "Running")
    E.EXERCISE_TYPE_BIKING, E.EXERCISE_TYPE_BIKING_STATIONARY -> tx("Vélo", "Cycling")
    E.EXERCISE_TYPE_WALKING -> tx("Marche", "Walking")
    E.EXERCISE_TYPE_HIKING -> tx("Randonnée", "Hiking")
    E.EXERCISE_TYPE_SWIMMING_POOL, E.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> tx("Natation", "Swimming")
    E.EXERCISE_TYPE_STRENGTH_TRAINING, E.EXERCISE_TYPE_WEIGHTLIFTING -> tx("Renforcement", "Strength")
    E.EXERCISE_TYPE_YOGA -> tx("Yoga", "Yoga")
    E.EXERCISE_TYPE_ELLIPTICAL -> tx("Elliptique", "Elliptical")
    E.EXERCISE_TYPE_ROWING_MACHINE -> tx("Rameur", "Rowing")
    E.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> tx("Fractionné", "Intervals")
    E.EXERCISE_TYPE_BADMINTON -> "Badminton"
    // « Cardio » sur la Venu 2S arrive sans type précis : c'est du badminton.
    else -> titre?.takeIf { it.isNotBlank() && !it.equals("cardio", ignoreCase = true) } ?: Reglages.NOM_CARDIO
}

enum class Pictogramme { COURSE, VELO, MARCHE, MUSCU, NAGE, RAQUETTE, FRACTIONNE, CARDIO }

fun pictoSport(type: Int): Pictogramme = when (type) {
    E.EXERCISE_TYPE_RUNNING, E.EXERCISE_TYPE_RUNNING_TREADMILL -> Pictogramme.COURSE
    E.EXERCISE_TYPE_BIKING, E.EXERCISE_TYPE_BIKING_STATIONARY -> Pictogramme.VELO
    E.EXERCISE_TYPE_WALKING, E.EXERCISE_TYPE_HIKING -> Pictogramme.MARCHE
    E.EXERCISE_TYPE_STRENGTH_TRAINING, E.EXERCISE_TYPE_WEIGHTLIFTING -> Pictogramme.MUSCU
    E.EXERCISE_TYPE_SWIMMING_POOL, E.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> Pictogramme.NAGE
    E.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> Pictogramme.FRACTIONNE
    E.EXERCISE_TYPE_YOGA, E.EXERCISE_TYPE_ELLIPTICAL, E.EXERCISE_TYPE_ROWING_MACHINE -> Pictogramme.CARDIO
    // Raquette pour les sports de raquette et le « Cardio » sans type de la Venu 2S (ton badminton).
    else -> Pictogramme.RAQUETTE
}

/** Couleur propre à chaque famille de sport (bandeau du détail, pastilles). */
fun couleurSport(type: Int): androidx.compose.ui.graphics.Color = when (pictoSport(type)) {
    Pictogramme.COURSE -> fr.perso.sante.ui.theme.Acier.Orange
    Pictogramme.VELO -> fr.perso.sante.ui.theme.Acier.Cyan
    Pictogramme.MARCHE -> fr.perso.sante.ui.theme.Acier.Vert
    Pictogramme.MUSCU -> fr.perso.sante.ui.theme.Acier.Violet
    Pictogramme.NAGE -> fr.perso.sante.ui.theme.Acier.Bleu
    Pictogramme.RAQUETTE -> fr.perso.sante.ui.theme.Acier.Jaune
    Pictogramme.FRACTIONNE -> fr.perso.sante.ui.theme.Acier.Coeur
    Pictogramme.CARDIO -> fr.perso.sante.ui.theme.Acier.Glace
}

private val A_PIED = setOf(
    E.EXERCISE_TYPE_RUNNING, E.EXERCISE_TYPE_RUNNING_TREADMILL, E.EXERCISE_TYPE_WALKING, E.EXERCISE_TYPE_HIKING,
)
private val NAGE = setOf(E.EXERCISE_TYPE_SWIMMING_POOL, E.EXERCISE_TYPE_SWIMMING_OPEN_WATER)

fun fr.perso.sante.data.Workout.estAPied(): Boolean = type in A_PIED

/** Allure : min/km à pied, min/100 m en natation. Null pour les autres sports ou sans distance. */
fun fr.perso.sante.data.Workout.allure(): String? {
    val d = distanceM?.takeIf { it > 50 } ?: return null
    val s = duration.seconds.toDouble()
    return when {
        estAPied() && d > 200 -> "${mmss(s / (d / 1000))} /km"
        type in NAGE -> "${mmss(s / (d / 100))} /100 m"
        else -> null
    }
}

/** Allure en secondes par km (à pied), pour comparer deux séances. */
fun fr.perso.sante.data.Workout.secondesParKm(): Double? =
    distanceM?.takeIf { it > 200 && estAPied() }?.let { duration.seconds / (it / 1000) }

/** Vitesse moyenne en km/h, pour les sports sans allure (vélo, rameur…). */
fun fr.perso.sante.data.Workout.vitesseKmh(): Double? =
    distanceM?.takeIf { it > 200 && allure() == null && duration.seconds > 0 }?.let { it / 1000 / (duration.seconds / 3600.0) }

/** Cadence moyenne (pas par minute), pour la marche et la course. */
fun fr.perso.sante.data.Workout.cadence(): Long? =
    pas?.takeIf { estAPied() && duration.toMinutes() > 0 }?.let { it / duration.toMinutes() }

fun mmss(secondes: Double): String {
    val t = secondes.toLong()
    return "${t / 60}:${"%02d".format(t % 60)}"
}

/**
 * Charge de la séance (méthode d'Edwards) : minutes en zone 1 × 1 + zone 2 × 2 … + zone 5 × 5.
 * Une heure tranquille en zone 2 donne environ 120.
 */
fun fr.perso.sante.data.HrZones.charge(): Int =
    zones.withIndex().sumOf { (i, d) -> d.seconds / 60.0 * (i + 1) }.toInt()

fun libelleCharge(c: Int): String = when {
    c < 40 -> tx("légère", "light")
    c < 100 -> tx("modérée", "moderate")
    c < 180 -> tx("soutenue", "hard")
    else -> tx("très forte", "very hard")
}
