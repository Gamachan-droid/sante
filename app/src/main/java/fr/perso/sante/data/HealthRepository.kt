package fr.perso.sante.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.ExerciseRoute
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import fr.perso.sante.ui.Langue
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.tx
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.reflect.KClass

/**
 * Toute la lecture de Health Connect. Aucune écriture, aucun réseau.
 *
 * Sources attendues :
 *  - Gadgetbridge (montre Venu 2S) : FC, FC au repos, VFC, SpO2, respiration, calories, sommeil, pas, séances, distance.
 *  - Withings (balance Body Scan) : poids et composition corporelle.
 */
class HealthRepository(context: Context) {

    private val client = HealthConnectClient.getOrCreate(context)
    private val zone: ZoneId get() = ZoneId.systemDefault()

    // ---------- Mémoire des calculs figés ----------
    // Une nuit ou une séance de plus de 2 jours ne change plus : son résultat est gardé sur le téléphone
    // et n'est plus relu dans Health Connect.

    private val fichierMemo = java.io.File(context.applicationContext.filesDir, "memo_calculs.bin")
    private val memo: HashMap<String, java.io.Serializable> by lazy {
        @Suppress("UNCHECKED_CAST")
        runCatching {
            java.io.ObjectInputStream(fichierMemo.inputStream().buffered()).use { it.readObject() as HashMap<String, java.io.Serializable> }
        }.getOrNull() ?: HashMap()
    }
    @Volatile private var memoModifie = false
    private val AUCUN = "aucun"

    private fun figee(t: Instant): Boolean = t < Instant.now().minus(Duration.ofDays(2))

    private fun memoLire(cle: String): java.io.Serializable? = synchronized(memo) { memo[cle] }

    private fun memoEcrire(cle: String, valeur: java.io.Serializable) {
        synchronized(memo) { memo[cle] = valeur }
        memoModifie = true
    }

