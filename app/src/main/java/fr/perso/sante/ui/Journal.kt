package fr.perso.sante.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import java.time.LocalDate

/**
 * Journal des habitudes : ce que tu coches chaque jour (café, alcool, stress…).
 * Enregistré sur le téléphone uniquement, jamais dans Health Connect.
 * Une journée est « remplie » dès que tu l'as touchée, même sans rien cocher :
 * c'est ce qui permet de comparer les jours avec et sans une habitude.
 */
object Journal {
    /** Habitudes proposées tant que tu n'as pas écrit ta liste (dans la langue de l'appli). */
    val DEFAUT: List<String>
        get() = if (Langue.EN) listOf("Coffee after 2 pm", "Alcohol", "Late meal", "Screens in bed", "Stress", "Nap", "Sick")
        else listOf("Café après 14 h", "Alcool", "Repas tardif", "Écrans au lit", "Stress", "Sieste", "Malade")

    private var prefs: SharedPreferences? = null
    /** Change à chaque modification : les écrans qui lisent le journal se mettent à jour. */
    private val version = mutableIntStateOf(0)
    /** null tant que tu n'as pas écrit ta liste : les habitudes par défaut suivent alors la langue. */
    private val etiquettes = mutableStateOf<List<String>?>(null)

    fun charger(context: Context) {
        val p = prefs ?: context.applicationContext
            .getSharedPreferences("journal", Context.MODE_PRIVATE).also { prefs = it }
        etiquettes.value = p.getString("etiquettes", null)
            ?.split("|")?.map { it.trim() }?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
        version.intValue++
    }

    /** Les habitudes proposées, dans l'ordre. */
    val ETIQUETTES: List<String> get() = etiquettes.value ?: DEFAUT

    fun etiquettes(liste: List<String>) {
        val propre = liste.map { it.trim() }.filter { it.isNotBlank() }.distinct().ifEmpty { DEFAUT }
        etiquettes.value = propre
        prefs?.edit()?.putString("etiquettes", propre.joinToString("|"))?.apply()
    }

    private fun cle(d: LocalDate) = "j_$d"

    /** Habitudes cochées ce jour-là. */
    fun du(d: LocalDate): Set<String> {
        version.intValue
        return prefs?.getStringSet(cle(d), null)?.toSet() ?: emptySet()
    }

    /** true si la journée a été remplie (même sans rien cocher). */
    fun rempli(d: LocalDate): Boolean {
        version.intValue
        return prefs?.contains(cle(d)) == true
    }

    fun basculer(d: LocalDate, etiquette: String) {
        val s = du(d).toMutableSet()
        if (!s.remove(etiquette)) s.add(etiquette)
        prefs?.edit()?.putStringSet(cle(d), s)?.apply()
        version.intValue++
    }

    /** Journée remplie sans rien de particulier. */
    fun rienDeSpecial(d: LocalDate) {
        prefs?.edit()?.putStringSet(cle(d), emptySet())?.apply()
        version.intValue++
    }

    /** Toutes les journées remplies. */
    fun tout(): Map<LocalDate, Set<String>> {
        version.intValue
        val p = prefs ?: return emptyMap()
        val res = mutableMapOf<LocalDate, Set<String>>()
        for ((k, v) in p.all) {
            if (!k.startsWith("j_")) continue
            val d = runCatching { LocalDate.parse(k.removePrefix("j_")) }.getOrNull() ?: continue
            res[d] = (v as? Set<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()
        }
        return res
    }
}
