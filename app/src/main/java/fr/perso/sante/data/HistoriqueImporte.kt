package fr.perso.sante.data

import fr.perso.sante.ui.tx
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStream
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream

/**
 * Historique importé depuis l'export de données Garmin Connect ou Samsung Health :
 * pas et FC au repos par jour, nuits de sommeil et pesées.
 * Il comble les jours où Health Connect n'a rien, en général tout ce qui précède la connexion à Health Connect.
 * Enregistré sur le téléphone uniquement : rien n'est écrit dans Health Connect.
 */
object HistoriqueImporte {

    enum class Source(val cle: String, val nom: String) {
        GARMIN("garmin", "Garmin Connect"),
        SAMSUNG("samsung", "Samsung Health"),
    }

    /** Une journée importée. */
    data class Jour(val pas: Long? = null, val fcRepos: Double? = null)

    data class Donnees(
        val source: Source,
        val jours: Map<LocalDate, Jour>,
        val nuits: List<SleepNight>,
        val pesees: List<BodyMeasure>,
    ) {
        val premierJour: LocalDate? get() = listOfNotNull(
            jours.keys.minOrNull(), nuits.firstOrNull()?.end?.atZone(ZoneId.systemDefault())?.toLocalDate(),
            pesees.firstOrNull()?.time?.atZone(ZoneId.systemDefault())?.toLocalDate(),
        ).minOrNull()
        val dernierJour: LocalDate? get() = listOfNotNull(
            jours.keys.maxOrNull(), nuits.lastOrNull()?.end?.atZone(ZoneId.systemDefault())?.toLocalDate(),
            pesees.lastOrNull()?.time?.atZone(ZoneId.systemDefault())?.toLocalDate(),
        ).maxOrNull()
        val joursPas: Int get() = jours.values.count { it.pas != null }
        val joursFc: Int get() = jours.values.count { it.fcRepos != null }
        val vide: Boolean get() = jours.isEmpty() && nuits.isEmpty() && pesees.isEmpty()
    }

    /** Ce qu'un fichier choisi contient : un export Withings, Garmin ou Samsung. */
    sealed class Apercu {
        data class Withings(val pesees: PeseesImportees.Apercu) : Apercu()
        data class Historique(val donnees: Donnees) : Apercu()
    }

    private const val FICHIER = "historique_importe"
    private var prefs: SharedPreferences? = null
    private val etat = mutableStateOf<Map<Source, Donnees>>(emptyMap())
    private val dates = mutableStateOf<Map<Source, Instant>>(emptyMap())

    /** Les historiques importés, par source. */
    val SOURCES: Map<Source, Donnees> get() = etat.value

    fun dateImport(s: Source): Instant? = dates.value[s]

    fun charger(context: Context) {
        val p = prefs ?: context.applicationContext.getSharedPreferences(FICHIER, Context.MODE_PRIVATE).also { prefs = it }
        val res = mutableMapOf<Source, Donnees>()
        val ds = mutableMapOf<Source, Instant>()
        for (s in Source.entries) {
            val texte = p.getString(s.cle, null) ?: continue
            runCatching { decoder(s, texte) }.getOrNull()?.takeIf { !it.vide }?.let { res[s] = it }
            p.getLong("date_${s.cle}", 0L).takeIf { it > 0 }?.let { ds[s] = Instant.ofEpochMilli(it) }
        }
        etat.value = res
        dates.value = ds
    }

    fun enregistrer(d: Donnees) {
        val maintenant = Instant.now()
        prefs?.edit()
            ?.putString(d.source.cle, encoder(d))
            ?.putLong("date_${d.source.cle}", maintenant.toEpochMilli())
            ?.apply()
        etat.value = etat.value + (d.source to d)
        dates.value = dates.value + (d.source to maintenant)
    }

    fun effacer(s: Source) {
        prefs?.edit()?.remove(s.cle)?.remove("date_${s.cle}")?.apply()
        etat.value = etat.value - s
        dates.value = dates.value - s
    }

    // ---------- Ce que les écrans utilisent ----------