    private suspend fun memoEnregistrer() {
        if (!memoModifie) return
        memoModifie = false
        val copie = synchronized(memo) { HashMap(memo) }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val tmp = java.io.File(fichierMemo.parentFile, "memo_calculs.tmp")
                java.io.ObjectOutputStream(tmp.outputStream().buffered()).use { it.writeObject(copie) }
                tmp.renameTo(fichierMemo)
            }
        }
    }

    companion object {
        const val HISTORY_PERMISSION = "android.permission.health.READ_HEALTH_DATA_HISTORY"
        /** Lecture quand l'appli est fermée : utilisée seulement par le widget. */
        const val BACKGROUND_PERMISSION = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

        /** Permissions indispensables : sans elles l'appli affiche l'écran d'autorisation. */
        val PERMISSIONS: Set<String> = setOf(
            WeightRecord::class, BodyFatRecord::class, LeanBodyMassRecord::class,
            BoneMassRecord::class, BodyWaterMassRecord::class, BasalMetabolicRateRecord::class,
            HeartRateRecord::class, RestingHeartRateRecord::class,
            HeartRateVariabilityRmssdRecord::class, OxygenSaturationRecord::class,
            SleepSessionRecord::class, StepsRecord::class, ExerciseSessionRecord::class,
            DistanceRecord::class, RespiratoryRateRecord::class,
            TotalCaloriesBurnedRecord::class, ActiveCaloriesBurnedRecord::class,
        ).map { HealthPermission.getReadPermission(it) }.toSet()

        /** Tracés GPS de toutes les séances, sans accord séance par séance. */
        const val ROUTES_PERMISSION = "android.permission.health.READ_EXERCISE_ROUTES"

        /** Facultatives : détail fin des séances (vitesse, puissance, cadence, dénivelé, tracé). */
        val PERMISSIONS_SEANCE: Set<String> = setOf(
            SpeedRecord::class, PowerRecord::class, ElevationGainedRecord::class,
            StepsCadenceRecord::class, CyclingPedalingCadenceRecord::class,
        ).map { HealthPermission.getReadPermission(it) }.toSet() + ROUTES_PERMISSION

        /** Ce qu'on demande : les indispensables plus l'historique ancien (facultatif). */
        val PERMISSIONS_DEMANDEES: Set<String> = PERMISSIONS + HISTORY_PERMISSION + PERMISSIONS_SEANCE

        fun isAvailable(context: Context): Boolean =
            HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    suspend fun hasPermissions(): Boolean =
        client.permissionController.getGrantedPermissions().containsAll(PERMISSIONS)

    suspend fun arrierePlanAutorise(): Boolean =
        client.permissionController.getGrantedPermissions().contains(BACKGROUND_PERMISSION)

    /** Les trois valeurs du widget : pas du jour, dernière FC au repos, dernière nuit. */
    suspend fun resumeWidget(): WidgetDonnees {
        val today = LocalDate.now(zone)
        val pas = client.aggregate(
            AggregateRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(today.atStartOfDay(), LocalDateTime.now(zone)),
            )
        )[StepsRecord.COUNT_TOTAL] ?: 0L
        return WidgetDonnees(
            pas = pas,
            fcRepos = restingHrByDay(daysAgo(1)).lastOrNull()?.value?.toLong(),
            nuitMin = sleepNights(daysAgo(2)).lastOrNull()?.asleep?.toMinutes(),
        )
    }

    // ---------- Lecture générique ----------

    private suspend fun <T : Record> readAll(type: KClass<T>, from: Instant, to: Instant = Instant.now()): List<T> {
        val out = mutableListOf<T>()
        var token: String? = null
        do {
            val resp = client.readRecords(
                ReadRecordsRequest(
                    recordType = type,
                    timeRangeFilter = TimeRangeFilter.between(from, to),
                    pageToken = token,
                )
            )
            out += resp.records
            token = resp.pageToken
        } while (token != null)
        return out
    }

    private fun daysAgo(days: Long): Instant =
        LocalDate.now(zone).minusDays(days).atStartOfDay(zone).toInstant()

    private fun Instant.day(): LocalDate = atZone(zone).toLocalDate()

    private fun Instant.heureDuJour(): Float = atZone(zone).let { it.hour + it.minute / 60f + it.second / 3600f }

    // ---------- Balance ----------

    /** Regroupe poids et composition enregistrés à moins de 2 minutes d'écart (une même pesée). */
    suspend fun bodyMeasures(since: Instant): List<BodyMeasure> {
        val weights = readAll(WeightRecord::class, since)
        val fats = readAll(BodyFatRecord::class, since)
        val leans = readAll(LeanBodyMassRecord::class, since)
        val bones = readAll(BoneMassRecord::class, since)
        val waters = readAll(BodyWaterMassRecord::class, since)
        val bmrs = readAll(BasalMetabolicRateRecord::class, since)

        fun <T> List<T>.near(t: Instant, time: (T) -> Instant): T? =
            filter { abs(Duration.between(time(it), t).seconds) <= 120 }
                .minByOrNull { abs(Duration.between(time(it), t).seconds) }

        // Les pesées saisies à la main dans l'appli s'ajoutent à celles de la balance.
        val manuelles = PeseesManuelles.TOUTES.filter { it.time >= since }
        val balance = weights.map { w ->
            BodyMeasure(
                time = w.time,
                weightKg = w.weight.inKilograms,
                fatPercent = fats.near(w.time) { it.time }?.percentage?.value,
                leanKg = leans.near(w.time) { it.time }?.mass?.inKilograms,
                boneKg = bones.near(w.time) { it.time }?.mass?.inKilograms,
                waterKg = waters.near(w.time) { it.time }?.mass?.inKilograms,
                bmrKcal = bmrs.near(w.time) { it.time }?.basalMetabolicRate?.inKilocaloriesPerDay,
            )
        }
        // Les pesées de l'export Withings comblent les trous. Une pesée déjà présente
        // dans Health Connect ou saisie à la main n'est pas comptée deux fois (même moment à 2 minutes près,
        // ou même poids à moins de 3 heures (au cas où l'export et Health Connect n'auraient pas le même fuseau)).
        val connues = (manuelles + balance).sortedBy { it.time }
        val secondes = connues.map { it.time.epochSecond }.toLongArray()
        fun dejaConnue(m: BodyMeasure): Boolean {
            val s = m.time.epochSecond
            var i = java.util.Arrays.binarySearch(secondes, s - 3 * 3600)
            if (i < 0) i = -i - 1
            while (i < secondes.size && secondes[i] <= s + 3 * 3600) {
                val ecart = abs(secondes[i] - s)
                if (ecart <= 120 || abs(connues[i].weightKg - m.weightKg) < 0.05) return true
                i++
            }
            return false
        }
        // Withings d'abord, puis Garmin et Samsung : chaque pesée retenue compte pour les suivantes.
        val importees = mutableListOf<BodyMeasure>()
        for (m in (PeseesImportees.TOUTES + HistoriqueImporte.PESEES).filter { it.time >= since }) {
            if (!dejaConnue(m) && importees.none { abs(Duration.between(it.time, m.time).seconds) <= 120 }) importees += m
        }
        return (manuelles + balance + importees).sortedBy { it.time }
    }

    suspend fun latestComposition(): BodyMeasure? = bodyMeasures(daysAgo(365)).lastOrNull()

    // ---------- Montre ----------

    /** FC au repos par jour. Si la montre n'en fournit pas, on prend le minimum des mesures du jour. */
    suspend fun restingHrByDay(since: Instant): List<Point> {
        val resting = readAll(RestingHeartRateRecord::class, since)
        val lues = if (resting.isNotEmpty()) {
            resting.groupBy { it.time.day() }
                .map { (d, recs) -> Point(d, recs.map { it.beatsPerMinute.toDouble() }.average()) }
        } else {
            readAll(HeartRateRecord::class, since)
                .flatMap { it.samples }
                .groupBy { it.time.day() }
                .map { (d, s) -> Point(d, s.minOf { it.beatsPerMinute }.toDouble()) }
        }
        return avecFcImportee(lues.associate { it.date to it.value }, since.day(), LocalDate.now(zone))
            .map { (d, v) -> Point(d, v) }.sortedBy { it.date }
    }

    /** Complète une FC au repos par jour avec l'historique importé (Garmin, Samsung) les jours sans donnée. */
    private fun avecFcImportee(lues: Map<LocalDate, Double>, de: LocalDate, a: LocalDate): Map<LocalDate, Double> {
        val importees = HistoriqueImporte.fcReposEntre(de, a)
        if (importees.isEmpty()) return lues
        return importees + lues
    }

    suspend fun sleepNights(since: Instant, jusqua: Instant = Instant.now()): List<SleepNight> =
        readAll(SleepSessionRecord::class, since, jusqua).map { s ->
            fun total(vararg types: Int) = s.stages.filter { it.stage in types }
                .fold(Duration.ZERO) { acc, st -> acc + Duration.between(st.startTime, st.endTime) }
            SleepNight(
                start = s.startTime,
                end = s.endTime,
                deep = total(SleepSessionRecord.STAGE_TYPE_DEEP),
                light = total(SleepSessionRecord.STAGE_TYPE_LIGHT, SleepSessionRecord.STAGE_TYPE_SLEEPING),
                rem = total(SleepSessionRecord.STAGE_TYPE_REM),
                awake = total(SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED),
                reveils = s.stages.count {
                    it.stage == SleepSessionRecord.STAGE_TYPE_AWAKE || it.stage == SleepSessionRecord.STAGE_TYPE_OUT_OF_BED
                },
            )
        }.let { lues ->
            // Les nuits importées (Garmin, Samsung) comblent les nuits absentes de Health Connect.
            val importees = HistoriqueImporte.nuits(since, jusqua).filter { n -> lues.none { it.start < n.end && n.start < it.end } }
            lues + importees
        }.sortedBy { it.end }

    /** Une nuit est rattachée au jour où l'on se réveille. Les siestes s'ajoutent au même jour. */
    private fun List<SleepNight>.hoursByDay(): List<Point> =
        groupBy { it.end.day() }
            .map { (d, n) -> Point(d, n.sumOf { it.asleep.toMinutes() } / 60.0) }
            .sortedBy { it.date }

    suspend fun workouts(since: Instant): List<Workout> =
        readAll(ExerciseSessionRecord::class, since).sortedByDescending { it.startTime }.map { s ->
            val a = aggregatSeance(s.startTime, s.endTime)
            Workout(
                type = s.exerciseType,
                title = s.title,
                start = s.startTime,
                end = s.endTime,
                distanceM = a.distanceM?.takeIf { it > 0 },
                avgHr = a.fcMoy,
                maxHr = a.fcMax,
                calories = a.calories?.takeIf { it > 0 },
                pas = a.pas?.takeIf { it > 0 },
                source = nomAppli(s.metadata.dataOrigin.packageName),
                tours = s.laps.sortedBy { it.startTime }.map { Tour(it.startTime, it.endTime, it.length?.inMeters) },
                series = s.segments.sortedBy { it.startTime }.map { Serie(it.startTime, it.endTime, it.repetitions) },
                id = s.metadata.id,
                notes = s.notes?.takeIf { it.isNotBlank() },
            )
        }.also { memoEnregistrer() }

    /** Distance, FC, calories actives et pas d'une séance ; gardés en mémoire une fois la séance figée. */
    private suspend fun aggregatSeance(debut: Instant, fin: Instant): AggSeance {
        val cle = "seance2_${debut.toEpochMilli()}_${fin.toEpochMilli()}"
        (memoLire(cle) as? AggSeance)?.let { return it }
        val agg = client.aggregate(
            AggregateRequest(
                metrics = setOf(
                    DistanceRecord.DISTANCE_TOTAL, HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX,
                    ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL, StepsRecord.COUNT_TOTAL,
                ),
                timeRangeFilter = TimeRangeFilter.between(debut, fin),
            )
        )
        val r = AggSeance(
            agg[DistanceRecord.DISTANCE_TOTAL]?.inMeters, agg[HeartRateRecord.BPM_AVG], agg[HeartRateRecord.BPM_MAX],
            agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories, agg[StepsRecord.COUNT_TOTAL],
        )
        if (figee(fin)) memoEcrire(cle, r)
        return r
    }

    /** Vitesse, puissance, cadence, dénivelé et tracé d'une séance, selon ce qui est autorisé et enregistré. */
    suspend fun extrasSeance(w: Workout): ExtrasSeance {
        val accordees = client.permissionController.getGrantedPermissions()
        fun ok(k: KClass<out Record>) = HealthPermission.getReadPermission(k) in accordees
        fun dedans(t: Instant) = t >= w.start && t <= w.end
        val vitesse = if (!ok(SpeedRecord::class)) emptyList() else runCatching {
            readAll(SpeedRecord::class, w.start, w.end).flatMap { it.samples }.filter { dedans(it.time) }
                .sortedBy { it.time }.map { it.time to it.speed.inMetersPerSecond }
        }.getOrDefault(emptyList())
        val puissance = if (!ok(PowerRecord::class)) emptyList() else runCatching {
            readAll(PowerRecord::class, w.start, w.end).flatMap { it.samples }.filter { dedans(it.time) }
                .sortedBy { it.time }.map { it.time to it.power.inWatts }
        }.getOrDefault(emptyList())
        val velo = w.type == ExerciseSessionRecord.EXERCISE_TYPE_BIKING || w.type == ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY
        val cadence = runCatching {
            if (velo) {
                if (!ok(CyclingPedalingCadenceRecord::class)) emptyList()
                else readAll(CyclingPedalingCadenceRecord::class, w.start, w.end).flatMap { it.samples }
                    .filter { dedans(it.time) }.sortedBy { it.time }.map { it.time to it.revolutionsPerMinute }
            } else {
                if (!ok(StepsCadenceRecord::class)) emptyList()
                else readAll(StepsCadenceRecord::class, w.start, w.end).flatMap { it.samples }
                    .filter { dedans(it.time) }.sortedBy { it.time }.map { it.time to it.rate }
            }
        }.getOrDefault(emptyList())
        val denivele = if (!ok(ElevationGainedRecord::class)) null else runCatching {
            client.aggregate(
                AggregateRequest(setOf(ElevationGainedRecord.ELEVATION_GAINED_TOTAL), TimeRangeFilter.between(w.start, w.end))
            )[ElevationGainedRecord.ELEVATION_GAINED_TOTAL]?.inMeters
        }.getOrNull()?.takeIf { it > 0 }
        // Le tracé est rangé dans la séance elle-même.
        val route = runCatching {
            readAll(ExerciseSessionRecord::class, w.start, w.end)
                .firstOrNull { it.startTime == w.start && it.endTime == w.end }?.exerciseRouteResult
        }.getOrNull()
        val trace = (route as? ExerciseRouteResult.Data)?.exerciseRoute?.route.orEmpty()
            .map { Triple(it.latitude, it.longitude, it.altitude?.inMeters) }
        return ExtrasSeance(
            // Le tracé global n'existe pas sur les anciens Android : on ne l'attend pas.
            autorises = accordees.containsAll(PERMISSIONS_SEANCE - ROUTES_PERMISSION),
            vitesse = vitesse,
            puissance = puissance,
            cadence = cadence,
            cadenceVelo = velo,
            deniveleM = denivele,
            trace = trace,
            traceAAutoriser = route is ExerciseRouteResult.ConsentRequired,
        )
    }

    /** Tracé reçu après l'accord donné pour une seule séance. */
    fun traceDe(r: ExerciseRoute): List<Triple<Double, Double, Double?>> =
        r.route.map { Triple(it.latitude, it.longitude, it.altitude?.inMeters) }

    /** Mesures de FC pendant une séance, dans l'ordre. */
    suspend fun hrSamples(w: Workout): List<Pair<Instant, Long>> =
        readAll(HeartRateRecord::class, w.start, w.end)
            .flatMap { it.samples }
            .filter { it.time >= w.start && it.time <= w.end }
            .sortedBy { it.time }
            .map { it.time to it.beatsPerMinute }

    /** Zones calculées en % de la FC max (réglable dans Reglages). */
    suspend fun hrZones(w: Workout, fcMax: Int): HrZones {
        val samples = readAll(HeartRateRecord::class, w.start, w.end)
            .flatMap { it.samples }.sortedBy { it.time }
        val zones = MutableList(5) { Duration.ZERO }
        samples.zipWithNext().forEach { (a, b) ->
            val pct = a.beatsPerMinute.toDouble() / fcMax
            val z = when {
                pct < 0.6 -> 0
                pct < 0.7 -> 1
                pct < 0.8 -> 2
                pct < 0.9 -> 3
                else -> 4
            }
            val dt = Duration.between(a.time, b.time)
            if (dt < Duration.ofMinutes(2)) zones[z] = zones[z] + dt
        }
        return HrZones(zones)
    }

    private suspend fun stepsByDay(days: Long): Map<LocalDate, Long> {
        val start = LocalDate.now(zone).minusDays(days - 1).atStartOfDay()
        val end = LocalDate.now(zone).plusDays(1).atStartOfDay()
        return client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Period.ofDays(1),
            )
        ).associate { it.startTime.toLocalDate() to (it.result[StepsRecord.COUNT_TOTAL] ?: 0L) }
            .mapValues { (d, n) -> if (n > 0) n else HistoriqueImporte.pas(d) ?: n }
    }

    // ---------- Écrans ----------

    /**
     * Minutes intensives de la semaine en cours, de lundi à dimanche, calculées sur la FC hors sommeil :
     * au-dessus de 70 % de la FC max = modéré (×1), au-dessus de 80 % = soutenu (×2).
     */
    suspend fun minutesIntensives(fcMax: Int): List<Int> {
        val lundi = LocalDate.now(zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val debut = lundi.atStartOfDay(zone).toInstant()
        val nuits = sleepNights(debut.minus(Duration.ofDays(1)))
        val samples = readAll(HeartRateRecord::class, debut)
            .flatMap { it.samples }.filter { it.time >= debut }.sortedBy { it.time }
        val secondes = DoubleArray(7)
        samples.zipWithNext().forEach { (a, b) ->
            val dt = Duration.between(a.time, b.time)
            if (dt.isNegative || dt.isZero || dt > Duration.ofMinutes(2)) return@forEach
            if (nuits.any { a.time >= it.start && a.time < it.end }) return@forEach
            val pct = a.beatsPerMinute.toDouble() / fcMax
            val facteur = when {
                pct >= 0.8 -> 2.0
                pct >= 0.7 -> 1.0
                else -> 0.0
            }
            val j = ChronoUnit.DAYS.between(lundi, a.time.day()).toInt()
            if (j in 0..6) secondes[j] += dt.seconds * facteur
        }
        return secondes.map { (it / 60).toInt() }
    }

    suspend fun daySummary(fcMax: Int): DaySummary {
        val today = LocalDate.now(zone)
        val debutJour = today.atStartOfDay(zone).toInstant()

        // FC de la journée, moyennée par tranches de 5 minutes pour la courbe
        val fcSamples = readAll(HeartRateRecord::class, debutJour)
            .flatMap { it.samples }.filter { it.time >= debutJour }.sortedBy { it.time }
        val fcJour = fcSamples.groupBy { it.time.epochSecond / 300 }
            .map { (_, s) -> PointH(s.first().time.heureDuJour(), s.map { it.beatsPerMinute }.average().toFloat()) }
            .sortedBy { it.heure }

        // Pas cumulés heure par heure
        val parHeure = client.aggregateGroupByDuration(
            AggregateGroupByDurationRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(debutJour, Instant.now()),
                timeRangeSlicer = Duration.ofHours(1),
            )
        ).sortedBy { it.startTime }
        var cumul = 0L
        val pasCumules = listOf(PointH(0f, 0f)) + parHeure.map {
            cumul += it.result[StepsRecord.COUNT_TOTAL] ?: 0L
            PointH(it.endTime.heureDuJour().let { h -> if (h == 0f) 24f else h }, cumul.toFloat())
        }

        val distance = client.aggregate(
            AggregateRequest(
                metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(debutJour, Instant.now()),
            )
        )[DistanceRecord.DISTANCE_TOTAL]?.inMeters?.takeIf { it > 0 }

        val rhr = restingHrByDay(daysAgo(8))
        val todayRhr = rhr.lastOrNull()
        val weekAvg = rhr.filter { it.date < (todayRhr?.date ?: today) }.map { it.value }.average()
            .takeIf { !it.isNaN() }

        val hrv = readAll(HeartRateVariabilityRmssdRecord::class, daysAgo(1))
            .maxByOrNull { it.time }?.heartRateVariabilityMillis
        val spo2 = readAll(OxygenSaturationRecord::class, daysAgo(1))
            .maxByOrNull { it.time }?.percentage?.value

        val steps = client.aggregate(
            AggregateRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(
                    today.atStartOfDay(), LocalDateTime.now(zone)
                ),
            )
        )[StepsRecord.COUNT_TOTAL] ?: 0L

        val weights = bodyMeasures(daysAgo(60))
        val last = weights.lastOrNull()
        val monthAgo = weights.lastOrNull { it.time < Instant.now().minus(Duration.ofDays(30)) }
            ?: weights.firstOrNull()

        val tendance = tendancePoids(weights.map { Point(it.time.day(), it.weightKg) })

        return DaySummary(
            fcJour = fcJour,
            fcDerniere = fcSamples.lastOrNull()?.beatsPerMinute,
            fcDerniereA = fcSamples.lastOrNull()?.time,
            fcMinJour = fcSamples.minOfOrNull { it.beatsPerMinute },
            fcMaxJour = fcSamples.maxOfOrNull { it.beatsPerMinute },
            pasCumules = pasCumules,
            distanceM = distance,
            minutesIntensives = minutesIntensives(fcMax),
            minutesActives = activiteParTranche(debutJour, Instant.now(), Reglages.CADENCE_ACTIVE) { 0 }.values.sum(),
            restingHr = todayRhr?.value?.toLong(),
            restingHrDelta7d = if (todayRhr != null && weekAvg != null) todayRhr.value - weekAvg else null,
            hrvMs = hrv,
            spo2Percent = spo2,
            lastNight = sleepNights(daysAgo(2)).lastOrNull(),
            steps = steps,
            lastWorkout = workouts(daysAgo(30)).firstOrNull(),
            lastWeight = last,
            weightDelta30d = if (last != null && monthAgo != null && monthAgo !== last)
                last.weightKg - monthAgo.weightKg else null,
            poidsTendance = tendance.lastOrNull()?.value,
            poidsPenteSemaine = penteSemaine(tendance),
        )
    }

    suspend fun trends(p: Periode): Trends {
        val since = daysAgo(p.jours - 1)
        // 60 jours de plus pour amorcer la tendance lissée.
        val bodyLong = bodyMeasures(daysAgo(p.jours + 59))
        val body = bodyLong.filter { it.time >= since }
        val debutPeriode = since.day()
        val poidsTendance = tendancePoids(bodyLong.map { Point(it.time.day(), it.weightKg) }).filter { it.date >= debutPeriode }
        val weight = body.groupBy { it.time.day() }
            .map { (d, m) -> Point(d, m.last().weightKg) }
        val fat = body.filter { it.fatPercent != null }.groupBy { it.time.day() }
            .map { (d, m) -> Point(d, m.last().fatPercent!!) }
        val sleep = sleepNights(since).hoursByDay()
        val rhr = restingHrByDay(since)

        fun List<Point>.lisse() = if (p == Periode.ANNEE) weeklyAverage() else this
        fun serie(v: (BodyMeasure) -> Double?) = body.filter { v(it) != null }.groupBy { it.time.day() }
            .map { (d, m) -> Point(d, v(m.last())!!) }.lisse()
        return Trends(
            p, weight.lisse(), fat.lisse(), sleep.lisse(), rhr.lisse(),
            maigre = serie { it.leanKg },
            grasseKg = serie { it.fatKg },
            eau = serie { it.waterKg },
            os = serie { it.boneKg },
            poidsLisse = poidsTendance.lisse(),
        )
    }

    suspend fun weeklyActivity(weeks: Int = 12): List<WeekActivity> {
        val steps = stepsByDay(weeks * 7L)
        val body = bodyMeasures(daysAgo(weeks * 7L))
        fun LocalDate.monday() = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weightByWeek = body.groupBy { it.time.day().monday() }
            .mapValues { (_, m) -> m.map { it.weightKg }.average() }
        return steps.entries.groupBy { it.key.monday() }
            .map { (wk, e) -> WeekActivity(wk, e.sumOf { it.value }, weightByWeek[wk]) }
            .sortedBy { it.weekStart }
            .takeLast(weeks)
    }

    suspend fun sleepVsRestingHr(nights: Long = 60): List<SleepVsHr> {
        val sleep = sleepNights(daysAgo(nights)).hoursByDay().associateBy { it.date }
        val rhr = restingHrByDay(daysAgo(nights)).associateBy { it.date }
        // La nuit se termine le jour J : on la compare à la FC au repos de ce même jour J.
        return sleep.mapNotNull { (d, s) ->
            rhr[d]?.let { SleepVsHr(s.value, it.value) }
        }.filter { it.sleepHours in 2.0..14.0 }
    }

    // ---------- Vues croisées ----------

    /** La nuit principale de chaque jour (la plus longue), avec la FC au repos et la séance éventuelle de la veille. */
    suspend fun nuitsDetaillees(jours: Long = 90): List<NuitInfo> {
        val de = daysAgo(jours)
        val repos = restingHrByDay(de).associateBy { it.date }
        val finsSeances = readAll(ExerciseSessionRecord::class, de.minus(Duration.ofDays(1))).map { it.endTime }
        return sleepNights(de).groupBy { it.end.day() }
            .mapNotNull { (_, n) -> n.maxByOrNull { Duration.between(it.start, it.end) } }
            .filter { it.asleep.toMinutes() >= 120 }
            .map { n ->
                NuitInfo(
                    reveil = n.end.day(),
                    coucher = n.start,
                    sommeilH = n.asleep.toMinutes() / 60.0,
                    profondMin = n.deep.toMinutes(),
                    fcRepos = repos[n.end.day()]?.value,
                    apresSeance = finsSeances.any { it <= n.start && it > n.start.minus(Duration.ofHours(12)) },
                )
            }
            .sortedBy { it.reveil }
    }

    /** Heure de coucher en heures depuis midi la veille : 22 h 30 → 10,5 ; 0 h 30 → 12,5. */
    fun heureCoucher(t: Instant): Double = t.atZone(zone).let { z ->
        val h = z.hour + z.minute / 60.0
        if (h >= 12) h - 12 else h + 12
    }

    suspend fun semaineWeekend(nuits: List<NuitInfo>, semaines: Int = 8): SemaineWeekend {
        fun estWeekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
        val pas = stepsByDay(semaines * 7L).filter { it.key < LocalDate.now(zone) && it.value > 0 }
        // Une nuit « de week-end » est celle qui se termine un samedi ou un dimanche matin.
        val recentes = nuits.filter { it.reveil >= LocalDate.now(zone).minusWeeks(semaines.toLong()) }
        fun List<Double>.moy() = takeIf { it.isNotEmpty() }?.average()
        return SemaineWeekend(
            pasSemaine = pas.filterKeys { !estWeekend(it) }.values.map { it.toDouble() }.moy(),
            pasWeekend = pas.filterKeys { estWeekend(it) }.values.map { it.toDouble() }.moy(),
            sommeilSemaine = recentes.filter { !estWeekend(it.reveil) }.map { it.sommeilH }.moy(),
            sommeilWeekend = recentes.filter { estWeekend(it.reveil) }.map { it.sommeilH }.moy(),
            coucherSemaine = recentes.filter { !estWeekend(it.reveil) }.map { heureCoucher(it.coucher) }.moy(),
            coucherWeekend = recentes.filter { estWeekend(it.reveil) }.map { heureCoucher(it.coucher) }.moy(),
        )
    }

    // ---------- Historique par tuile ----------

    private fun debutDe(d: LocalDate): Instant = d.atStartOfDay(zone).toInstant()
    private fun finDe(d: LocalDate): Instant = minOf(d.plusDays(1).atStartOfDay(zone).toInstant(), Instant.now())

    /** Une valeur par jour, de [debut] à [fin] inclus (vues Semaine et Mois). */
    suspend fun jourStats(m: Mesure, debut: LocalDate, fin: LocalDate, fcMax: Int): List<JourStat> {
        val jours = generateSequence(debut) { it.plusDays(1) }.takeWhile { it <= fin }.toList()
        val de = debutDe(debut)
        val a = finDe(fin)
        return when (m) {
            Mesure.FC -> {
                val repos = restingHrByDay(de).associateBy { it.date }
                val parJour = readAll(HeartRateRecord::class, de, a).flatMap { it.samples }
                    .groupBy { it.time.day() }
                jours.map { d ->
                    val s = parJour[d]
                    JourStat(
                        d, repos[d]?.value,
                        bas = s?.minOf { it.beatsPerMinute }?.toDouble(),
                        haut = s?.maxOf { it.beatsPerMinute }?.toDouble(),
                    )
                }
            }
            Mesure.SOMMEIL -> {
                val nuits = sleepNights(de.minus(Duration.ofHours(12))).groupBy { it.end.day() }
                val scores = runCatching { scoresNuits(debut, fin, Reglages.BESOIN_SOMMEIL_H) }.getOrDefault(emptyMap())
                jours.map { d ->
                    val n = nuits[d]
                    if (n == null) JourStat(d, null) else JourStat(
                        d,
                        n.sumOf { it.asleep.toMinutes() } / 60.0,
                        segments = listOf(
                            n.sumOf { it.deep.toMinutes() }.toFloat(),
                            n.sumOf { it.light.toMinutes() }.toFloat(),
                            n.sumOf { it.rem.toMinutes() }.toFloat(),
                            n.sumOf { it.awake.toMinutes() }.toFloat(),
                        ),
                        detail = n.maxBy { Duration.between(it.start, it.end) }.let { "${it.start.hhmm()} → ${it.end.hhmm()}" } +
                            (scores[d]?.let { " · score ${it.score} (${it.libelle.lowercase()})" } ?: ""),
                    )
                }
            }
            Mesure.PAS, Mesure.DISTANCE -> {
                val metrique = if (m == Mesure.PAS) StepsRecord.COUNT_TOTAL else DistanceRecord.DISTANCE_TOTAL
                val res = client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(metrique),
                        timeRangeFilter = TimeRangeFilter.between(debut.atStartOfDay(), fin.plusDays(1).atStartOfDay()),
                        timeRangeSlicer = Period.ofDays(1),
                    )
                ).associate { g ->
                    val v = if (m == Mesure.PAS) g.result[StepsRecord.COUNT_TOTAL]?.toDouble()
                    else g.result[DistanceRecord.DISTANCE_TOTAL]?.inKilometers
                    g.startTime.toLocalDate() to v
                }
                jours.map { d ->
                    val v = res[d]?.takeIf { it > 0 }
                        ?: if (m == Mesure.PAS) HistoriqueImporte.pas(d)?.toDouble() else null
                    JourStat(d, v ?: 0.0)
                }
            }
            Mesure.INTENSITE -> {
                val minutes = minutesIntensivesParJour(de, a, fcMax)
                jours.map { d -> JourStat(d, (minutes[d] ?: 0).toDouble()) }
            }
            Mesure.ACTIVITE -> {
                val minutes = activiteParTranche(de, a, Reglages.CADENCE_ACTIVE) { it.day() }
                jours.map { d -> JourStat(d, (minutes[d] ?: 0).toDouble()) }
            }
            Mesure.POIDS -> {
                val pesees = bodyMeasures(de).groupBy { it.time.day() }
                jours.map { d ->
                    val p = pesees[d]?.last()
                    JourStat(d, p?.weightKg, haut = p?.fatPercent)
                }
            }
        }
    }

    private fun Instant.hhmm(): String = atZone(zone).let { "%02d:%02d".format(it.hour, it.minute) }

    /** Minutes intensives par jour (hors sommeil) : ≥ 70 % FC max ×1, ≥ 80 % ×2. */
    private suspend fun minutesIntensivesParJour(de: Instant, a: Instant, fcMax: Int): Map<LocalDate, Int> =
        intensiteParTranche(de, a, fcMax) { it.day() }

    private suspend fun <K> intensiteParTranche(de: Instant, a: Instant, fcMax: Int, cle: (Instant) -> K): Map<K, Int> {
        val nuits = sleepNights(de.minus(Duration.ofDays(1))).sortedBy { it.end }
        val samples = readAll(HeartRateRecord::class, de, a)
            .flatMap { it.samples }.filter { it.time >= de && it.time < a }.sortedBy { it.time }
        val secondes = mutableMapOf<K, Double>()
        // Les mesures et les nuits sont triées : on avance dans les nuits au fil des mesures.
        var k = 0
        samples.zipWithNext().forEach { (x, y) ->
            val dt = Duration.between(x.time, y.time)
            if (dt.isNegative || dt.isZero || dt > Duration.ofMinutes(2)) return@forEach
            while (k < nuits.size && nuits[k].end <= x.time) k++
            if (k < nuits.size && x.time >= nuits[k].start) return@forEach
            val pct = x.beatsPerMinute.toDouble() / fcMax
            val f = when {
                pct >= 0.8 -> 2.0
                pct >= 0.7 -> 1.0
                else -> 0.0
            }
            if (f > 0) secondes[cle(x.time)] = (secondes[cle(x.time)] ?: 0.0) + dt.seconds * f
        }
        return secondes.mapValues { (it.value / 60).toInt() }
    }

    /**
     * Durée d'activité : chaque minute où la montre a compté au moins [cadence] pas par minute,
     * plus les minutes des séances, sans compter deux fois la même minute.
     */
    private suspend fun <K> activiteParTranche(de: Instant, a: Instant, cadence: Int, cle: (Instant) -> K): Map<K, Int> {
        val minutes = HashSet<Long>()
        readAll(StepsRecord::class, de, a).forEach { r ->
            val duree = Duration.between(r.startTime, r.endTime).toMinutes().coerceAtLeast(1)
            if (r.count.toDouble() / duree >= cadence) {
                var t = r.startTime.epochSecond / 60
                val fin = (r.endTime.epochSecond - 1) / 60
                while (t <= fin) { minutes += t; t++ }
            }
        }
        readAll(ExerciseSessionRecord::class, de.minus(Duration.ofHours(6)), a).forEach { s ->
            var t = s.startTime.epochSecond / 60
            val fin = (s.endTime.epochSecond - 1) / 60
            while (t <= fin) { minutes += t; t++ }
        }
        val debutMin = de.epochSecond / 60
        val finMin = a.epochSecond / 60
        return minutes.filter { it in debutMin until finMin }
            .groupingBy { cle(Instant.ofEpochSecond(it * 60)) }.eachCount()
    }

    /** Le détail d'une journée (vue Jour). */
    suspend fun detailJour(m: Mesure, d: LocalDate, fcMax: Int): DetailJour {
        val de = debutDe(d)
        val a = finDe(d)
        return when (m) {
            Mesure.FC -> {
                val s = readAll(HeartRateRecord::class, de, a).flatMap { it.samples }
                    .filter { it.time >= de && it.time < a }.sortedBy { it.time }
                val repos = restingHrByDay(de).firstOrNull { it.date == d }?.value
                DetailJour(
                    d,
                    courbe = s.groupBy { it.time.epochSecond / 300 }
                        .map { (_, g) -> PointH(g.first().time.heureDuJour(), g.map { it.beatsPerMinute }.average().toFloat()) }
                        .sortedBy { it.heure },
                    resume = listOfNotNull(
                        repos?.let { tx("Repos", "Resting") to "${it.toInt()} bpm" },
                        s.minOfOrNull { it.beatsPerMinute }?.let { "Min" to "$it bpm" },
                        s.maxOfOrNull { it.beatsPerMinute }?.let { "Max" to "$it bpm" },
                        s.takeIf { it.isNotEmpty() }?.let { tx("Moyenne", "Average") to "${it.map { x -> x.beatsPerMinute }.average().toInt()} bpm" },
                    ),
                )
            }
            Mesure.SOMMEIL -> {
                val sessions = readAll(SleepSessionRecord::class, de.minus(Duration.ofHours(12)), a)
                    .filter { it.endTime.day() == d }
                val phases = sessions.flatMap { s ->
                    if (s.stages.isEmpty()) listOf(PhaseNuit(s.startTime, s.endTime, 1))
                    else s.stages.map { st ->
                        PhaseNuit(
                            st.startTime, st.endTime,
                            when (st.stage) {
                                SleepSessionRecord.STAGE_TYPE_DEEP -> 2
                                SleepSessionRecord.STAGE_TYPE_REM -> 3
                                SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
                                SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> 0
                                else -> 1
                            },
                        )
                    }
                }.sortedBy { it.debut }
                val nuit = sleepNights(de.minus(Duration.ofHours(12))).filter { it.end.day() == d }
                    .maxByOrNull { Duration.between(it.start, it.end) }
                val sc = runCatching { scoresNuits(d, d, Reglages.BESOIN_SOMMEIL_H)[d] }.getOrNull()
                fun note(n: Int?) = n?.let { "$it / 100" } ?: "–"
                val resume = if (sc == null) emptyList() else listOf(
                    "Score" to "${sc.score} · ${sc.libelle}",
                    tx("Durée", "Duration") to note(sc.duree),
                    tx("Phases", "Stages") to note(sc.phases),
                    tx("Continuité", "Continuity") to note(sc.continuite),
                    tx("Récupération", "Recovery") to note(sc.recuperation),
                    tx("Régularité", "Regularity") to note(sc.regularite),
                )
                DetailJour(d, phases = phases, nuit = nuit, resume = resume)
            }
            Mesure.PAS, Mesure.DISTANCE -> {
                val metrique = if (m == Mesure.PAS) StepsRecord.COUNT_TOTAL else DistanceRecord.DISTANCE_TOTAL
                val heures = client.aggregateGroupByDuration(
                    AggregateGroupByDurationRequest(
                        metrics = setOf(metrique),
                        timeRangeFilter = TimeRangeFilter.between(de, a),
                        timeRangeSlicer = Duration.ofHours(1),
                    )
                ).associate { g ->
                    val v = if (m == Mesure.PAS) g.result[StepsRecord.COUNT_TOTAL]?.toDouble()
                    else g.result[DistanceRecord.DISTANCE_TOTAL]?.inKilometers
                    g.startTime.atZone(zone).hour to (v ?: 0.0)
                }
                val parHeure = (0 until 24).map { heures[it] ?: 0.0 }
                val total = parHeure.sum()
                val pic = parHeure.indices.maxByOrNull { parHeure[it] }?.takeIf { parHeure[it] > 0 }
                DetailJour(
                    d, parHeure = parHeure,
                    resume = listOfNotNull(
                        "Total" to if (m == Mesure.PAS) "%,d".format(total.toLong()).replace(',', ' ') else "%.2f km".format(total),
                        pic?.let { tx("Heure la plus active", "Most active hour") to "${it} h – ${it + 1} h" },
                    ),
                )
            }
            Mesure.INTENSITE -> {
                val parH = intensiteParTranche(de, a, fcMax) { it.atZone(zone).hour }
                val parHeure = (0 until 24).map { (parH[it] ?: 0).toDouble() }
                DetailJour(d, parHeure = parHeure, resume = listOf("Total" to "${parHeure.sum().toInt()} min"))
            }
            Mesure.ACTIVITE -> {
                val parH = activiteParTranche(de, a, Reglages.CADENCE_ACTIVE) { it.atZone(zone).hour }
                val parHeure = (0 until 24).map { (parH[it] ?: 0).toDouble() }
                val total = parHeure.sum().toInt()
                DetailJour(d, parHeure = parHeure, resume = listOf("Total" to "${total / 60} h ${"%02d".format(total % 60)}"))
            }
            Mesure.POIDS -> {
                val pesees = bodyMeasures(daysAgo(365))
                DetailJour(
                    d,
                    pesees = pesees.filter { it.time.day() == d },
                    composition = pesees.lastOrNull { it.time.day() <= d },
                )
            }
        }
    }

    // ---------- Forme, charge et comparaison annuelle ----------

    /** FC au repos par jour ; à défaut, la FC la plus basse de la journée. */
    private suspend fun fcReposParJour(de: LocalDate, a: LocalDate): Map<LocalDate, Double> {
        val fin = minOf(debutDe(a.plusDays(1)), Instant.now())
        val repos = readAll(RestingHeartRateRecord::class, debutDe(de), fin)
        val lues = if (repos.isNotEmpty()) {
            repos.groupBy { it.time.day() }.mapValues { (_, r) -> r.map { it.beatsPerMinute.toDouble() }.average() }
        } else {
            parJourEntre(de, a, HeartRateRecord.BPM_MIN).mapValues { it.value.toDouble() }
        }
        return avecFcImportee(lues, de, a)
    }

    /**
     * FC au repos des [jours] derniers jours si elles dépassent toutes la moyenne des 30 jours d'avant
     * d'au moins [seuil] bpm ; null sinon (ou s'il manque des données).
     */
    suspend fun alerteFcRepos(seuil: Double, jours: Int): Pair<List<Double>, Double>? {
        val auj = LocalDate.now(zone)
        val rhr = fcReposParJour(auj.minusDays(jours + 30L), auj)
        val valeurs = (jours - 1 downTo 0).map { rhr[auj.minusDays(it.toLong())] ?: return null }
        val ref = (jours..jours + 29).mapNotNull { rhr[auj.minusDays(it.toLong())] }
            .takeIf { it.size >= 10 }?.average() ?: return null
        return if (valeurs.all { it >= ref + seuil }) valeurs to ref else null
    }

    /**
     * Score de forme sur 100 : FC au repos face à ta moyenne sur 30 jours (40 %),
     * score de la nuit (40 %, à défaut : durée face à 7 h 30 et sommeil profond habituel),
     * charge des 3 jours précédents face à ta moyenne (20 %).
     */
    suspend fun forme(fcMax: Int, scores: Map<LocalDate, ScoreNuit>? = null): Forme {
        val auj = LocalDate.now(zone)
        val debut = auj.minusDays(59)
        val rhr = fcReposParJour(debut, auj)
        val nuits = sleepNights(debutDe(debut)).groupBy { it.end.day() }
        // Minutes intensives par jour sur 120 jours (lues par tranches de 30 jours) ;
        // un jour sans données compte comme un jour de repos (0 minute).
        val departCharge = auj.minusDays(119)
        val inten = mutableMapOf<LocalDate, Int>()
        var tranche = departCharge
        while (tranche <= auj) {
            val finTranche = minOf(tranche.plusDays(30), auj.plusDays(1))
            inten += minutesIntensivesParJour(debutDe(tranche), minOf(debutDe(finTranche), Instant.now()), fcMax)
            tranche = finTranche
        }
        fun i(d: LocalDate) = inten[d] ?: 0

        // Moyennes lissées (exponentielles) : aiguë sur 7 jours, chronique sur 42 jours.
        val la = 2.0 / (7 + 1)
        val lc = 2.0 / (42 + 1)
        var a = (0L..13L).map { i(departCharge.plusDays(it)).toDouble() }.average()
        var c = a
        val ewma = mutableMapOf<LocalDate, Pair<Double, Double>>()
        var jourE = departCharge
        while (jourE <= auj) {
            val x = i(jourE).toDouble()
            a += la * (x - a)
            c += lc * (x - c)
            ewma[jourE] = a to c
            jourE = jourE.plusDays(1)
        }
        fun ratioDu(d: LocalDate): Double? = ewma[d]?.let { (ai, ch) -> if (ch > 0.5) ai / ch else null }

        val parJour28 = (0..27).map { k -> auj.minusDays(27L - k).let { Point(it, i(it).toDouble()) } }
        val (aAuj, cAuj) = ewma.getValue(auj)

        fun profond(d: LocalDate): Long? =
            nuits[d]?.filter { it.hasStages }?.takeIf { it.isNotEmpty() }?.sumOf { it.deep.toMinutes() }

        fun jour(d: LocalDate): FormeJour? {
            val ref = (1..30).mapNotNull { rhr[d.minusDays(it.toLong())] }.takeIf { it.size >= 5 }?.average()
            val fc = rhr[d]
            val noteFc = if (fc != null && ref != null) (90 - (fc - ref) * 10).roundToInt().coerceIn(0, 100) else null

            val h = nuits[d]?.sumOf { it.asleep.toMinutes() }?.div(60.0)
            val deep = profond(d)
            val refDeep = (1..30).mapNotNull { profond(d.minusDays(it.toLong())) }.takeIf { it.size >= 5 }?.average()
            val noteSommeil = scores?.get(d)?.score ?: h?.let { hh ->
                val duree = (hh / 7.5 * 100).coerceIn(0.0, 100.0)
                if (deep != null && refDeep != null && refDeep > 0) duree * 0.7 + (deep / refDeep * 100).coerceIn(0.0, 100.0) * 0.3
                else duree
            }?.roundToInt()

            // Charge de la veille (la séance du jour ne pénalise pas la forme du matin).
            val ratio = ratioDu(d.minusDays(1))
            val noteCharge = when {
                ewma[d.minusDays(1)] == null -> null
                ratio == null || ratio <= 1.2 -> 100
                else -> (100 - (ratio - 1.2) * 100).roundToInt().coerceIn(20, 100)
            }
            if (noteFc == null && noteSommeil == null) return null
            val parts = listOfNotNull(noteFc?.let { it to 0.4 }, noteSommeil?.let { it to 0.4 }, noteCharge?.let { it to 0.2 })
            val score = (parts.sumOf { it.first * it.second } / parts.sumOf { it.second }).roundToInt()
            return FormeJour(d, score, noteFc, noteSommeil, noteCharge, fc, ref, h, deep, ratio)
        }

        val historique = (0..29).mapNotNull { k ->
            val d = auj.minusDays(29L - k)
            jour(d)?.let { Point(d, it.score.toDouble()) }
        }
        val formeAuj = jour(auj)

        // Effort conseillé aujourd'hui (minutes intensives) : le maximum qui garde le ratio sous 1,4 ce soir,
        // réduit si la forme du matin est moyenne ou basse. Le bas de la fourchette en est la moitié.
        val (aHier, cHier) = ewma[auj.minusDays(1)] ?: (aAuj to cAuj)
        val facteur = when {
            formeAuj == null -> 0.8
            formeAuj.score >= 75 -> 1.0
            formeAuj.score >= 50 -> 0.8
            else -> 0.4
        }
        val plafond = (1.4 * cHier * (1 - lc) - aHier * (1 - la)) / (la - 1.4 * lc)
        fun arrondi5(v: Double) = ((v / 5).roundToInt() * 5)
        val effortMax = arrondi5((plafond * facteur).coerceAtLeast(0.0)).takeIf { cHier > 0.5 }
        val effortMin = effortMax?.let { arrondi5(it * 0.5) }

        val charge = Charge(
            aigue = (aAuj * 7).roundToInt(),
            chronique = cAuj * 7,
            ratio = ratioDu(auj),
            parJour = parJour28,
            ecartSemaine = (aAuj - cAuj) * 7,
            effortMin = effortMin,
            effortMax = effortMax,
            faitAujourdhui = i(auj),
        )
        return Forme(formeAuj, historique, charge)
    }

    /** Du 1er du mois à aujourd'hui, face aux mêmes dates l'an dernier. */
    suspend fun comparaisonAnnuelle(fcMax: Int): ComparaisonAnnuelle {
        val fin = LocalDate.now(zone)
        val debut = fin.withDayOfMonth(1)
        fun List<Double>.moy() = takeIf { it.isNotEmpty() }?.average()

        suspend fun valeurs(x: LocalDate, y: LocalDate): List<Double?> {
            val de = debutDe(x)
            val a = minOf(debutDe(y.plusDays(1)), Instant.now())
            val pas = parJourEntre(x, y, StepsRecord.COUNT_TOTAL).values.filter { it > 0 }.map { it.toDouble() }
            val sommeil = sleepNights(de, a).hoursByDay().filter { it.date >= x && it.date <= y }.map { it.value }
            val fc = fcReposParJour(x, y).values.toList()
            val jours = ChronoUnit.DAYS.between(x, y) + 1
            val inten = if (fc.isNotEmpty()) minutesIntensivesParJour(de, a, fcMax).values.sum() * 7.0 / jours else null
            val poids = bodyMeasures(de).filter { it.time < a }.map { it.weightKg }
            return listOf(pas.moy(), sommeil.moy(), fc.moy(), inten, poids.moy())
        }

        val maintenant = valeurs(debut, fin)
        val avant = valeurs(debut.minusYears(1), fin.minusYears(1))
        fun c(i: Int) = Comparatif(maintenant[i], avant[i])
        return ComparaisonAnnuelle(debut, fin, c(0), c(1), c(2), c(3), c(4))
    }

    // ---------- Progression, VO2max, sommeil ----------

    /** Baisse de la FC 1 et 2 minutes après la fin, à partir des mesures autour de la fin. */
    private fun recuperation(fin: Instant, mesures: List<Pair<Instant, Long>>): Recuperation? {
        val avant = mesures.filter { it.first <= fin && it.first > fin.minusSeconds(60) }
        val fcFin = avant.maxOfOrNull { it.second } ?: return null
        fun vers(s: Long) = mesures
            .filter { abs(Duration.between(fin.plusSeconds(s), it.first).seconds) <= 30 }
            .minByOrNull { abs(Duration.between(fin.plusSeconds(s), it.first).seconds) }?.second
        val b1 = vers(60)?.let { fcFin - it }
        val b2 = vers(120)?.let { fcFin - it }
        if (b1 == null && b2 == null) return null
        return Recuperation(fcFin, b1, b2)
    }

    private suspend fun mesuresFc(de: Instant, a: Instant): List<Pair<Instant, Long>> =
        readAll(HeartRateRecord::class, de, a).flatMap { it.samples }
            .filter { it.time >= de && it.time <= a }.sortedBy { it.time }.map { it.time to it.beatsPerMinute }

    suspend fun recuperation(w: Workout): Recuperation? =
        recuperation(w.end, mesuresFc(w.end.minusSeconds(90), w.end.plusSeconds(180)))

    /** Séances des 12 derniers mois : FC, zones 4-5 et récupération. */
    suspend fun progression(fcMax: Int): Progression {
        val seances = readAll(ExerciseSessionRecord::class, daysAgo(365)).sortedBy { it.startTime }
        val points = seances.map { s ->
            val m = mesuresFc(s.startTime, s.endTime.plusSeconds(180))
            val pendant = m.filter { it.first <= s.endTime }
            var z45 = 0L
            pendant.zipWithNext().forEach { (x, y) ->
                val dt = Duration.between(x.first, y.first).seconds
                if (dt in 1L..120L && x.second >= fcMax * 0.8) z45 += dt
            }
            PointSeance(
                date = s.startTime.day(),
                fcMoy = pendant.takeIf { it.isNotEmpty() }?.map { it.second.toDouble() }?.average(),
                fcMax = pendant.maxOfOrNull { it.second },
                zones45Min = z45 / 60.0,
                recup = recuperation(s.endTime, m),
            )
        }
        val parMois = points.groupBy { it.date.withDayOfMonth(1) }
            .map { (mois, p) -> Point(mois, p.sumOf { it.zones45Min }) }.sortedBy { it.date }
        val record = points.filter { it.fcMax != null }.maxByOrNull { it.fcMax!! }
        return Progression(points, parMois, record?.fcMax, record?.date)
    }

    /**
     * VO2max estimé mois par mois, avec deux formules pondérées 50/50 :
     * Uth (15,3 × FC max ÷ FC au repos) et Jackson 1990 (âge, sexe, % de graisse ou IMC, niveau d'activité).
     * Jackson n'est calculé que si l'année de naissance et le sexe sont renseignés, et s'il existe une pesée.
     * À lire comme une tendance : la valeur absolue a une marge d'environ ±10 à 15 %.
     */
    suspend fun vo2max(fcMax: Int, naissance: Int?, homme: Boolean?, tailleCm: Int?): List<Vo2Mois> {
        val auj = LocalDate.now(zone)
        val mois = fcReposParJour(auj.minusDays(364), auj).entries
            .groupBy { it.key.withDayOfMonth(1) }
            .filter { it.value.size >= 5 }
            .toSortedMap()
        if (mois.isEmpty()) return emptyList()
        val pesees = if (naissance != null && homme != null)
            bodyMeasures(debutDe(mois.firstKey().minusDays(90))).sortedBy { it.time } else emptyList()
        val parSeances = runCatching { vo2Seances(debutDe(mois.firstKey()), fcMax, mois.mapValues { (_, j) -> j.map { it.value }.average() }) }
            .getOrDefault(emptyMap())

        return mois.map { (m, jours) ->
            val uth = 15.3 * fcMax / jours.map { it.value }.average()
            var jackson: Double? = null
            var parGraisse = false
            if (naissance != null && homme != null) {
                val fin = m.plusMonths(1)
                // Pesées du mois, ou à défaut la dernière pesée avant ce mois.
                val ref = pesees.filter { it.time.day() >= m && it.time.day() < fin }
                    .ifEmpty { listOfNotNull(pesees.lastOrNull { it.time.day() < m }) }
                if (ref.isNotEmpty()) {
                    // Niveau d'activité (échelle de Jackson, 0 à 7) d'après les minutes intensives par semaine portée.
                    val minutes = minutesIntensivesParJour(debutDe(m), minOf(debutDe(fin), Instant.now()), fcMax).values.sum()
                    val parSemaine = minutes * 7.0 / jours.size
                    val niveau = when {
                        parSemaine < 10 -> 2.0
                        parSemaine < 30 -> 4.0
                        parSemaine < 60 -> 5.0
                        parSemaine < 180 -> 6.0
                        else -> 7.0
                    }
                    val age = (m.year - naissance).toDouble()
                    val sexe = if (homme) 1.0 else 0.0
                    val graisse = ref.mapNotNull { it.fatPercent }.takeIf { it.isNotEmpty() }?.average()
                    if (graisse != null) {
                        jackson = 50.513 + 1.589 * niveau - 0.289 * age - 0.552 * graisse + 5.863 * sexe
                        parGraisse = true
                    } else if (tailleCm != null) {
                        val t = tailleCm / 100.0
                        val imc = ref.map { it.weightKg }.average() / (t * t)
                        jackson = 56.363 + 1.921 * niveau - 0.381 * age - 0.754 * imc + 10.987 * sexe
                    }
                }
            }
            val seances = parSeances[m]
            Vo2Mois(m, uth, jackson, parGraisse, seances?.first, seances?.second ?: 0)
        }
    }

    /**
     * VO2max d'après les marches et footings (au moins 10 min, avec distance et FC moyenne), par mois :
     * oxygène consommé à cette vitesse (ACSM : marche 3,5 + 0,1 × v, course 3,5 + 0,2 × v, v en m/min),
     * puis extrapolé jusqu'à la FC max par la réserve cardiaque (% de VO2 de réserve ≈ % de FC de réserve).
     * On ne garde que les séances entre 40 et 95 % de la réserve : en dessous, l'extrapolation est trop incertaine.
     * Renvoie la médiane du mois et le nombre de séances retenues.
     */
    private suspend fun vo2Seances(depuis: Instant, fcMax: Int, reposParMois: Map<LocalDate, Double>): Map<LocalDate, Pair<Double, Int>> {
        val E = ExerciseSessionRecord
        val types = setOf(E.EXERCISE_TYPE_WALKING, E.EXERCISE_TYPE_RUNNING, E.EXERCISE_TYPE_RUNNING_TREADMILL)
        val parMois = mutableMapOf<LocalDate, MutableList<Double>>()
        for (s in readAll(ExerciseSessionRecord::class, depuis)) {
            if (s.exerciseType !in types) continue
            val minutes = Duration.between(s.startTime, s.endTime).toMinutes()
            if (minutes < 10) continue
            val mois = s.startTime.day().withDayOfMonth(1)
            val repos = reposParMois[mois] ?: continue
            val agg = runCatching { aggregatSeance(s.startTime, s.endTime) }.getOrNull() ?: continue
            val distance = agg.distanceM ?: continue
            val fc = agg.fcMoy?.toDouble() ?: continue
            val v = distance / minutes
            if (v < 50 || v > 400) continue
            val course = s.exerciseType != E.EXERCISE_TYPE_WALKING || v > 134
            val vo2Effort = 3.5 + (if (course) 0.2 else 0.1) * v
            val reserve = (fc - repos) / (fcMax - repos)
            if (reserve < 0.40 || reserve > 0.95) continue
            val estimation = 3.5 + (vo2Effort - 3.5) / reserve
            if (estimation in 20.0..85.0) parMois.getOrPut(mois) { mutableListOf() } += estimation
        }
        memoEnregistrer()
        return parMois.mapValues { (_, l) -> l.sorted()[l.size / 2] to l.size }
    }

    /** Dette de sommeil sur 7 jours face à [besoinH], et régularité des horaires sur 14 nuits. */
    /**
     * Dette de sommeil sur 14 nuits : chaque heure manquante compte, les nuits récentes davantage (×0,9 par jour d'ancienneté).
     * Une nuit plus longue que le besoin rembourse jusqu'à 1 h.
     */
    private fun dette(parJour: Map<LocalDate, List<SleepNight>>, fin: LocalDate, besoinH: Double): Pair<Double, Int> {
        var dette = 0.0
        var n = 0
        for (k in 0L..13L) {
            val nuits = parJour[fin.minusDays(k)] ?: continue
            val h = nuits.sumOf { it.asleep.toMinutes() } / 60.0
            val ecart = if (h < besoinH) besoinH - h else -minOf(h - besoinH, 1.0)
            dette += Math.pow(0.9, k.toDouble()) * ecart
            n++
        }
        return dette.coerceAtLeast(0.0) to n
    }

    suspend fun suiviSommeil(besoinH: Double): SuiviSommeil {
        val auj = LocalDate.now(zone)
        val parJour = sleepNights(debutDe(auj.minusDays(21))).groupBy { it.end.day() }
        // Nuit principale de chaque jour : la plus longue (les siestes comptent pour la durée).
        val nuits = (13 downTo 0).mapNotNull { k ->
            val d = auj.minusDays(k.toLong())
            val n = parJour[d] ?: return@mapNotNull null
            val principale = n.maxByOrNull { it.asleep } ?: return@mapNotNull null
            NuitBarre(d, depuisMidi(principale.start), depuisMidi(principale.end), n.sumOf { it.asleep.toMinutes() } / 60.0)
        }
        val (detteH, comptees) = dette(parJour, auj, besoinH)
        val detteAvant = dette(parJour, auj.minusDays(7), besoinH).first
        val reg = regulariteDe(nuits)

        // Coach : lever habituel du type de jour de demain (semaine ou week-end), moins le besoin,
        // un quart de la dette (1 h au plus), le temps éveillé habituel au lit et 15 min d'endormissement.
        val demain = auj.plusDays(1)
        fun weekEnd(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
        val principales = parJour.filterKeys { it > auj.minusDays(21) }.mapValues { (_, n) -> n.maxBy { it.asleep } }
            .filterValues { it.asleep.toMinutes() >= 180 }
        val memeType = principales.filterKeys { weekEnd(it) == weekEnd(demain) }.values.map { depuisMidi(it.end) }
        val levers = memeType.takeIf { it.size >= 3 } ?: principales.values.map { depuisMidi(it.end) }
        val lever = levers.takeIf { it.size >= 3 }?.average()
        val eveilH = principales.values.map { it.awake.toMinutes() / 60.0 }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val coucher = lever?.let { it - besoinH - minOf(detteH / 4, 1.0) - eveilH - 0.25 }

        return SuiviSommeil(
            detteH, comptees, reg?.first, reg?.second, reg?.third, nuits, detteAvantH = detteAvant,
            coucherConseille = coucher, leverPrevu = lever,
        )
    }

    /** Score de régularité sur 100 et écarts types du coucher et du lever (min), à partir de 5 nuits. */
    private fun regulariteDe(nuits: List<NuitBarre>, min: Int = 5): Triple<Int, Int, Int>? {
        if (nuits.size < min) return null
        fun ecartType(v: List<Double>): Double {
            val m = v.average()
            return kotlin.math.sqrt(v.sumOf { (it - m) * (it - m) } / v.size)
        }
        val sdC = ecartType(nuits.map { it.coucher }) * 60
        val sdL = ecartType(nuits.map { it.lever }) * 60
        val score = (100 - (sdC + sdL) / 2 * 100 / 90).roundToInt().coerceIn(0, 100)
        return Triple(score, sdC.roundToInt(), sdL.roundToInt())
    }

    /** Régularité du sommeil sur la période : score, horaires moyens, et score semaine par semaine. */
    suspend fun regularite(p: Periode): RegulariteSommeil {
        val auj = LocalDate.now(zone)
        val debut = auj.minusDays(p.jours - 1)
        val parJour = sleepNights(debutDe(debut).minus(Duration.ofHours(12))).groupBy { it.end.day() }
        val nuits = parJour.filterKeys { it >= debut }.toSortedMap().mapNotNull { (d, n) ->
            val principale = n.maxByOrNull { it.asleep } ?: return@mapNotNull null
            if (principale.asleep.toMinutes() < 120) return@mapNotNull null
            NuitBarre(d, depuisMidi(principale.start), depuisMidi(principale.end), n.sumOf { it.asleep.toMinutes() } / 60.0)
        }
        val reg = regulariteDe(nuits)
        val parSemaine = nuits.groupBy { it.reveil.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            .mapNotNull { (lundi, ns) -> regulariteDe(ns, min = 4)?.let { Point(lundi, it.first.toDouble()) } }
            .sortedBy { it.date }
        return RegulariteSommeil(
            periode = p,
            score = reg?.first,
            ecartCoucherMin = reg?.second,
            ecartLeverMin = reg?.third,
            coucherMoyen = nuits.takeIf { it.isNotEmpty() }?.map { it.coucher }?.average(),
            leverMoyen = nuits.takeIf { it.isNotEmpty() }?.map { it.lever }?.average(),
            nuits = nuits,
            parSemaine = parSemaine,
        )
    }

    /** Objectifs du jour en mode adaptatif : ta médiane des 4 dernières semaines + 5 %, un peu moins si la forme est basse. */
    suspend fun objectifsAdaptatifs(formeScore: Int?): Pair<Int?, Int?> {
        val auj = LocalDate.now(zone)
        val debut = auj.minusDays(28)
        val pas = parJourEntre(debut, auj.minusDays(1), StepsRecord.COUNT_TOTAL).values.filter { it > 1000 }.sorted()
        val act = activiteParTranche(debutDe(debut), debutDe(auj), Reglages.CADENCE_ACTIVE) { it.day() }.values.filter { it > 0 }.sorted()
        val f = if (formeScore != null && formeScore < 50) 0.9 else 1.05
        val objPas = pas.takeIf { it.size >= 7 }?.let { p ->
            ((p[p.size / 2] * f / 500).roundToInt() * 500).coerceIn(5000, 15000)
        }
        val objAct = act.takeIf { it.size >= 7 }?.let { a ->
            ((a[a.size / 2] * f / 5).roundToInt() * 5).coerceIn(20, 180)
        }
        return objPas to objAct
    }

    // ---------- Âge physiologique ----------

    /**
     * Âge physiologique estimé, mois par mois. La VO2max pèse le plus : l'âge auquel ta VO2max serait la moyenne
     * (normes approchées par une droite : 62 − 0,40 × âge chez l'homme, 53 − 0,35 × âge chez la femme), comptée à 40 %
     * et plafonnée à ±8 ans. FC au repos, sommeil, pas et poids comptent pour moitié. L'écart total reste dans ±10 ans.
     */
    suspend fun agePhysio(vo2: List<Vo2Mois>, naissance: Int, homme: Boolean, tailleCm: Int?): AgePhysio? {
        if (vo2.isEmpty()) return null
        val auj = LocalDate.now(zone)
        val debut = auj.minusDays(364)
        val rhr = runCatching { fcReposParJour(debut, auj) }.getOrDefault(emptyMap())
        val sommeil = runCatching { sleepNights(debutDe(debut)).hoursByDay() }.getOrDefault(emptyList())
            .filter { it.value >= 2 }.associate { it.date to it.value }
        val pas = runCatching { parJour(365, StepsRecord.COUNT_TOTAL) }.getOrDefault(emptyMap())
            .filterValues { it > 1000 }.mapValues { it.value.toDouble() }
        val pesees = runCatching { bodyMeasures(debutDe(debut.minusDays(90))) }.getOrDefault(emptyList())

        fun duMois(m: Map<LocalDate, Double>, mois: LocalDate, min: Int = 5): Double? =
            m.filterKeys { it.withDayOfMonth(1) == mois }.values.takeIf { it.size >= min }?.average()

        val resultats = mutableListOf<Pair<Point, List<CritereAge>>>()
        for (v in vo2.takeLast(12)) {
            val mois = v.date
            val ageReel = (mois.year - naissance).toDouble()
            val ageVo2 = if (homme) (62 - v.valeur) / 0.40 else (53 - v.valeur) / 0.35
            val criteres = mutableListOf<CritereAge>()
            var ecart = 0.0
            var premier = true
            fun ajoute(nom: String, detail: String, annees: Double) {
                // La VO2max compte en entier, les autres critères pour moitié.
                ecart += if (premier) annees else annees * 0.5
                premier = false
                criteres += CritereAge(nom, detail, if (annees < 0) true else if (annees > 0) false else null)
            }
            ajoute("VO2max", "${"%.1f".format(java.util.Locale.FRANCE, v.valeur)} ml/kg/min", ((ageVo2 - ageReel) * 0.4).coerceIn(-8.0, 8.0))
            duMois(rhr, mois)?.let { fc ->
                val a = when {
                    fc <= 55 -> -1.0
                    fc <= 60 -> -0.5
                    fc >= 70 -> 1.0
                    fc >= 65 -> 0.5
                    else -> 0.0
                }
                ajoute(tx("FC au repos", "Resting HR"), tx("${fc.roundToInt()} bpm en moyenne", "${fc.roundToInt()} bpm on average"), a)
            }
            duMois(sommeil, mois)?.let { h ->
                val a = when {
                    h < 7 -> minOf(3.0, (7 - h) * 2)
                    h <= 9 -> -0.5
                    else -> 0.5
                }
                val min = (h * 60).roundToInt()
                ajoute(tx("Sommeil", "Sleep"), "${min / 60} h ${"%02d".format(min % 60)}" + tx(" par nuit", " a night"), a)
            }
            duMois(pas, mois)?.let { p ->
                val a = when {
                    p >= 10_000 -> -1.0
                    p >= 7_500 -> -0.5
                    p < 5_000 -> 1.5
                    else -> 0.5
                }
                ajoute(tx("Pas", "Steps"), "${(p / 100).roundToInt() * 100}" + tx(" par jour", " a day"), a)
            }
            val fin = mois.plusMonths(1)
            val ref = pesees.filter { it.time.day() >= mois && it.time.day() < fin }
                .ifEmpty { listOfNotNull(pesees.lastOrNull { it.time.day() < mois }) }
            val graisse = ref.mapNotNull { it.fatPercent }.takeIf { it.isNotEmpty() }?.average()
            if (graisse != null) {
                val (ideal, haut) = if (homme) 15.0 to 20.0 else 22.0 to 28.0
                val a = when {
                    graisse <= ideal -> -1.0
                    graisse <= haut -> 0.0
                    else -> minOf(3.0, (graisse - haut) / 5)
                }
                ajoute(tx("Masse grasse", "Body fat"), "${graisse.roundToInt()} %", a)
            } else if (tailleCm != null && ref.isNotEmpty()) {
                val t = tailleCm / 100.0
                val imc = ref.map { it.weightKg }.average() / (t * t)
                val a = when {
                    imc < 18.5 -> 0.5
                    imc <= 23 -> -0.5
                    imc <= 25 -> 0.0
                    else -> minOf(3.0, (imc - 25) / 2.5)
                }
                ajoute(tx("IMC", "BMI"), "%.1f".format(java.util.Locale.FRANCE, imc), a)
            }
            val age = (ageReel + ecart.coerceIn(-10.0, 10.0)).roundToInt().coerceAtLeast(18)
            resultats += Point(mois, age.toDouble()) to criteres
        }
        val dernier = resultats.lastOrNull() ?: return null
        return AgePhysio(dernier.first.value.toInt(), dernier.second, resultats.map { it.first })
    }

    // ---------- Tendances du moment ----------

    /**
     * Pour chaque indicateur de [actifs] : la moyenne des 4 dernières semaines face à l'année d'avant
     * (12 semaines pour la FC nocturne, plus longue à lire). Une tendance n'est retenue que si l'écart dépasse
     * le seuil de l'indicateur et va dans le même sens au moins 3 semaines sur 4, avec au moins 8 semaines de référence.
     */
    suspend fun tendancesDuMoment(actifs: Set<Indicateur>, vo2: List<Vo2Mois>?, objectifPoids: Double?): List<TendanceMoment> {
        val auj = LocalDate.now(zone)
        val nbSemaines = 52
        val debut = auj.minusDays(nbSemaines * 7L - 1)
        /** Index de semaine d'un jour : 0 pour la plus ancienne, 51 pour les 7 derniers jours. */
        fun semaine(d: LocalDate): Int = nbSemaines - 1 - (ChronoUnit.DAYS.between(d, auj) / 7).toInt()
        fun parSemaine(jours: Map<LocalDate, Double>, min: Int = 3): List<Double?> {
            val g = jours.filterKeys { it >= debut && it <= auj }.entries.groupBy { semaine(it.key) }
            return (0 until nbSemaines).map { k -> g[k]?.takeIf { it.size >= min }?.map { it.value }?.average() }
        }

        val series = mutableMapOf<Indicateur, Triple<List<Double?>, Double, String>>()
        // Seuil et unité de chaque indicateur.
        if (Indicateur.FC_REPOS in actifs) {
            val fc = runCatching { fcReposParJour(debut, auj) }.getOrDefault(emptyMap())
            series[Indicateur.FC_REPOS] = Triple(parSemaine(fc), 3.0, "bpm")
        }
        val nuits = if (Indicateur.SOMMEIL in actifs || Indicateur.REGULARITE in actifs || Indicateur.RECUP in actifs)
            runCatching { sleepNights(debutDe(debut).minus(Duration.ofHours(12))) }.getOrDefault(emptyList()) else emptyList()
        if (Indicateur.SOMMEIL in actifs) {
            val h = nuits.hoursByDay().filter { it.value >= 2 }.associate { it.date to it.value }
            series[Indicateur.SOMMEIL] = Triple(parSemaine(h), 1.0 / 3, "h")
        }
        if (Indicateur.REGULARITE in actifs) {
            val principales = nuits.groupBy { it.end.day() }.mapValues { (_, n) -> n.maxBy { it.asleep } }
                .filterValues { it.asleep.toMinutes() >= 120 }
            val barres = principales.map { (d, n) -> NuitBarre(d, depuisMidi(n.start), depuisMidi(n.end), n.asleep.toMinutes() / 60.0) }
                .filter { it.reveil >= debut }
            val g = barres.groupBy { semaine(it.reveil) }
            series[Indicateur.REGULARITE] = Triple(
                (0 until nbSemaines).map { k -> g[k]?.let { regulariteDe(it, min = 4)?.first?.toDouble() } }, 10.0, "pts",
            )
        }
        if (Indicateur.RECUP in actifs) {
            val vfc = runCatching { readAll(HeartRateVariabilityRmssdRecord::class, debutDe(debut)) }.getOrDefault(emptyList())
                .groupBy { it.time.day() }.mapValues { (_, l) -> l.map { it.heartRateVariabilityMillis }.average() }
            if (vfc.size >= 30) {
                val sem = parSemaine(vfc)
                val ref = sem.dropLast(4).filterNotNull().takeIf { it.isNotEmpty() }?.average() ?: 0.0
                series[Indicateur.RECUP] = Triple(sem, maxOf(ref * 0.10, 3.0), "ms")
            } else {
                // Sans VFC : FC la plus basse de la nuit, sur 16 semaines seulement.
                val depuis = auj.minusDays(16 * 7L)
                val principales = nuits.groupBy { it.end.day() }.filterKeys { it > depuis }
                    .mapValues { (_, n) -> n.maxBy { it.asleep } }.filterValues { it.asleep.toMinutes() >= 180 }
                val bas = runCatching { fcBasseNuits(principales) }.getOrDefault(emptyMap()).mapValues { it.value.bas }
                series[Indicateur.RECUP] = Triple(parSemaine(bas), 3.0, "bpm la nuit")
            }
        }
        if (Indicateur.PAS in actifs) {
            val pas = runCatching { parJour(nbSemaines * 7L, StepsRecord.COUNT_TOTAL) }.getOrDefault(emptyMap())
                .filterValues { it > 1000 }.mapValues { it.value.toDouble() }
            series[Indicateur.PAS] = Triple(parSemaine(pas), 1000.0, "pas")
        }
        if (Indicateur.POIDS in actifs) {
            val pesees = runCatching { bodyMeasures(debutDe(debut.minusDays(30))) }.getOrDefault(emptyList())
            val lisse = tendancePoids(pesees.map { Point(it.time.day(), it.weightKg) }).associate { it.date to it.value }
            series[Indicateur.POIDS] = Triple(parSemaine(lisse, min = 1), 1.5, "kg")
        }
        if (Indicateur.VO2 in actifs && vo2 != null) {
            val parMois = vo2.associate { it.date to it.valeur }
            val jours = generateSequence(debut) { it.plusDays(1) }.takeWhile { it <= auj }
                .mapNotNull { d -> parMois[d.withDayOfMonth(1)]?.let { d to it } }.toMap()
            series[Indicateur.VO2] = Triple(parSemaine(jours, min = 1), 1.5, "ml/kg/min")
        }

        val res = mutableListOf<TendanceMoment>()
        for ((ind, serie) in series) {
            val (sem, seuil, unite) = serie
            val recentes = sem.takeLast(4)
            val anciennes = sem.dropLast(4).filterNotNull()
            if (anciennes.size < 8 || recentes.count { it != null } < 3) continue
            val actuelle = recentes.filterNotNull().average()
            val reference = anciennes.average()
            val ecart = actuelle - reference
            if (abs(ecart) < seuil) continue
            val memeSens = recentes.count { v -> v != null && (v - reference) * ecart > 0 && abs(v - reference) >= seuil / 2 }
            if (memeSens < 3) continue
            val hausse = ecart > 0
            val positive: Boolean? = when (ind) {
                Indicateur.FC_REPOS -> !hausse
                Indicateur.RECUP -> if (unite == "ms") hausse else !hausse
                Indicateur.POIDS -> objectifPoids?.let { cible -> abs(actuelle - cible) < abs(reference - cible) }
                else -> hausse
            }
            val refTexte = if (ind == Indicateur.RECUP && unite != "ms") tx("les semaines d'avant", "in the weeks before") else tx("sur l'année", "over the year")
            fun f(v: Double): String = when (ind) {
                Indicateur.SOMMEIL -> { val m = (v * 60).roundToInt(); "${m / 60} h ${"%02d".format(m % 60)}" }
                Indicateur.PAS -> "${((v / 100).roundToInt() * 100).toLong().milliersTexte()}" + tx(" pas", " steps")
                Indicateur.POIDS, Indicateur.VO2 -> "${"%.1f".format(java.util.Locale.FRANCE, v)} $unite"
                Indicateur.REGULARITE -> "${v.roundToInt()} / 100"
                else -> "${v.roundToInt()} $unite"
            }
            val nom = when (ind) {
                Indicateur.RECUP -> if (unite == "ms") tx("Ta VFC", "Your HRV") else tx("Ta FC de la nuit", "Your overnight HR")
                Indicateur.FC_REPOS -> tx("Ta FC au repos", "Your resting HR")
                Indicateur.SOMMEIL -> tx("Ton sommeil", "Your sleep")
                Indicateur.REGULARITE -> tx("Ta régularité de sommeil", "Your sleep regularity")
                Indicateur.PAS -> tx("Tes pas", "Your steps")
                Indicateur.POIDS -> tx("Ton poids", "Your weight")
                Indicateur.VO2 -> tx("Ta VO2max", "Your VO2max")
            }
            val verbe = when {
                ind == Indicateur.SOMMEIL || ind == Indicateur.REGULARITE || ind == Indicateur.VO2 ->
                    if (hausse) tx("progresse", "is improving") else tx("recule", "is slipping")
                else -> if (hausse) tx("monte", "is rising") else tx("baisse", "is falling")
            }
            res += TendanceMoment(
                indicateur = ind,
                actuelle = actuelle,
                reference = reference,
                positive = positive,
                titre = "$nom $verbe",
                phrase = tx(
                    "$nom $verbe : ${f(actuelle)} ces 4 dernières semaines, contre ${f(reference)} $refTexte.",
                    "$nom $verbe: ${f(actuelle)} over the last 4 weeks, versus ${f(reference)} $refTexte.",
                ),
                semaines = sem.takeLast(12),
                force = abs(ecart) / seuil,
                hausse = hausse,
            )
        }
        return res.sortedByDescending { it.force }
    }

    private fun Long.milliersTexte(): String = "%,d".format(java.util.Locale.FRANCE, this).replace('\u202f', ' ').replace('\u00a0', ' ')

    // ---------- Saison et récupération ----------

    /** FC au repos, sommeil et VFC mois par mois sur 12 mois, face à leur moyenne de la période. */
    suspend fun saisonRecup(): SaisonRecup {
        val auj = LocalDate.now(zone)
        val premier = auj.minusMonths(11).withDayOfMonth(1)
        val rhr = runCatching { fcReposParJour(premier, auj) }.getOrDefault(emptyMap())
        val sommeil = runCatching { sleepNights(debutDe(premier)).hoursByDay() }.getOrDefault(emptyList())
            .filter { it.value >= 2 }.associate { it.date to it.value }
        val vfc = runCatching { readAll(HeartRateVariabilityRmssdRecord::class, debutDe(premier)) }.getOrDefault(emptyList())
            .groupBy { it.time.day() }.mapValues { (_, l) -> l.map { it.heartRateVariabilityMillis }.average() }

        fun duMois(m: Map<LocalDate, Double>, mois: LocalDate): Double? =
            m.filterKeys { it.withDayOfMonth(1) == mois }.values.takeIf { it.size >= 5 }?.average()

        val mois = (0L..11L).map { premier.plusMonths(it) }.map { m ->
            MoisRecup(m, duMois(rhr, m), duMois(sommeil, m), duMois(vfc, m))
        }.filter { it.fcRepos != null || it.sommeilH != null || it.vfc != null }

        fun moy(l: List<Double?>) = l.filterNotNull().takeIf { it.isNotEmpty() }?.average()
        val moyFc = moy(mois.map { it.fcRepos })
        val moyS = moy(mois.map { it.sommeilH })
        val moyV = moy(mois.map { it.vfc })

        // Score de récupération du mois : FC plus basse, sommeil plus long (10 min = 1 point) et VFC plus haute que la moyenne.
        fun score(m: MoisRecup): Double? {
            val parts = listOfNotNull(
                m.fcRepos?.let { f -> moyFc?.let { it - f } },
                m.sommeilH?.let { h -> moyS?.let { (h - it) * 6 } },
                m.vfc?.let { v -> moyV?.let { (v - it) / 2 } },
            )
            return parts.takeIf { it.isNotEmpty() }?.sum()
        }
        val notes = mois.mapNotNull { m -> score(m)?.let { m to it } }
        val assez = notes.size >= 3
        return SaisonRecup(
            mois = mois,
            moyFc = moyFc,
            moySommeil = moyS,
            moyVfc = moyV,
            meilleur = if (assez) notes.maxBy { it.second }.first else null,
            pire = if (assez) notes.minBy { it.second }.first else null,
        )
    }

    // ---------- Tendances d'activité ----------

    /** Pas, activité et minutes intensives de la période, lus par tranches d'un mois. */
    suspend fun tendancesActivite(p: Periode, fcMax: Int, objectifPas: Int): TendancesActivite {
        val aujourdHui = LocalDate.now(zone)
        val debut = aujourdHui.minusDays(p.jours - 1)
        val pasJour = parJour(p.jours, StepsRecord.COUNT_TOTAL).filterKeys { it >= debut }
        val activite = mutableMapOf<LocalDate, Int>()
        val intensives = mutableMapOf<LocalDate, Int>()
        var d = debut
        while (d <= aujourdHui) {
            val f = minOf(d.plusDays(31), aujourdHui.plusDays(1))
            val de = debutDe(d)
            val a = minOf(debutDe(f), Instant.now())
            activite += activiteParTranche(de, a, Reglages.CADENCE_ACTIVE) { it.day() }
            intensives += minutesIntensivesParJour(de, a, fcMax)
            d = f
        }
        val jours = generateSequence(debut) { it.plusDays(1) }.takeWhile { it <= aujourdHui }.toList()
        // Un jour sans aucun pas = montre non portée : on ne le compte pas dans les moyennes.
        val portes = jours.filter { (pasJour[it] ?: 0L) > 0 }
        val pas = portes.map { Point(it, pasJour[it]!!.toDouble()) }
        val act = portes.map { Point(it, (activite[it] ?: 0).toDouble()) }
        val intJour = jours.map { Point(it, (intensives[it] ?: 0).toDouble()) }
        val intSemaine = intJour.groupBy { it.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            .map { (lundi, pts) -> Point(maxOf(lundi, debut), pts.sumOf { it.value }) }
            .sortedBy { it.date }
        fun List<Point>.lisse() = if (p == Periode.ANNEE) weeklyAverage() else this
        return TendancesActivite(
            periode = p,
            pas = pas.lisse(),
            activite = act.lisse(),
            intensivesJour = intJour,
            intensivesSemaine = intSemaine,
            joursObjectifPas = pas.count { it.value >= objectifPas },
            joursAvecPas = pas.size,
        )
    }

    // ---------- Bilan et records ----------

    /** La semaine précédente (lundi à dimanche) face à celle d'avant. */
    /** [semaineEnCours] : la semaine qui se termine aujourd'hui (bilan du dimanche soir). */
    suspend fun bilanSemaine(fcMax: Int, semaineEnCours: Boolean = false): BilanSemaine {
        val lundi = if (semaineEnCours) LocalDate.now(zone).with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        else LocalDate.now(zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val debut = lundi.minusWeeks(1)
        val fin = lundi.minusDays(1)
        val debutAvant = lundi.minusWeeks(2)
        val finAvant = debut.minusDays(1)
        val de = debutDe(debutAvant)
        val a = debutDe(lundi)
        fun LocalDate.dans(x: LocalDate, y: LocalDate) = this >= x && this <= y
        fun List<Double>.moy() = takeIf { it.isNotEmpty() }?.average()

        val pas = stepsByDay(ChronoUnit.DAYS.between(debutAvant, LocalDate.now(zone)) + 1).filterValues { it > 0 }
        val sommeil = sleepNights(de).hoursByDay()
        val seances = readAll(ExerciseSessionRecord::class, de, a)
        val intensives = minutesIntensivesParJour(de, a, fcMax)
        val poids = bodyMeasures(de).filter { it.time < a }

        fun comparer(valeur: (LocalDate, LocalDate) -> Double?) = Comparatif(valeur(debut, fin), valeur(debutAvant, finAvant))
        return BilanSemaine(
            debut = debut,
            fin = fin,
            sommeilH = comparer { x, y -> sommeil.filter { it.date.dans(x, y) }.map { it.value }.moy() },
            pas = comparer { x, y -> pas.filterKeys { it.dans(x, y) }.values.map { it.toDouble() }.moy() },
            seances = comparer { x, y -> seances.count { it.startTime.day().dans(x, y) }.toDouble() },
            intensives = comparer { x, y -> intensives.filterKeys { it.dans(x, y) }.values.sum().toDouble() },
            poids = comparer { x, y -> poids.filter { it.time.day().dans(x, y) }.map { it.weightKg }.moy() },
        )
    }

    /** Valeur par jour d'une mesure agrégée sur les [jours] derniers jours. */
    private suspend fun <T : Any> parJour(
        jours: Long,
        mesure: androidx.health.connect.client.aggregate.AggregateMetric<T>,
    ): Map<LocalDate, T> {
        val aujourdHui = LocalDate.now(zone)
        return parJourEntre(aujourdHui.minusDays(jours - 1), aujourdHui, mesure)
    }

    /** Valeur par jour d'une mesure agrégée, du jour [de] au jour [a] inclus, lue par tranches de 60 jours. */
    private suspend fun <T : Any> parJourEntre(
        de: LocalDate,
        a: LocalDate,
        mesure: androidx.health.connect.client.aggregate.AggregateMetric<T>,
    ): Map<LocalDate, T> {
        val res = mutableMapOf<LocalDate, T>()
        var debut = de
        while (debut <= a) {
            val fin = minOf(debut.plusDays(60), a.plusDays(1))
            client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(mesure),
                    timeRangeFilter = TimeRangeFilter.between(debut.atStartOfDay(), fin.atStartOfDay()),
                    timeRangeSlicer = Period.ofDays(1),
                )
            ).forEach { r -> r.result[mesure]?.let { res[r.startTime.toLocalDate()] = it } }
            debut = fin
        }
        // Les pas importés (Garmin, Samsung) comblent les jours où Health Connect n'en a pas.
        if (mesure == StepsRecord.COUNT_TOTAL && HistoriqueImporte.SOURCES.isNotEmpty()) {
            var d = de
            while (d <= a) {
                val lu = res[d] as? Long ?: 0L
                @Suppress("UNCHECKED_CAST")
                if (lu <= 0L) HistoriqueImporte.pas(d)?.let { res[d] = it as T }
                d = d.plusDays(1)
            }
        }
        return res
    }

    // ---------- Signaux de la nuit : VFC, respiration, SpO2 ----------

    /**
     * Rattache chaque mesure à une nuit (le jour du réveil) : mesures prises pendant une session de sommeil,
     * ou à défaut avant midi.
     */
    private fun parNuit(valeurs: List<Pair<Instant, Double>>, nuits: List<SleepNight>): Map<LocalDate, Double> {
        val res = mutableMapOf<LocalDate, MutableList<Double>>()
        var k = 0
        valeurs.sortedBy { it.first }.forEach { (t, x) ->
            while (k < nuits.size && nuits[k].end < t) k++
            val n = nuits.getOrNull(k)?.takeIf { t >= it.start }
            val d = n?.end?.day() ?: t.takeIf { it.atZone(zone).hour < 12 }?.day()
            if (d != null) res.getOrPut(d) { mutableListOf() } += x
        }
        return res.mapValues { it.value.average() }
    }

    /**
     * FC la plus basse de chaque nuit principale : la moyenne sur 10 minutes la plus basse, pour qu'une mesure isolée
     * ne fausse pas le résultat, et le moment où elle est atteinte.
     */
    private suspend fun fcBasseNuits(principales: Map<LocalDate, SleepNight>): Map<LocalDate, NuitFc> {
        val res = mutableMapOf<LocalDate, NuitFc>()
        for ((d, n) in principales) {
            val cle = "fcbas_$d"
            when (val m = memoLire(cle)) {
                is NuitFc -> { res[d] = m; continue }
                AUCUN -> continue
            }
            val r = fcBasseUneNuit(d, n)
            if (r != null) res[d] = r
            if (figee(n.end)) memoEcrire(cle, r ?: AUCUN)
        }
        memoEnregistrer()
        return res
    }

    private suspend fun fcBasseUneNuit(d: LocalDate, n: SleepNight): NuitFc? {
            val s = runCatching { readAll(HeartRateRecord::class, n.start, n.end) }.getOrDefault(emptyList())
                .flatMap { it.samples }
                .filter { it.time >= n.start && it.time <= n.end }
                .sortedBy { it.time }
            if (s.size < 20) return null
            var meilleur = Double.MAX_VALUE
            var tMeilleur: Instant? = null
            var j = 0
            var somme = 0.0
            for (i in s.indices) {
                if (j < i) { j = i; somme = 0.0 }
                while (j < s.size && Duration.between(s[i].time, s[j].time).toMinutes() < 10) {
                    somme += s[j].beatsPerMinute.toDouble()
                    j++
                }
                val nb = j - i
                val etendue = Duration.between(s[i].time, s[j - 1].time).toMinutes()
                if (nb >= 3 && etendue >= 6) {
                    val m = somme / nb
                    if (m < meilleur) {
                        meilleur = m
                        tMeilleur = s[i].time.plus(Duration.ofMinutes(5))
                    }
                }
                somme -= s[i].beatsPerMinute.toDouble()
            }
            val t = tMeilleur ?: return null
            val total = Duration.between(n.start, n.end).toMinutes().toDouble().coerceAtLeast(1.0)
            val fraction = (Duration.between(n.start, t).toMinutes() / total).coerceIn(0.0, 1.0)
            return NuitFc(d, meilleur, t, fraction)
    }

    /** Combien de jours de données l'appli a déjà pour construire ta normale. */
    suspend fun demarrage(): Demarrage {
        val auj = LocalDate.now(zone)
        val rhr = runCatching { fcReposParJour(auj.minusDays(99), auj) }.getOrDefault(emptyMap())
        val nuits = runCatching { sleepNights(debutDe(auj.minusDays(30))) }.getOrDefault(emptyList())
            .map { it.end.day() }.toSet().size
        val pas = runCatching { parJourEntre(auj.minusDays(28), auj.minusDays(1), StepsRecord.COUNT_TOTAL) }
            .getOrDefault(emptyMap()).values.count { it > 1000 }
        val depuis: LocalDate? = rhr.keys.minOrNull()
        return Demarrage(
            joursFc = rhr.keys.count { it > auj.minusDays(30) },
            nuits = nuits,
            joursPas = pas,
            depuis = depuis,
        )
    }

    suspend fun signauxNuit(): SignauxNuit {
        val auj = LocalDate.now(zone)
        val de = debutDe(auj.minusDays(60))
        val nuits = sleepNights(de.minus(Duration.ofDays(1))).sortedBy { it.end }
        val vfc = parNuit(
            runCatching { readAll(HeartRateVariabilityRmssdRecord::class, de) }.getOrDefault(emptyList())
                .map { it.time to it.heartRateVariabilityMillis },
            nuits,
        )
        val resp = parNuit(
            runCatching { readAll(RespiratoryRateRecord::class, de) }.getOrDefault(emptyList()).map { it.time to it.rate },
            nuits,
        )
        val spo2 = parNuit(
            runCatching { readAll(OxygenSaturationRecord::class, de) }.getOrDefault(emptyList()).map { it.time to it.percentage.value },
            nuits,
        )
        val rhr = runCatching { fcReposParJour(auj.minusDays(60), auj) }.getOrDefault(emptyMap())

        fun dernieres(m: Map<LocalDate, Double>) =
            (29L downTo 0L).mapNotNull { k -> auj.minusDays(k).let { d -> m[d]?.let { Point(d, it) } } }

        // Statut VFC
        fun moy7(fin: LocalDate) = (0L..6L).mapNotNull { vfc[fin.minusDays(it)] }.takeIf { it.size >= 3 }?.average()
        val moyenne7 = moy7(auj)
        val glissantes = (7L..60L).mapNotNull { moy7(auj.minusDays(it)) }.sorted()
        fun quantile(q: Double) = glissantes[((glissantes.size - 1) * q).roundToInt()]
        val basse = if (glissantes.size >= 14) quantile(0.1) else null
        val haute = if (glissantes.size >= 14) quantile(0.9) else null
        val etat = when {
            moyenne7 == null || basse == null || haute == null -> EtatVfc.CALIBRAGE
            moyenne7 < basse - (haute - basse) * 0.5 -> EtatVfc.BAS
            moyenne7 < basse || moyenne7 > haute -> EtatVfc.DESEQUILIBRE
            else -> EtatVfc.EQUILIBRE
        }
        val statut = StatutVfc(dernieres(vfc), moyenne7, basse, haute, etat)

        // Récupération nocturne d'après la FC : la FC la plus basse de chaque nuit face à ta plage habituelle.
        val principales = nuits.groupBy { it.end.day() }.filterKeys { it > auj.minusDays(60) }
            .mapValues { (_, n) -> n.maxBy { it.asleep } }
            .filterValues { it.asleep.toMinutes() >= 180 }
        val fcBas = runCatching { fcBasseNuits(principales) }.getOrDefault(emptyMap())
        val recup = if (fcBas.isEmpty()) null else {
            val derniere = fcBas[auj] ?: fcBas[auj.minusDays(1)]
            val avant = fcBas.filterKeys { derniere == null || it < derniere.date }.values.map { it.bas }.sorted()
            val pb = if (avant.size >= 14) avant[((avant.size - 1) * 0.1).roundToInt()] else null
            val ph = if (avant.size >= 14) avant[((avant.size - 1) * 0.9).roundToInt()] else null
            val etatFc = when {
                derniere == null || pb == null || ph == null -> EtatFcNuit.CALIBRAGE
                derniere.bas > ph + maxOf(ph - pb, 2.0) * 0.5 -> EtatFcNuit.ELEVEE
                derniere.bas > ph -> EtatFcNuit.HAUTE
                derniere.bas < pb -> EtatFcNuit.BASSE
                else -> EtatFcNuit.EQUILIBRE
            }
            RecupNocturne(
                nuits = dernieres(fcBas.mapValues { it.value.bas }),
                derniere = derniere,
                plageBasse = pb,
                plageHaute = ph,
                habituelle = avant.takeIf { it.size >= 7 }?.takeLast(30)?.average(),
                etat = etatFc,
            )
        }

        // Respiration
        val nuitsResp = dernieres(resp)
        val derniereResp = nuitsResp.lastOrNull()?.takeIf { it.date >= auj.minusDays(1) }
        val habResp = derniereResp?.let { dr ->
            (1L..30L).mapNotNull { resp[dr.date.minusDays(it)] }.takeIf { it.size >= 5 }?.average()
        }

        // Vigilance : la nuit dernière face aux 30 nuits d'avant
        fun ref(m: Map<LocalDate, Double>) = (1L..30L).mapNotNull { m[auj.minusDays(it)] }.takeIf { it.size >= 7 }?.average()
        val fr = Langue.locale
        val signaux = buildList {
            val v = rhr[auj]; val r = ref(rhr)
            if (v != null && r != null) add(Signal(tx("FC au repos", "Resting HR"), "${v.roundToInt()} bpm · " + tx("habituelle", "usual") + " ${r.roundToInt()}", v >= r + 5))
            val h = vfc[auj]; val rh = ref(vfc)
            if (h != null && rh != null) add(Signal(tx("VFC", "HRV"), "${h.roundToInt()} ms · " + tx("habituelle", "usual") + " ${rh.roundToInt()}", h <= rh * 0.85))
            else {
                // Sans VFC : la FC la plus basse de la nuit face à ta normale.
                val fb = fcBas[auj]?.bas; val rfb = ref(fcBas.mapValues { it.value.bas })
                if (fb != null && rfb != null) add(
                    Signal(tx("FC nocturne", "Overnight HR"), "${fb.roundToInt()} bpm" + tx(" au plus bas · habituelle ", " at lowest · usual ") + "${rfb.roundToInt()}", fb >= rfb + 4)
                )
            }
            val b = resp[auj]; val rb = ref(resp)
            if (b != null && rb != null) add(
                Signal(tx("Respiration", "Breathing"), String.format(fr, tx("%.1f /min · habituelle %.1f", "%.1f /min · usual %.1f"), b, rb), b >= rb + 1.0)
            )
            val o = spo2[auj]; val ro = ref(spo2)
            if (o != null && ro != null) add(
                Signal("SpO2", "${o.roundToInt()} % · " + tx("habituelle", "usual") + " ${ro.roundToInt()}" + tx(" (indicatif)", " (indicative)"), o <= ro - 2, compte = false)
            )
        }
        return SignauxNuit(statut, Respiration(nuitsResp, derniereResp, habResp), Vigilance(signaux), recup)
    }

    // ---------- Score de la nuit ----------

    /** Heure en décimal comptée depuis midi (23 h 30 → 11,5 ; 1 h → 13), pour comparer des couchers. */
    private fun depuisMidi(t: Instant): Double {
        val z = t.atZone(zone)
        val h = z.hour + z.minute / 60.0
        return if (h >= 12) h - 12 else h + 12
    }

    /**
     * Score de chaque nuit de [debut] à [fin] (jour du réveil), sur 100 :
     * durée face à [besoinH] (35), phases profond et paradoxal (25), continuité (15),
     * récupération : FC, VFC et respiration face aux 30 nuits d'avant (15), régularité du coucher (10).
     * Un critère sous 50 plafonne la note à sa valeur + 30 (maillon faible).
     */
    suspend fun scoresNuits(debut: LocalDate, fin: LocalDate, besoinH: Double): Map<LocalDate, ScoreNuit> {
        val de = debutDe(debut.minusDays(30))
        val a = finDe(fin)
        val sessions = sleepNights(de.minus(Duration.ofHours(12)), a).sortedBy { it.end }
        val parJour = sessions.groupBy { it.end.day() }
        if (parJour.isEmpty()) return emptyMap()
        val principales = parJour.mapValues { (_, n) -> n.maxBy { it.asleep } }

        // FC moyenne pendant chaque nuit principale
        val fcNuit = mutableMapOf<LocalDate, Double>()
        principales.forEach { (d, n) ->
            val cle = "fcnuit_$d"
            val m = memoLire(cle)
            if (m is Double) { fcNuit[d] = m; return@forEach }
            if (m == AUCUN) return@forEach
            val v = runCatching {
                client.aggregate(
                    AggregateRequest(setOf(HeartRateRecord.BPM_AVG), TimeRangeFilter.between(n.start, n.end))
                )[HeartRateRecord.BPM_AVG]
            }.getOrNull()?.toDouble()
            if (v != null) fcNuit[d] = v
            if (figee(n.end)) memoEcrire(cle, v ?: AUCUN)
        }
        memoEnregistrer()
        val vfc = parNuit(
            runCatching { readAll(HeartRateVariabilityRmssdRecord::class, de, a) }.getOrDefault(emptyList())
                .map { it.time to it.heartRateVariabilityMillis },
            sessions,
        )
        val resp = parNuit(
            runCatching { readAll(RespiratoryRateRecord::class, de, a) }.getOrDefault(emptyList()).map { it.time to it.rate },
            sessions,
        )
        fun ref(m: Map<LocalDate, Double>, d: LocalDate) =
            (1L..30L).mapNotNull { m[d.minusDays(it)] }.takeIf { it.size >= 5 }?.average()
        // Sans VFC : FC la plus basse de la nuit et moment où elle est atteinte.
        val sansVfc = vfc.isEmpty()
        val fcBas = if (sansVfc) runCatching { fcBasseNuits(principales) }.getOrDefault(emptyMap()) else emptyMap()
        val basParNuit = fcBas.mapValues { it.value.bas }

        val res = mutableMapOf<LocalDate, ScoreNuit>()
        var d = debut
        while (d <= fin) {
            val nuits = parJour[d]
            val p = principales[d]
            if (nuits != null && p != null) {
                // Durée : 100 dès que le besoin est couvert, 0 à 60 % du besoin ; le manque coûte vite.
                val dormiH = nuits.sumOf { it.asleep.toMinutes() } / 60.0
                val duree = ((dormiH / besoinH - 0.6) / 0.4).coerceIn(0.0, 1.0).pow(1.3) * 100

                // Phases : profond idéal 15 à 25 %, paradoxal idéal 20 à 25 %.
                fun plage(x: Double, bas: Double, haut: Double) = when {
                    x < bas -> x / bas * 100
                    x > haut -> (100 - (x - haut) * 400).coerceAtLeast(0.0)
                    else -> 100.0
                }
                val total = p.asleep.toMinutes().toDouble().coerceAtLeast(1.0)
                val phases = if (p.hasStages)
                    (plage(p.deep.toMinutes() / total, 0.15, 0.25) + plage(p.rem.toMinutes() / total, 0.20, 0.25)) / 2
                else null

                // Continuité : minutes d'éveil et réveils au-delà de 2.
                val continuite = if (p.hasStages)
                    (100 - p.awake.toMinutes() * 1.5 - maxOf(0, p.reveils - 2) * 8.0).coerceIn(0.0, 100.0)
                else null

                // Récupération : FC, VFC et respiration de la nuit face à tes 30 nuits d'avant.
                // Une nuit dans ta moyenne vaut 75 ; 100 seulement si elle est nettement meilleure.
                fun fcPart(v: Double, r: Double) =
                    (if (v <= r) 75 + (r - v) * 8.5 else 75 - (v - r) * 7.5).coerceIn(0.0, 100.0)
                val parts = listOfNotNull(
                    fcNuit[d]?.let { v -> ref(fcNuit, d)?.let { r -> fcPart(v, r) } },
                    vfc[d]?.let { v -> ref(vfc, d)?.let { r ->
                        (if (v >= r) 75 + (v / r - 1) * 250 else 75 - (1 - v / r) * 190).coerceIn(0.0, 100.0)
                    } },
                    resp[d]?.let { v -> ref(resp, d)?.let { r ->
                        (if (v <= r) 75 + (r - v) * 50 else 75 - (v - r) * 30).coerceIn(0.0, 100.0)
                    } },
                    basParNuit[d]?.let { v -> ref(basParNuit, d)?.let { r -> fcPart(v, r) } },
                    // Point bas atteint dans la première moitié de la nuit : 100 ; au réveil : 40.
                    fcBas[d]?.let { f -> (100 - maxOf(0.0, f.fraction - 0.5) * 120).coerceIn(0.0, 100.0) },
                )
                val recuperation = parts.takeIf { it.isNotEmpty() }?.average()

                // Régularité : coucher face à la moyenne des 14 nuits d'avant (15 min de marge).
                val couchers = (1L..14L).mapNotNull { k -> principales[d.minusDays(k)]?.let { depuisMidi(it.start) } }
                val regularite = if (couchers.size >= 5) {
                    val ecartMin = abs(depuisMidi(p.start) - couchers.average()) * 60
                    (100 - maxOf(0.0, ecartMin - 15) * 0.8).coerceIn(0.0, 100.0)
                } else null

                val criteres = listOf(duree to 35.0, phases to 25.0, continuite to 15.0, recuperation to 15.0, regularite to 10.0)
                    .filter { it.first != null }
                val moyenne = criteres.sumOf { it.first!! * it.second } / criteres.sumOf { it.second }
                // Maillon faible : un critère sous 50 empêche de dépasser sa note + 30.
                val pire = criteres.minOf { it.first!! }
                val score = (if (pire < 50) minOf(moyenne, pire + 30) else moyenne).roundToInt()
                res[d] = ScoreNuit(
                    d, score,
                    duree.roundToInt(), phases?.roundToInt(), continuite?.roundToInt(),
                    recuperation?.roundToInt(), regularite?.roundToInt(),
                )
            }
            d = d.plusDays(1)
        }
        return res
    }

    // ---------- Activité et habitudes face au sommeil ----------

    /**
     * Pour chaque journée des 90 derniers jours : pas, minutes d'activité, séances,
     * et le score de la nuit qui suit (réveil le lendemain).
     */
    suspend fun activiteSommeil(besoinH: Double): ActiviteSommeil {
        val auj = LocalDate.now(zone)
        val debut = auj.minusDays(90)
        val de = debutDe(debut)
        val scores = scoresNuits(debut.plusDays(1), auj, besoinH)
        val sessions = sleepNights(de.minus(Duration.ofHours(12))).sortedBy { it.end }
        val nuits = sessions.groupBy { it.end.day() }
        val vfc = parNuit(
            runCatching { readAll(HeartRateVariabilityRmssdRecord::class, de) }.getOrDefault(emptyList())
                .map { it.time to it.heartRateVariabilityMillis },
            sessions,
        )
        val pas = parJourEntre(debut, auj.minusDays(1), StepsRecord.COUNT_TOTAL)
        val act = activiteParTranche(de, debutDe(auj), Reglages.CADENCE_ACTIVE) { it.day() }
        val seances = readAll(ExerciseSessionRecord::class, de, debutDe(auj))
        // Séance du soir : terminée après 19 h (ou dans la nuit).
        val soir = seances.filter { s -> s.endTime.atZone(zone).hour.let { it >= 19 || it < 4 } }
            .map { it.startTime.day() }.toSet()
        val journee = seances.map { it.startTime.day() }.toSet() - soir

        // Journées où la montre a été portée et dont la nuit suivante a un score.
        val jours = (1L..90L).map { auj.minusDays(it) }
            .filter { d -> (pas[d] ?: 0L) > 1000 && scores[d.plusDays(1)] != null }

        fun groupe(nom: String, ds: List<LocalDate>): GroupeNuits {
            fun List<Double>.moy() = takeIf { it.isNotEmpty() }?.average()
            val apres = ds.map { it.plusDays(1) }
            return GroupeNuits(
                nom = nom,
                jours = ds.size,
                score = apres.mapNotNull { scores[it]?.score?.toDouble() }.moy(),
                dureeH = apres.mapNotNull { d -> nuits[d]?.sumOf { it.asleep.toMinutes() }?.div(60.0) }.moy(),
                profondMin = apres.mapNotNull { d ->
                    nuits[d]?.maxByOrNull { it.asleep }?.takeIf { it.hasStages }?.deep?.toMinutes()?.toDouble()
                }.moy(),
                pasMoy = ds.mapNotNull { pas[it]?.toDouble() }.moy(),
                activiteMoy = ds.map { (act[it] ?: 0).toDouble() }.moy(),
            )
        }

        val parActivite = if (jours.size >= 9) {
            val medPas = jours.map { pas[it] ?: 0L }.sorted()[jours.size / 2].coerceAtLeast(1L).toDouble()
            val medAct = jours.map { act[it] ?: 0 }.sorted()[jours.size / 2].coerceAtLeast(1).toDouble()
            val tries = jours.sortedBy { (pas[it] ?: 0L) / medPas + (act[it] ?: 0) / medAct }
            val tiers = jours.size / 3
            listOf(
                groupe(tx("Journées calmes", "Quiet days"), tries.take(tiers)),
                groupe(tx("Journées moyennes", "Average days"), tries.drop(tiers).take(jours.size - 2 * tiers)),
                groupe(tx("Journées actives", "Active days"), tries.takeLast(tiers)),
            )
        } else emptyList()

        val parSeance = listOf(
            groupe(tx("Séance le soir", "Evening workout"), jours.filter { it in soir }),
            groupe(tx("Séance en journée", "Daytime workout"), jours.filter { it in journee }),
            groupe(tx("Pas de séance", "No workout"), jours.filter { it !in soir && it !in journee }),
        ).filter { it.jours > 0 }

        return ActiviteSommeil(parActivite, parSeance, scores.mapValues { (d, sc) -> NuitNote(sc.score, vfc[d]) })
    }

    // ---------- Calories ----------

    suspend fun calories(): Calories {
        val auj = LocalDate.now(zone)
        val debut = auj.minusDays(83)
        val pas = parJourEntre(debut, auj, StepsRecord.COUNT_TOTAL)
        fun porte(d: LocalDate) = d < auj && (pas[d] ?: 0L) > 500
        val total = runCatching { parJourEntre(debut, auj, TotalCaloriesBurnedRecord.ENERGY_TOTAL) }.getOrDefault(emptyMap())
            .mapValues { it.value.inKilocalories }
            .filter { (d, kcal) -> porte(d) && kcal > 800 }
        // Sans total, on additionne les calories actives et le métabolisme de base Withings.
        val parJourKcal = total.ifEmpty {
            val bmr = bodyMeasures(daysAgo(365)).lastOrNull { it.bmrKcal != null }?.bmrKcal
            if (bmr == null) emptyMap() else
                runCatching { parJourEntre(debut, auj, ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL) }.getOrDefault(emptyMap())
                    .filter { (d, _) -> porte(d) }
                    .mapValues { bmr + it.value.inKilocalories }
        }
        val semaines = parJourKcal.entries
            .groupBy { it.key.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            .map { (lundi, j) -> Point(lundi, j.map { it.value }.average()) }
            .sortedBy { it.date }
        val depense = parJourKcal.filterKeys { it >= auj.minusDays(28) }.values.takeIf { it.size >= 5 }?.average()
        val tendance = tendancePoids(bodyMeasures(debutDe(auj.minusDays(120))).map { Point(it.time.day(), it.weightKg) })
        val pente = penteSemaine(tendance)
        val apport = if (depense != null && pente != null) depense + pente / 7 * 7700 else null
        return Calories(semaines, depense, pente, apport, tendance.filter { it.date >= debut })
    }

    // ---------- Bilan de l'année ----------

    suspend fun bilanAnnee(annee: Int, objectifPas: Int): BilanAnnee {
        val auj = LocalDate.now(zone)
        val debut = LocalDate.of(annee, 1, 1)
        val fin = minOf(LocalDate.of(annee, 12, 31), auj)
        val de = debutDe(debut)
        val a = finDe(fin)
        fun LocalDate.dedans() = this >= debut && this <= fin

        val pas = parJourEntre(debut, fin, StepsRecord.COUNT_TOTAL).filter { it.value > 0 }
        val km = parJourEntre(debut, fin, DistanceRecord.DISTANCE_TOTAL).values.sumOf { it.inMeters } / 1000
        val sommeil = sleepNights(de, a).hoursByDay().filter { it.date.dedans() }
        val rhr = fcReposParJour(debut, fin).filterKeys { it.dedans() }
        val pesees = bodyMeasures(de).filter { it.time < a }
        val seances = workouts(de).filter { it.start < a }

        fun <T> Map<LocalDate, T>.parMois() = entries.groupBy { it.key.withDayOfMonth(1) }.toSortedMap()
        val rhrMois = rhr.parMois()
        val poidsMois = pesees.groupBy { it.time.day().withDayOfMonth(1) }.toSortedMap()

        return BilanAnnee(
            annee = annee,
            debut = debut,
            fin = fin,
            pasTotal = pas.values.sum(),
            pasMoyen = pas.values.takeIf { it.isNotEmpty() }?.average(),
            joursObjectif = pas.values.count { it >= objectifPas },
            joursAvecPas = pas.size,
            meilleurJour = pas.maxByOrNull { it.value }?.let { Exploit(it.value.toDouble(), it.key) },
            pasParMois = pas.parMois().map { (m, j) -> Point(m, j.map { it.value }.average()) },
            km = km.takeIf { it > 0 },
            seances = seances,
            sommeilMoyH = sommeil.takeIf { it.isNotEmpty() }?.map { it.value }?.average(),
            meilleureNuit = sommeil.maxByOrNull { it.value }?.let { Exploit(it.value, it.date) },
            nuits = sommeil.size,
            fcReposDebut = rhrMois.values.firstOrNull()?.map { it.value }?.average(),
            fcReposFin = rhrMois.values.lastOrNull()?.map { it.value }?.average(),
            fcReposMin = rhr.minByOrNull { it.value }?.let { Exploit(it.value, it.key) },
            poidsDebut = poidsMois.values.firstOrNull()?.map { it.weightKg }?.average(),
            poidsFin = poidsMois.values.lastOrNull()?.map { it.weightKg }?.average(),
        )
    }

    /** Records sur 12 mois, et séries de jours avec l'objectif de pas atteint. */
    suspend fun records(objectifPas: Int, joursRepos: Set<LocalDate> = emptySet()): Records {
        val depuis = daysAgo(365)
        val aujourdHui = LocalDate.now(zone)
        val pas = parJour(365, StepsRecord.COUNT_TOTAL)

        val nuit = sleepNights(depuis).filter { it.end >= depuis }.maxByOrNull { it.asleep }
        val repos = fcReposParJour(depuis.day(), aujourdHui).map { (d, v) -> Exploit(v, d) }
        val seance = readAll(ExerciseSessionRecord::class, depuis)
            .maxByOrNull { Duration.between(it.startTime, it.endTime) }
            ?.let { Workout(it.exerciseType, it.title, it.startTime, it.endTime, null, null, null) }

        // Séries : aujourd'hui ne casse pas la série tant que la journée n'est pas finie.
        var serie = 0
        var meilleure = 0
        var finMeilleure: LocalDate? = null
        var d = aujourdHui.minusDays(364)
        while (d <= aujourdHui) {
            if ((pas[d] ?: 0L) >= objectifPas) {
                serie++
                if (serie > meilleure) { meilleure = serie; finMeilleure = d }
            } else if (d in joursRepos) {
                // Jour de repos (mode malade) : la série est mise en pause, pas cassée.
            } else if (d != aujourdHui) {
                serie = 0
            }
            d = d.plusDays(1)
        }

        return Records(
            meilleureNuitH = nuit?.let { Exploit(it.asleep.toMinutes() / 60.0, it.end.day()) },
            maxPas = pas.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.let { Exploit(it.value.toDouble(), it.key) },
            fcReposMin = repos.minByOrNull { it.valeur },
            plusLongueSeance = seance,
            serieActuelle = serie,
            meilleureSerie = meilleure,
            finMeilleureSerie = finMeilleure,
        )
    }

    // ---------- Diagnostic ----------

    /** Pour chaque type : nombre de mesures, la plus récente, et les applis qui les ont écrites. */
    suspend fun sources(): List<SourceInfo> {
        suspend fun <T : Record> info(nom: String, type: KClass<T>, jours: Long, temps: (T) -> Instant): SourceInfo {
            val recs = readAll(type, daysAgo(jours))
            val derniere = recs.maxOfOrNull(temps)
            val applis = recs.map { nomAppli(it.metadata.dataOrigin.packageName) }.distinct()
            return SourceInfo(nom, jours, recs.size, derniere, applis)
        }
        return listOf(
            info(tx("Poids", "Weight"), WeightRecord::class, 365) { it.time },
            info(tx("Masse grasse", "Body fat"), BodyFatRecord::class, 365) { it.time },
            info(tx("Masse maigre", "Lean mass"), LeanBodyMassRecord::class, 365) { it.time },
            info(tx("Masse osseuse", "Bone mass"), BoneMassRecord::class, 365) { it.time },
            info(tx("Eau corporelle", "Body water"), BodyWaterMassRecord::class, 365) { it.time },
            info(tx("Métabolisme de base", "Basal metabolic rate"), BasalMetabolicRateRecord::class, 365) { it.time },
            info(tx("Pas", "Steps"), StepsRecord::class, 30) { it.endTime },
            info(tx("Fréquence cardiaque", "Heart rate"), HeartRateRecord::class, 30) { it.endTime },
            info(tx("FC au repos", "Resting HR"), RestingHeartRateRecord::class, 30) { it.time },
            info(tx("VFC", "HRV"), HeartRateVariabilityRmssdRecord::class, 30) { it.time },
            info("SpO2", OxygenSaturationRecord::class, 30) { it.time },
            info(tx("Sommeil", "Sleep"), SleepSessionRecord::class, 30) { it.endTime },
            info(tx("Séances", "Workouts"), ExerciseSessionRecord::class, 30) { it.endTime },
            info("Distance", DistanceRecord::class, 30) { it.endTime },
        )
    }

    private fun nomAppli(pkg: String): String = when {
        pkg.startsWith("nodomain.freeyourgadget.gadgetbridge") -> "Gadgetbridge"
        pkg.startsWith("com.withings") -> "Withings"
        pkg.startsWith("com.garmin") -> "Garmin Connect"
        pkg == "com.google.android.apps.fitness" -> "Google Fit"
        pkg.startsWith("com.fitbit") -> "Fitbit"
        pkg == "android" || pkg.startsWith("com.google.android.apps.healthdata") -> "Android"
        else -> pkg
    }
}

private fun List<Point>.weeklyAverage(): List<Point> =
    groupBy { it.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        .map { (d, pts) -> Point(d, pts.map { it.value }.average()) }
        .sortedBy { it.date }
