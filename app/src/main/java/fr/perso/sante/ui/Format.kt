package fr.perso.sante.ui

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val FR: Locale get() = Langue.locale
private val zone get() = ZoneId.systemDefault()

fun Double.fr(decimales: Int = 1): String = String.format(FR, "%.${decimales}f", this)
fun Long.milliers(): String = String.format(FR, "%,d", this).replace(' ', ' ').replace(' ', ' ')

fun Duration.heures(): String =
    if (Langue.EN) "${toHours()}h ${String.format(FR, "%02d", toMinutesPart())}"
    else "${toHours()} h ${String.format(FR, "%02d", toMinutesPart())}"
fun Duration.chrono(): String =
    if (toHours() > 0) "${toHours()}:${String.format(FR, "%02d", toMinutesPart())}"
    else "${toMinutes()}:${String.format(FR, "%02d", toSecondsPart())}"

fun Instant.heure(): String = DateTimeFormatter.ofPattern("HH:mm", FR).format(atZone(zone))

fun Instant.jourRelatif(): String {
    val d = atZone(zone).toLocalDate()
    val jours = ChronoUnit.DAYS.between(d, LocalDate.now(zone))
    return when (jours) {
        0L -> tx("aujourd'hui", "today")
        1L -> tx("hier", "yesterday")
        else -> DateTimeFormatter.ofPattern("EEE d MMM", FR).format(d)
    }
}

fun LocalDate.court(): String = DateTimeFormatter.ofPattern("d MMM", FR).format(this)
fun LocalDate.longue(): String = DateTimeFormatter.ofPattern("d MMM yyyy", FR).format(this)
fun LocalDate.entete(): String = DateTimeFormatter.ofPattern("EEEE d MMMM", FR).format(this).uppercase(FR)

fun signe(v: Double, decimales: Int = 1, unite: String = ""): String =
    (if (v > 0) "+" else if (v < 0) "−" else "") + kotlin.math.abs(v).fr(decimales) + unite

/**
 * Où en est l'objectif de poids : ce qu'il reste, et la date estimée au rythme actuel.
 * [penteParJour] : évolution du poids en kg par jour (négative si tu perds).
 */
fun estimationPoids(dernier: Double, cible: Double, penteParJour: Double?): String {
    val reste = cible - dernier
    if (kotlin.math.abs(reste) < 0.3) return tx("Objectif atteint !", "Goal reached!")
    val texteReste = tx("reste ", "") + signe(reste, 1, " kg") + tx("", " to go")
    if (penteParJour == null || penteParJour == 0.0 || (reste > 0) != (penteParJour > 0)) {
        return texteReste + tx(" · tendance actuelle dans l'autre sens", " · current trend going the other way")
    }
    val jours = (reste / penteParJour).toLong()
    if (jours > 730) return texteReste + tx(" · plus de 2 ans au rythme actuel", " · over 2 years at the current pace")
    val date = LocalDate.now(zone).plusDays(jours)
    return texteReste + tx(" · vers le ", " · around ") + DateTimeFormatter.ofPattern("d MMM yyyy", FR).format(date)
}
