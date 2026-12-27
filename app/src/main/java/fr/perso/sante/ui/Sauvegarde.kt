package fr.perso.sante.ui

import android.content.Context
import android.net.Uri
import fr.perso.sante.data.PeseesManuelles
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Sauvegarde et restauration des données propres à l'appli, dans un fichier JSON choisi par l'utilisateur :
 * réglages, journal des habitudes, pesées saisies à la main, historiques importés (Withings, Garmin, Samsung) et disposition des tuiles.
 * Les données de Health Connect n'y sont pas : l'appli ne fait que les lire.
 */
object Sauvegarde {
    /** Les fichiers de réglages de l'appli (SharedPreferences). */
    private val FICHIERS = listOf("reglages", "journal", "pesees", "disposition_tuiles", "pesees_importees", "historique_importe")
    private const val VERSION = 1

    /** Ce que contient un fichier de sauvegarde, montré avant de restaurer. */
    data class Apercu(val date: Instant?, val pesees: Int, val joursJournal: Int, val contenu: JSONObject)

    fun nomFichier(): String = "sante-sauvegarde-${java.time.LocalDate.now()}.json"

    fun exporter(context: Context, uri: Uri) {
        val fichiers = JSONObject()
        for (nom in FICHIERS) {
            val prefs = context.getSharedPreferences(nom, Context.MODE_PRIVATE)
            val o = JSONObject()
            for ((cle, valeur) in prefs.all) {
                val e = JSONObject()
                when (valeur) {
                    is Boolean -> e.put("t", "b").put("v", valeur)
                    is Int -> e.put("t", "i").put("v", valeur)
                    is Long -> e.put("t", "l").put("v", valeur)
                    is Float -> e.put("t", "f").put("v", valeur.toDouble())
                    is String -> e.put("t", "s").put("v", valeur)
                    is Set<*> -> e.put("t", "set").put("v", JSONArray(valeur.filterIsInstance<String>()))
                    else -> continue
                }
                o.put(cle, e)
            }
            fichiers.put(nom, o)
        }
        val racine = JSONObject()
            .put("appli", "sante")
            .put("version", VERSION)
            .put("date", Instant.now().toString())
            .put("fichiers", fichiers)
        val sortie = context.contentResolver.openOutputStream(uri, "wt") ?: error(tx("Impossible d'écrire le fichier", "Can't write the file"))
        sortie.bufferedWriter().use { it.write(racine.toString(2)) }
        Reglages.sauvegardeFaite()
    }

    /** Lit un fichier de sauvegarde ; erreur si ce n'est pas une sauvegarde de l'appli. */
    fun lire(context: Context, uri: Uri): Apercu {
        val texte = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error(tx("Impossible de lire le fichier", "Can't read the file"))
        val racine = JSONObject(texte)
        require(racine.optString("appli") == "sante") { tx("Ce fichier n'est pas une sauvegarde de l'appli Santé.", "This file isn't a Santé backup.") }
        val fichiers = racine.getJSONObject("fichiers")
        fun compte(nom: String, prefixe: String): Int {
            val o = fichiers.optJSONObject(nom) ?: return 0
            return o.keys().asSequence().count { it.startsWith(prefixe) }
        }
        return Apercu(
            date = runCatching { Instant.parse(racine.getString("date")) }.getOrNull(),
            pesees = compte("pesees", "p_"),
            joursJournal = compte("journal", "j_"),
            contenu = fichiers,
        )
    }

    /**
     * Remplace les données de l'appli par celles de la sauvegarde, puis les recharge.
     * Renvoie un résumé relu dans le téléphone après écriture, pour confirmer ce qui est en place.
     */
    fun restaurer(context: Context, a: Apercu): String {
        for (nom in FICHIERS) {
            val o = a.contenu.optJSONObject(nom) ?: continue
            val ed = context.getSharedPreferences(nom, Context.MODE_PRIVATE).edit().clear()
            for (cle in o.keys()) {
                val e = o.getJSONObject(cle)
                when (e.getString("t")) {
                    "b" -> ed.putBoolean(cle, e.getBoolean("v"))
                    "i" -> ed.putInt(cle, e.getInt("v"))
                    "l" -> ed.putLong(cle, e.getLong("v"))
                    "f" -> ed.putFloat(cle, e.getDouble("v").toFloat())
                    "s" -> ed.putString(cle, e.getString("v"))
                    "set" -> {
                        val t = e.getJSONArray("v")
                        ed.putStringSet(cle, (0 until t.length()).map { t.getString(it) }.toSet())
                    }
                }
            }
            if (!ed.commit()) error(tx("écriture impossible ($nom)", "can't write ($nom)"))
        }
        Reglages.charger(context)
        Journal.charger(context)
        PeseesManuelles.charger(context)
        fr.perso.sante.data.PeseesImportees.charger(context)
        fr.perso.sante.data.HistoriqueImporte.charger(context)
        return resume(context)
    }

    /** Ce qui est réellement enregistré dans le téléphone, en une phrase. */
    private fun resume(context: Context): String {
        fun prefs(nom: String) = context.getSharedPreferences(nom, Context.MODE_PRIVATE)
        val r = prefs("reglages")
        val pesees = prefs("pesees").all.keys.count { it.startsWith("p_") }
        val jours = prefs("journal").all.keys.count { it.startsWith("j_") }
        val morceaux = mutableListOf<String>()
        morceaux += tx("FC max ", "Max HR ") + r.getInt("fc_max", Reglages.DEFAUT_FC_MAX)
        r.getString("nom_cardio", null)?.trim()?.takeIf { it.isNotEmpty() }?.let { morceaux.add(it) }
        r.getInt("naissance", 0).takeIf { it > 0 }?.let { morceaux.add(tx("né(e) en ", "born in ") + it) }
        r.getInt("taille_cm", 0).takeIf { it > 0 }?.let { morceaux.add("$it cm") }
        morceaux += tx("$pesees pesée${if (pesees > 1) "s" else ""} saisie${if (pesees > 1) "s" else ""}", "$pesees manual weigh-in${if (pesees > 1) "s" else ""}")
        morceaux += tx("$jours jour${if (jours > 1) "s" else ""} de journal", "$jours journal day${if (jours > 1) "s" else ""}")
        val importees = fr.perso.sante.data.PeseesImportees.TOUTES.size
        if (importees > 0) morceaux += tx("$importees pesée${if (importees > 1) "s" else ""} importée${if (importees > 1) "s" else ""} de Withings", "$importees weigh-in${if (importees > 1) "s" else ""} imported from Withings")
        fr.perso.sante.data.HistoriqueImporte.SOURCES.keys.forEach { morceaux += tx("historique ${it.nom} importé", "${it.nom} history imported") }
        return morceaux.joinToString(", ") + "."
    }
}