    /** Pas importés d'un jour (le plus grand nombre si plusieurs sources). */
    fun pas(d: LocalDate): Long? = etat.value.values.mapNotNull { it.jours[d]?.pas }.maxOrNull()

    /** FC au repos importée d'un jour. */
    fun fcRepos(d: LocalDate): Double? = etat.value.values.mapNotNull { it.jours[d]?.fcRepos }.firstOrNull()

    /** Jours avec une FC au repos importée, entre [de] et [a] inclus. */
    fun fcReposEntre(de: LocalDate, a: LocalDate): Map<LocalDate, Double> {
        val res = mutableMapOf<LocalDate, Double>()
        for (donnees in etat.value.values) for ((d, j) in donnees.jours) {
            if (d < de || d > a) continue
            j.fcRepos?.let { res.putIfAbsent(d, it) }
        }
        return res
    }

    /** Nuits importées qui se terminent entre [de] et [a], sans doublon entre sources. */
    fun nuits(de: Instant, a: Instant): List<SleepNight> {
        val res = mutableListOf<SleepNight>()
        for (donnees in etat.value.values) for (n in donnees.nuits) {
            if (n.end < de || n.end > a) continue
            if (res.none { it.start < n.end && n.start < it.end }) res += n
        }
        return res.sortedBy { it.end }
    }

    val PESEES: List<BodyMeasure> get() = etat.value.values.flatMap { it.pesees }

    // ---------- Lecture d'un export ----------

    /**
     * Lit un export choisi par l'utilisateur et reconnaît sa provenance :
     * Withings (weight.csv), Garmin Connect (dossier DI_CONNECT) ou Samsung Health (fichiers com.samsung…).
     */
    fun lire(context: Context, uri: Uri, zone: ZoneId = ZoneId.systemDefault()): Apercu {
        val flux = context.contentResolver.openInputStream(uri) ?: error(tx("Impossible de lire le fichier", "Can't read the file"))
        return BufferedInputStream(flux).use { entree ->
            entree.mark(4)
            val debut = ByteArray(2).also { entree.read(it) }
            entree.reset()
            if (debut[0] == 'P'.code.toByte() && debut[1] == 'K'.code.toByte()) lireZip(entree, zone)
            else Apercu.Withings(PeseesImportees.depuisTexte(entree.bufferedReader().readText(), zone))
        }
    }

    private fun lireZip(entree: InputStream, zone: ZoneId): Apercu {
        val garmin = LecteurGarmin()
        val samsung = LecteurSamsung(zone)
        var withings: String? = null
        val zip = ZipInputStream(entree)
        while (true) {
            val e = zip.nextEntry ?: break
            if (e.isDirectory) continue
            val chemin = e.name.replace('\\', '/')
            val nom = chemin.substringAfterLast('/')
            when {
                chemin.contains("DI-Connect-Aggregator/") && nom.startsWith("UDSFile") && nom.endsWith(".json") ->
                    garmin.journees(lireTexte(zip))
                chemin.contains("DI-Connect-Wellness/") && nom.endsWith("sleepData.json") ->
                    garmin.sommeil(lireTexte(zip))
                chemin.contains("DI-Connect-Wellness/") && nom.endsWith("userBioMetrics.json") ->
                    garmin.biometrie(lireTexte(zip))
                nom.startsWith("com.samsung") && nom.endsWith(".csv") ->
                    samsung.fichier(nom, zip)
                nom.equals("weight.csv", ignoreCase = true) -> withings = lireTexte(zip)
            }
        }
        val dg = garmin.resultat()
        val ds = samsung.resultat()
        return when {
            !dg.vide -> Apercu.Historique(dg)
            !ds.vide -> Apercu.Historique(ds)
            withings != null -> Apercu.Withings(PeseesImportees.depuisTexte(withings!!, zone))
            else -> error(
                tx("Je ne reconnais pas ce fichier. Choisis le zip d'export de Withings, de Garmin Connect ou de Samsung Health.", "I don't recognise this file. Choose the export zip from Withings, Garmin Connect or Samsung Health.")
            )
        }
    }

