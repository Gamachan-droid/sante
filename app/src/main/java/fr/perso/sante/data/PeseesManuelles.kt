package fr.perso.sante.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import java.time.Instant

/**
 * Pesées saisies à la main dans l'appli (sans balance connectée).
 * Enregistrées sur le téléphone uniquement : rien n'est écrit dans Health Connect.
 */
object PeseesManuelles {
    private var prefs: SharedPreferences? = null
    private val liste = mutableStateOf<List<BodyMeasure>>(emptyList())

    /** Toutes les pesées saisies, de la plus ancienne à la plus récente. */
    val TOUTES: List<BodyMeasure> get() = liste.value

    fun charger(context: Context) {
        val p = prefs ?: context.applicationContext.getSharedPreferences("pesees", Context.MODE_PRIVATE).also { prefs = it }
        val res = mutableListOf<BodyMeasure>()
        for ((cle, valeur) in p.all) {
            if (!cle.startsWith("p_")) continue
            val ms = cle.removePrefix("p_").toLongOrNull() ?: continue
            val kg = (valeur as? Float)?.toDouble() ?: continue
            res += BodyMeasure(Instant.ofEpochMilli(ms), kg)
        }
        liste.value = res.sortedBy { it.time }
    }

    fun ajouter(kg: Double, quand: Instant = Instant.now()) {
        prefs?.edit()?.putFloat("p_${quand.toEpochMilli()}", kg.toFloat())?.apply()
        liste.value = (liste.value + BodyMeasure(quand, kg)).sortedBy { it.time }
    }

    fun supprimer(m: BodyMeasure) {
        prefs?.edit()?.remove("p_${m.time.toEpochMilli()}")?.apply()
        liste.value = liste.value.filter { it.time != m.time }
    }
}
