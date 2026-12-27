package fr.perso.sante.data

import fr.perso.sante.ui.tx
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Pesées importées depuis l'export de données Withings (fichier weight.csv, seul ou dans le zip,
 * lu par [HistoriqueImporte.lire]).
 * Elles servent à combler les trous de Health Connect, par exemple l'historique d'avant la synchro.
 * Enregistrées sur le téléphone uniquement : rien n'est écrit dans Health Connect.
 */
object PeseesImportees {
    private const val FICHIER = "pesees_importees"
    private const val CLE = "lignes"
    private const val CLE_DATE = "date_import"

    private var prefs: SharedPreferences? = null
    private val liste = mutableStateOf<List<BodyMeasure>>(emptyList())
    private val dateImport = mutableStateOf<Instant?>(null)

    /** Toutes les pesées importées, de la plus ancienne à la plus récente. */
    val TOUTES: List<BodyMeasure> get() = liste.value

    /** Moment du dernier import, null s'il n'y en a jamais eu. */
    val DATE_IMPORT: Instant? get() = dateImport.value

    /** Ce qu'un import a trouvé, montré avant d'enregistrer. */
    data class Apercu(val pesees: List<BodyMeasure>, val avecComposition: Int)

    fun charger(context: Context) {
        val p = prefs ?: context.applicationContext.getSharedPreferences(FICHIER, Context.MODE_PRIVATE).also { prefs = it }
        liste.value = decoder(p.getString(CLE, null).orEmpty())
        dateImport.value = p.getLong(CLE_DATE, 0L).takeIf { it > 0 }?.let { Instant.ofEpochMilli(it) }
    }

    /** Aperçu d'un weight.csv déjà lu. Erreur s'il ne contient aucune pesée. */
    fun depuisTexte(texte: String, zone: ZoneId = ZoneId.systemDefault()): Apercu {
        val pesees = analyser(texte, zone)
        require(pesees.isNotEmpty()) {
            tx("Aucune pesée trouvée. Choisis le zip de l'export Withings ou son fichier weight.csv.", "No weigh-ins found. Choose the Withings export zip or its weight.csv file.")
        }
        return Apercu(pesees, pesees.count { it.fatPercent != null })
    }

    /** Remplace les pesées importées par celles de l'aperçu. */
    fun enregistrer(a: Apercu) {
        val maintenant = Instant.now()
        prefs?.edit()
            ?.putString(CLE, encoder(a.pesees))
            ?.putLong(CLE_DATE, maintenant.toEpochMilli())
            ?.apply()
        liste.value = a.pesees
        dateImport.value = maintenant
    }

    fun effacer() {
        prefs?.edit()?.clear()?.apply()
        liste.value = emptyList()
        dateImport.value = null
    }

    // ---------- Lecture de l'export ----------

    private val FORMAT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    /**
     * weight.csv de Withings : Date, Poids, Gras, Masse osseuse, Masse musculaire, Hydratation, Commentaires.
     * Les masses sont en kg, la date en heure locale. On lit les colonnes par leur position,
     * pour accepter l'export en français comme en anglais.
     */
    internal fun analyser(texte: String, zone: ZoneId): List<BodyMeasure> {
        val lignes = texte.removePrefix("\uFEFF").lineSequence().filter { it.isNotBlank() }.toList()
        if (lignes.isEmpty()) return emptyList()
        val res = mutableListOf<BodyMeasure>()
        for (ligne in lignes.drop(1)) {
            val c = decouper(ligne)
            val date = runCatching { LocalDateTime.parse(c.getOrNull(0)?.trim(), FORMAT_DATE) }.getOrNull() ?: continue
            fun nombre(i: Int): Double? = c.getOrNull(i)?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it > 0 }
            val kg = nombre(1)?.takeIf { it in 20.0..300.0 } ?: continue
            val gras = nombre(2)?.takeIf { it < kg }
            res += BodyMeasure(
                time = date.atZone(zone).toInstant(),
                weightKg = kg,
                fatPercent = gras?.let { it / kg * 100.0 },
                // Health Connect appelle « masse maigre » tout ce qui n'est pas de la graisse.
                leanKg = gras?.let { kg - it },
                boneKg = nombre(3),
                waterKg = nombre(5),
            )
        }
        return res.distinctBy { it.time }.sortedBy { it.time }
    }

    /** Découpe une ligne CSV en tenant compte des guillemets. */
    private fun decouper(ligne: String): List<String> {
        val champs = mutableListOf<String>()
        val sb = StringBuilder()
        var entreGuillemets = false
        var i = 0
        while (i < ligne.length) {
            val ch = ligne[i]
            when {
                ch == '"' && entreGuillemets && i + 1 < ligne.length && ligne[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> entreGuillemets = !entreGuillemets
                ch == ',' && !entreGuillemets -> { champs += sb.toString(); sb.clear() }
                else -> sb.append(ch)
            }
            i++
        }
        champs += sb.toString()
        return champs
    }

    // ---------- Stockage : une ligne par pesée ----------

    private fun encoder(pesees: List<BodyMeasure>): String = pesees.joinToString("\n") { m ->
        listOf(m.time.toEpochMilli(), m.weightKg, m.fatPercent, m.leanKg, m.boneKg, m.waterKg)
            .joinToString(";") { it?.toString() ?: "" }
    }

    private fun decoder(texte: String): List<BodyMeasure> = texte.lineSequence().mapNotNull { l ->
        val c = l.split(';')
        val ms = c.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
        val kg = c.getOrNull(1)?.toDoubleOrNull() ?: return@mapNotNull null
        fun d(i: Int) = c.getOrNull(i)?.toDoubleOrNull()
        BodyMeasure(Instant.ofEpochMilli(ms), kg, fatPercent = d(2), leanKg = d(3), boneKg = d(4), waterKg = d(5))
    }.sortedBy { it.time }.toList()
}