    /** Lit l'entrée courante du zip sans le fermer. */
    private fun lireTexte(zip: ZipInputStream): String = zip.readBytes().toString(Charsets.UTF_8)

    // ---------- Garmin Connect ----------

    /**
     * Export Garmin (garmin.com > compte > Gestion des données > Exporter vos données) :
     * DI_CONNECT/DI-Connect-Aggregator, fichiers UDSFile_….json : une journée par objet (totalSteps, restingHeartRate) ;
     * DI_CONNECT/DI-Connect-Wellness, fichiers …_sleepData.json : une nuit par objet (heures GMT, durées des phases en s) ;
     * DI_CONNECT/DI-Connect-Wellness, fichier …_userBioMetrics.json : poids en grammes.
     */
    internal class LecteurGarmin {
        private val jours = mutableMapOf<LocalDate, Jour>()
        private val nuits = mutableListOf<SleepNight>()
        private val pesees = mutableListOf<BodyMeasure>()

        fun journees(texte: String) {
            val t = runCatching { JSONArray(texte) }.getOrNull() ?: return
            for (i in 0 until t.length()) {
                val o = t.optJSONObject(i) ?: continue
                val d = dateGarmin(o.opt("calendarDate")) ?: continue
                val pas = o.optLong("totalSteps", -1).takeIf { it > 0 }
                val fc = (o.optDouble("restingHeartRate").takeIf { !it.isNaN() }
                    ?: o.optDouble("currentDayRestingHeartRate").takeIf { !it.isNaN() })
                    ?.takeIf { it in 25.0..150.0 }
                if (pas == null && fc == null) continue
                val avant = jours[d]
                jours[d] = Jour(pas ?: avant?.pas, fc ?: avant?.fcRepos)
            }
        }

        fun sommeil(texte: String) {
            val t = runCatching { JSONArray(texte) }.getOrNull() ?: return
            for (i in 0 until t.length()) {
                val o = t.optJSONObject(i) ?: continue
                val debut = instantGmt(o.optString("sleepStartTimestampGMT")) ?: continue
                val fin = instantGmt(o.optString("sleepEndTimestampGMT")) ?: continue
                if (fin <= debut || Duration.between(debut, fin).toHours() > 20) continue
                fun s(cle: String) = Duration.ofSeconds(o.optLong(cle, 0).coerceAtLeast(0))
                val n = SleepNight(
                    start = debut, end = fin,
                    deep = s("deepSleepSeconds"), light = s("lightSleepSeconds"),
                    rem = s("remSleepSeconds"), awake = s("awakeSleepSeconds"),
                    reveils = o.optInt("awakeCount", 0),
                )
                if (n.asleep.toMinutes() < 30) continue
                nuits += n
            }
        }

        fun biometrie(texte: String) {
            val t = runCatching { JSONArray(texte) }.getOrNull() ?: return
            for (i in 0 until t.length()) {
                val w = t.optJSONObject(i)?.optJSONObject("weight") ?: continue
                // USER_SETTING et MANUAL sont le poids du profil, pas des pesées : on garde les balances.
                val type = w.optString("sourceType")
                if (type == "USER_SETTING" || type == "MANUAL") continue
                val g = w.optDouble("weight").takeIf { !it.isNaN() } ?: continue
                val kg = if (g > 1000) g / 1000 else g
                if (kg !in 20.0..300.0) continue
                val quand = instantGmt(w.optString("timestampGMT")) ?: continue
                val gras = w.optDouble("bodyFat").takeIf { !it.isNaN() && it in 1.0..70.0 }
                pesees += BodyMeasure(quand, kg, fatPercent = gras, leanKg = gras?.let { kg * (1 - it / 100) })
            }
        }

        fun resultat() = Donnees(
            Source.GARMIN, jours.toSortedMap(),
            nuits.distinctBy { it.start }.sortedBy { it.end },
            pesees.distinctBy { it.time }.sortedBy { it.time },
        )

        private fun dateGarmin(v: Any?): LocalDate? = when (v) {
            is String -> runCatching { LocalDate.parse(v.take(10)) }.getOrNull()
            is JSONObject -> v.optString("date").let { s ->
                runCatching { LocalDate.parse(s.take(10)) }.getOrNull()
                    ?: runCatching {
                        LocalDate.parse(s.substringBefore(" 12:").substringBefore(" 00:").trim(),
                            DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.ENGLISH))
                    }.getOrNull()
            }
            else -> null
        }

        /** "2026-12-12T23:42:00.0" (GMT) ou un nombre de millisecondes. */
        private fun instantGmt(s: String?): Instant? {
            if (s.isNullOrBlank() || s == "null") return null
            s.toLongOrNull()?.let { return Instant.ofEpochMilli(it) }
            return runCatching { LocalDateTime.parse(s.substringBefore('.').replace(' ', 'T')).toInstant(ZoneOffset.UTC) }.getOrNull()
        }
    }

    // ---------- Samsung Health ----------

    /**
     * Export Samsung Health (Réglages > Télécharger les données personnelles) : un CSV par type,
     * nommé com.samsung.<type>.<horodatage>.csv. Première ligne de métadonnées, puis les en-têtes,
     * souvent préfixés (com.samsung.health.weight.start_time). Heures en UTC, avec time_offset (« UTC+0100 »).
     */
    internal class LecteurSamsung(private val zoneParDefaut: ZoneId) {
        private val pasTendance = mutableMapOf<LocalDate, Long>()
        private val pasResume = mutableMapOf<LocalDate, Long>()
        private val fcMin = mutableMapOf<LocalDate, Double>()
        private val sessions = mutableListOf<Triple<String, Instant, Instant>>()
        private val phases = mutableMapOf<String, MutableMap<Int, Duration>>()
        private val pesees = mutableListOf<BodyMeasure>()

        fun fichier(nom: String, flux: InputStream) {
            val type = nom.removeSuffix(".csv").replace(Regex("\\.\\d{10,}$"), "")
            val traiter: ((Map<String, String>) -> Unit)? = when (type) {
                "com.samsung.health.weight" -> ::pesee
                "com.samsung.shealth.step_daily_trend" -> ::tendancePas
                "com.samsung.shealth.tracker.pedometer_day_summary" -> ::resumePas
                "com.samsung.shealth.sleep" -> ::session
                "com.samsung.health.sleep_stage" -> ::phase
                "com.samsung.shealth.tracker.heart_rate" -> ::frequence
                else -> null
            }
            if (traiter != null) lireCsv(flux, traiter)
        }

        /** Lit un CSV Samsung ligne par ligne, sans fermer le flux (entrée de zip). */
        private fun lireCsv(flux: InputStream, traiter: (Map<String, String>) -> Unit) {
            val lecteur = flux.bufferedReader()
            var entetes: List<String>? = null
            while (true) {
                val ligne = lecteur.readLine() ?: break
                if (ligne.isBlank()) continue
                val c = decouper(ligne.removePrefix("\uFEFF"))
                if (entetes == null) {
                    // Ligne de métadonnées : « com.samsung.health.weight,6302003,3 »
                    if (c.size <= 4 && c[0].startsWith("com.samsung") && c.drop(1).all { it.trim().toLongOrNull() != null }) continue
                    entetes = c.map { it.trim().substringAfterLast('.') }
                    continue
                }
                val ligneMap = HashMap<String, String>(entetes.size)
                for (i in entetes.indices) c.getOrNull(i)?.let { ligneMap[entetes[i]] = it.trim() }
                runCatching { traiter(ligneMap) }
            }
        }

        private fun nombre(l: Map<String, String>, vararg cles: String): Double? =
            cles.firstNotNullOfOrNull { l[it]?.replace(',', '.')?.toDoubleOrNull() }

        private val FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss[.SSS][.SS][.S]")

        /** Heure Samsung : texte en UTC ou millisecondes. */
        private fun instant(v: String?): Instant? {
            if (v.isNullOrBlank()) return null
            v.toLongOrNull()?.let { return Instant.ofEpochMilli(it) }
            return runCatching { LocalDateTime.parse(v, FORMAT).toInstant(ZoneOffset.UTC) }.getOrNull()
        }

        private fun decalage(v: String?): ZoneId {
            val m = Regex("UTC([+-])(\\d{2})(\\d{2})").find(v ?: "") ?: return zoneParDefaut
            val signe = if (m.groupValues[1] == "-") -1 else 1
            return ZoneOffset.ofHoursMinutes(signe * m.groupValues[2].toInt(), signe * m.groupValues[3].toInt())
        }

        private fun jourLocal(t: Instant, l: Map<String, String>): LocalDate = t.atZone(decalage(l["time_offset"])).toLocalDate()

        /** day_time : minuit UTC du jour local, en millisecondes (ou en texte). */
        private fun jourDe(v: String?): LocalDate? = v?.toLongOrNull()?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
            ?: instant(v)?.atZone(ZoneOffset.UTC)?.toLocalDate()

        private fun pesee(l: Map<String, String>) {
            val t = instant(l["start_time"] ?: l["create_time"]) ?: return
            val kg = nombre(l, "weight")?.takeIf { it in 20.0..300.0 } ?: return
            val gras = nombre(l, "body_fat")?.takeIf { it in 1.0..70.0 }
            pesees += BodyMeasure(
                time = t, weightKg = kg, fatPercent = gras,
                leanKg = nombre(l, "fat_free_mass")?.takeIf { it in 10.0..kg } ?: gras?.let { kg * (1 - it / 100) },
                waterKg = nombre(l, "total_body_water")?.takeIf { it in 5.0..kg },
                bmrKcal = nombre(l, "basal_metabolic_rate")?.takeIf { it in 500.0..5000.0 },
            )
        }

        private fun tendancePas(l: Map<String, String>) {
            // source_type -2 : total fusionné de tous les appareils.
            if (l["source_type"]?.trim() != "-2") return
            val d = jourDe(l["day_time"]) ?: return
            val n = nombre(l, "count")?.toLong()?.takeIf { it > 0 } ?: return
            pasTendance[d] = maxOf(pasTendance[d] ?: 0, n)
        }

        private fun resumePas(l: Map<String, String>) {
            val d = jourDe(l["day_time"]) ?: return
            val n = nombre(l, "step_count")?.toLong()?.takeIf { it > 0 } ?: return
            pasResume[d] = maxOf(pasResume[d] ?: 0, n)
        }

        private fun session(l: Map<String, String>) {
            val debut = instant(l["start_time"]) ?: return
            val fin = instant(l["end_time"]) ?: return
            if (fin <= debut || Duration.between(debut, fin).toHours() > 20) return
            sessions += Triple(l["datauuid"].orEmpty(), debut, fin)
        }

        private fun phase(l: Map<String, String>) {
            val id = l["sleep_id"]?.takeIf { it.isNotEmpty() } ?: return
            val code = nombre(l, "stage")?.toInt() ?: return
            val debut = instant(l["start_time"]) ?: return
            val fin = instant(l["end_time"]) ?: return
            if (fin <= debut) return
            val m = phases.getOrPut(id) { mutableMapOf() }
            m[code] = (m[code] ?: Duration.ZERO) + Duration.between(debut, fin)
        }

        /** Faute de FC au repos dans l'export, on prend la plus basse mesure de chaque jour. */
        private fun frequence(l: Map<String, String>) {
            val t = instant(l["start_time"]) ?: return
            val bpm = (nombre(l, "min") ?: nombre(l, "heart_rate"))?.takeIf { it in 30.0..150.0 } ?: return
            val d = jourLocal(t, l)
            if (bpm < (fcMin[d] ?: Double.MAX_VALUE)) fcMin[d] = bpm
        }

        fun resultat(): Donnees {
            val pas = pasTendance.ifEmpty { pasResume }
            val jours = (pas.keys + fcMin.keys).associateWith { Jour(pas[it], fcMin[it]) }.toSortedMap()
            // Phases : 40001 éveil, 40002 léger, 40003 profond, 40004 paradoxal.
            val nuits = sessions.map { (id, debut, fin) ->
                val p = phases[id].orEmpty()
                val total = Duration.between(debut, fin)
                if (p.isEmpty()) SleepNight(debut, fin, Duration.ZERO, total, Duration.ZERO, Duration.ZERO)
                else SleepNight(
                    debut, fin,
                    deep = p[40003] ?: Duration.ZERO, light = p[40002] ?: Duration.ZERO,
                    rem = p[40004] ?: Duration.ZERO, awake = p[40001] ?: Duration.ZERO,
                )
            }.filter { it.asleep.toMinutes() >= 30 }
            // Téléphone et montre peuvent enregistrer la même nuit : on garde la plus longue.
            val uniques = mutableListOf<SleepNight>()
            for (n in nuits.sortedByDescending { Duration.between(it.start, it.end) }) {
                if (uniques.none { it.start < n.end && n.start < it.end }) uniques += n
            }
            return Donnees(Source.SAMSUNG, jours, uniques.sortedBy { it.end }, pesees.distinctBy { it.time }.sortedBy { it.time })
        }
    }

    // ---------- Outils ----------

    /** Découpe une ligne CSV en tenant compte des guillemets. */
    internal fun decouper(ligne: String): List<String> {
        val champs = mutableListOf<String>()
        val sb = StringBuilder()
        var guillemets = false
        var i = 0
        while (i < ligne.length) {
            val ch = ligne[i]
            when {
                ch == '"' && guillemets && i + 1 < ligne.length && ligne[i + 1] == '"' -> { sb.append('"'); i++ }
                ch == '"' -> guillemets = !guillemets
                ch == ',' && !guillemets -> { champs += sb.toString(); sb.clear() }
                else -> sb.append(ch)
            }
            i++
        }
        champs += sb.toString()
        return champs
    }

    // ---------- Stockage : une ligne par donnée ----------

    private fun encoder(d: Donnees): String = buildString {
        for ((jour, j) in d.jours) append("J;$jour;${j.pas ?: ""};${j.fcRepos ?: ""}\n")
        for (n in d.nuits) append(
            "N;${n.start.toEpochMilli()};${n.end.toEpochMilli()};${n.deep.seconds};${n.light.seconds};" +
                "${n.rem.seconds};${n.awake.seconds};${n.reveils}\n"
        )
        for (m in d.pesees) append(
            listOf("P", m.time.toEpochMilli(), m.weightKg, m.fatPercent, m.leanKg, m.boneKg, m.waterKg, m.bmrKcal)
                .joinToString(";") { it?.toString() ?: "" } + "\n"
        )
    }

    private fun decoder(s: Source, texte: String): Donnees {
        val jours = sortedMapOf<LocalDate, Jour>()
        val nuits = mutableListOf<SleepNight>()
        val pesees = mutableListOf<BodyMeasure>()
        for (l in texte.lineSequence()) {
            val c = l.split(';')
            when (c[0]) {
                "J" -> jours[LocalDate.parse(c[1])] = Jour(c[2].toLongOrNull(), c[3].toDoubleOrNull())
                "N" -> nuits += SleepNight(
                    Instant.ofEpochMilli(c[1].toLong()), Instant.ofEpochMilli(c[2].toLong()),
                    Duration.ofSeconds(c[3].toLong()), Duration.ofSeconds(c[4].toLong()),
                    Duration.ofSeconds(c[5].toLong()), Duration.ofSeconds(c[6].toLong()), c[7].toInt(),
                )
                "P" -> pesees += BodyMeasure(
                    Instant.ofEpochMilli(c[1].toLong()), c[2].toDouble(),
                    c[3].toDoubleOrNull(), c[4].toDoubleOrNull(), c[5].toDoubleOrNull(), c[6].toDoubleOrNull(), c[7].toDoubleOrNull(),
                )
            }
        }
        return Donnees(s, jours, nuits.sortedBy { it.end }, pesees.sortedBy { it.time })
    }
}
