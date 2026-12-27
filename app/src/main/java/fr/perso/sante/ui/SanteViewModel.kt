package fr.perso.sante.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.perso.sante.data.BilanSemaine
import fr.perso.sante.data.BodyMeasure
import fr.perso.sante.data.ComparaisonAnnuelle
import fr.perso.sante.data.Forme
import fr.perso.sante.data.Point
import fr.perso.sante.data.Progression
import fr.perso.sante.data.Records
import fr.perso.sante.data.Recuperation
import fr.perso.sante.data.SuiviSommeil
import fr.perso.sante.data.TendancesActivite
import fr.perso.sante.data.Vo2Mois
import fr.perso.sante.data.BilanAnnee
import fr.perso.sante.data.Calories
import fr.perso.sante.data.SignauxNuit
import fr.perso.sante.data.ScoreNuit
import fr.perso.sante.data.ActiviteSommeil
import fr.perso.sante.data.RegulariteSommeil
import fr.perso.sante.data.AgePhysio
import fr.perso.sante.data.SaisonRecup
import fr.perso.sante.data.TendanceMoment
import fr.perso.sante.ui.screens.anneeDuBilan
import fr.perso.sante.data.WidgetDonnees
import fr.perso.sante.widget.Alertes
import fr.perso.sante.widget.publierWidget
import fr.perso.sante.data.DetailJour
import fr.perso.sante.data.JourStat
import fr.perso.sante.data.Mesure
import fr.perso.sante.data.Vue
import java.time.LocalDate
import fr.perso.sante.data.DaySummary
import fr.perso.sante.data.HealthRepository
import fr.perso.sante.data.HrZones
import fr.perso.sante.data.Periode
import fr.perso.sante.data.NuitInfo
import fr.perso.sante.data.SemaineWeekend
import fr.perso.sante.data.SleepVsHr
import fr.perso.sante.data.SourceInfo
import fr.perso.sante.data.Trends
import fr.perso.sante.data.WeekActivity
import fr.perso.sante.data.Workout
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit

enum class Ecran { JOUR, TENDANCES, CROISEES, SEANCES, COMPOSITION, SEANCE, SOURCES, HISTO, REGLAGES, PROGRESSION, BILAN_ANNEE }

/** Historique d'une tuile : la mesure, la vue choisie, le jour affiché (ou le dernier jour de la plage). */
data class EtatHisto(
    val mesure: Mesure,
    val vue: Vue,
    val date: LocalDate,
    val plage: List<JourStat>? = null,
    val jour: DetailJour? = null,
    val chargement: Boolean = true,
)

/** Détail d'une séance : la courbe de FC et les zones. */
data class DetailSeance(
    val seance: Workout,
    val fc: List<Pair<Instant, Long>>? = null,
    val zones: HrZones? = null,
    val recup: Recuperation? = null,
    /** Séance précédente du même sport, pour comparer. */
    val precedente: Workout? = null,
    /** Vitesse, puissance, cadence, dénivelé, tracé (null tant que la lecture n'est pas finie). */
    val extras: fr.perso.sante.data.ExtrasSeance? = null,
)

sealed interface Etat {
    data object Chargement : Etat
    data object HealthConnectAbsent : Etat
    data object AutorisationRequise : Etat
    data class Erreur(val message: String) : Etat
    data class Pret(
        val jour: DaySummary,
        val tendances: Trends,
        val semaines: List<WeekActivity>,
        val sommeilFc: List<SleepVsHr>,
        val nuits: List<NuitInfo>,
        val semaineWeekend: SemaineWeekend?,
        val seances: List<Workout>,
        val zonesDerniere: HrZones?,
        val composition: BodyMeasure?,
        val majA: Instant,
        val bilan: BilanSemaine? = null,
        val records: Records? = null,
        val activite: TendancesActivite? = null,
        val forme: Forme? = null,
        val annuel: ComparaisonAnnuelle? = null,
        val vo2: List<Vo2Mois>? = null,
        val sommeil: SuiviSommeil? = null,
        val signaux: SignauxNuit? = null,
        val calories: Calories? = null,
        /** Score de chaque nuit des 30 derniers jours. */
        val scoresNuit: Map<LocalDate, ScoreNuit>? = null,
        /** Activité et habitudes face au score de la nuit suivante (90 jours). */
        val activiteSommeil: ActiviteSommeil? = null,
        /** Régularité du sommeil sur la période choisie dans Tendances. */
        val regularite: RegulariteSommeil? = null,
        val agePhysio: AgePhysio? = null,
        val saison: SaisonRecup? = null,
        /** Tendances nettes des 4 dernières semaines, la plus forte d'abord. */
        val tendancesMoment: List<TendanceMoment>? = null,
        /** Jours de données déjà là, pour les nouveaux utilisateurs. */
        val demarrage: fr.perso.sante.data.Demarrage? = null,
    ) : Etat, java.io.Serializable
}

class SanteViewModel(app: Application) : AndroidViewModel(app) {

    private val disponible = HealthRepository.isAvailable(app)
    private val repo by lazy { HealthRepository(app) }

    private val _etat = MutableStateFlow<Etat>(Etat.Chargement)
    val etat: StateFlow<Etat> = _etat.asStateFlow()

    private val _ecran = MutableStateFlow(Ecran.JOUR)
    val ecran: StateFlow<Ecran> = _ecran.asStateFlow()

    private val _periode = MutableStateFlow(Periode.MOIS)
    val periode: StateFlow<Periode> = _periode.asStateFlow()

    /** Lecture en arrière-plan accordée (pour le widget). */
    private val _arrierePlan = MutableStateFlow(false)
    val arrierePlan: StateFlow<Boolean> = _arrierePlan.asStateFlow()

    /** Notifications autorisées par Android. */
    private val _notifOk = MutableStateFlow(Alertes.autorisees(app))
    val notifOk: StateFlow<Boolean> = _notifOk.asStateFlow()

    fun majNotifications() { _notifOk.value = Alertes.autorisees(getApplication()) }

    private val _detail = MutableStateFlow<DetailSeance?>(null)
    val detail: StateFlow<DetailSeance?> = _detail.asStateFlow()

    fun aller(e: Ecran) {
        _ecran.value = e
        if (e == Ecran.TENDANCES) {
            chargerTendances()
            chargerActivite()
        }
    }

    /** Retour dans l'appli : on ne relit pas tout si la dernière lecture a moins de 5 minutes. */
    fun auRetour() {
        val e = _etat.value as? Etat.Pret
        if (e != null && Instant.now() < e.majA.plus(5, ChronoUnit.MINUTES)) return
        rafraichir()
    }

    // ---------- Derniers résultats gardés sur le téléphone, affichés tout de suite à l'ouverture ----------

    private val fichierEtat get() = java.io.File(getApplication<Application>().filesDir, "dernier_etat.bin")
    private var sauvegardeEtat: kotlinx.coroutines.Job? = null

    private fun lireEtat(): Etat.Pret? = runCatching {
        java.io.ObjectInputStream(fichierEtat.inputStream().buffered()).use { it.readObject() as Etat.Pret }
    }.getOrNull()

    /** Enregistre l'état 3 s après le dernier changement (les calculs arrivent les uns après les autres). */
    private fun sauverEtat() {
        sauvegardeEtat?.cancel()
        sauvegardeEtat = viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(3000)
            val e = _etat.value as? Etat.Pret ?: return@launch
            runCatching {
                val tmp = java.io.File(fichierEtat.parentFile, "dernier_etat.tmp")
                java.io.ObjectOutputStream(tmp.outputStream().buffered()).use { it.writeObject(e) }
                tmp.renameTo(fichierEtat)
            }
        }
    }

    init {
        viewModelScope.launch { _etat.collect { if (it is Etat.Pret) sauverEtat() } }
    }

    private val _sources = MutableStateFlow<List<SourceInfo>?>(null)
    val sources: StateFlow<List<SourceInfo>?> = _sources.asStateFlow()

    /** Ouvre l'écran Sources et relit tout (Health Connect + écrans de l'appli). */
    fun ouvrirSources() {
        _ecran.value = Ecran.SOURCES
        relireSources()
    }

    fun relireSources() {
        _sources.value = null
        rafraichir()
        viewModelScope.launch {
            runCatching { repo.sources() }.onSuccess { _sources.value = it }
        }
    }

    private val _histo = MutableStateFlow<EtatHisto?>(null)
    val histo: StateFlow<EtatHisto?> = _histo.asStateFlow()

    /** Écran où revenir en quittant l'historique (Jour ou Tendances). */
    var retourHisto = Ecran.JOUR
        private set

    fun ouvrirHisto(m: Mesure, vue: Vue = Vue.SEMAINE, date: LocalDate = LocalDate.now()) {
        retourHisto = if (_ecran.value == Ecran.TENDANCES) Ecran.TENDANCES else Ecran.JOUR
        _histo.value = EtatHisto(m, vue, date)
        _ecran.value = Ecran.HISTO
        chargerHisto()
    }

    fun changerVue(v: Vue) {
        val h = _histo.value ?: return
        _histo.value = h.copy(vue = v, date = if (v == Vue.JOUR) h.date else LocalDate.now(), chargement = true)
        chargerHisto()
    }

    /** Jour précédent / suivant (vue Jour) ou période précédente / suivante (Semaine, Mois). */
    fun decaler(sens: Int) {
        val h = _histo.value ?: return
        val nouvelle = h.date.plusDays(sens * h.vue.jours)
        if (nouvelle > LocalDate.now()) return
        _histo.value = h.copy(date = nouvelle, chargement = true)
        chargerHisto()
    }

    fun voirJour(d: LocalDate) {
        val h = _histo.value ?: return
        _histo.value = h.copy(vue = Vue.JOUR, date = d, chargement = true)
        chargerHisto()
    }

    private fun chargerHisto() {
        val h = _histo.value ?: return
        viewModelScope.launch {
            runCatching {
                if (h.vue == Vue.JOUR) h.copy(jour = repo.detailJour(h.mesure, h.date, Reglages.FC_MAX), chargement = false)
                else h.copy(
                    plage = repo.jourStats(h.mesure, h.date.minusDays(h.vue.jours - 1), h.date, Reglages.FC_MAX),
                    chargement = false,
                )
            }.onSuccess { r ->
                // On ignore un résultat arrivé après un autre choix de l'utilisateur.
                val actuel = _histo.value
                if (actuel != null && actuel.mesure == r.mesure && actuel.vue == r.vue && actuel.date == r.date) _histo.value = r
            }.onFailure {
                _histo.update { it?.copy(chargement = false) }
            }
        }
    }

    fun ouvrirSeance(w: Workout) {
        val nom = nomSport(w.type, w.title)
        val precedente = (_etat.value as? Etat.Pret)?.seances
            ?.filter { it.start < w.start && nomSport(it.type, it.title) == nom }
            ?.maxByOrNull { it.start }
        _detail.value = DetailSeance(w, precedente = precedente)
        _ecran.value = Ecran.SEANCE
        viewModelScope.launch {
            runCatching {
                val fc = repo.hrSamples(w)
                val zones = repo.hrZones(w, Reglages.FC_MAX)
                val recup = runCatching { repo.recuperation(w) }.getOrNull()
                val extras = runCatching { repo.extrasSeance(w) }.getOrNull()
                DetailSeance(w, fc, zones, recup, precedente, extras)
            }.onSuccess { d -> if (_detail.value?.seance == w) _detail.value = d }
        }
    }

    /** Relit la séance ouverte (après avoir accordé l'autorisation facultative). */
    fun rechargerSeance() {
        val d = _detail.value ?: return
        if (_ecran.value != Ecran.SEANCE) return
        viewModelScope.launch {
            runCatching { repo.extrasSeance(d.seance) }.onSuccess { x ->
                if (_detail.value?.seance == d.seance) _detail.update { it?.copy(extras = x) }
            }
        }
    }

    /** Tracé accordé pour cette seule séance. */
    fun recevoirTrace(r: androidx.health.connect.client.records.ExerciseRoute?) {
        if (r == null) return
        val trace = repo.traceDe(r)
        _detail.update { d -> d?.copy(extras = d.extras?.copy(trace = trace, traceAAutoriser = false)) }
    }

    fun choisirPeriode(p: Periode) {
        _periode.value = p
        if (_etat.value !is Etat.Pret) return
        chargerActivite()
        viewModelScope.launch {
            runCatching { repo.trends(p) }.onSuccess { t ->
                _etat.update { (it as? Etat.Pret)?.copy(tendances = t) ?: it }
            }
        }
    }

    fun rafraichir() {
        if (!disponible) { _etat.value = Etat.HealthConnectAbsent; return }
        viewModelScope.launch {
            try {
                if (!repo.hasPermissions()) { _etat.value = Etat.AutorisationRequise; return@launch }
                var avant = _etat.value as? Etat.Pret
                if (avant == null) {
                    // Les résultats de la dernière fois s'affichent tout de suite, puis se mettent à jour.
                    avant = withContext(Dispatchers.IO) { lireEtat() }
                    _etat.value = avant ?: Etat.Chargement
                }
                // Le bilan et les records déjà calculés restent affichés pendant la relecture.
                val pret = charger().copy(
                    bilan = avant?.bilan, records = avant?.records, forme = avant?.forme, annuel = avant?.annuel,
                    vo2 = avant?.vo2, sommeil = avant?.sommeil, signaux = avant?.signaux, calories = avant?.calories,
                    scoresNuit = avant?.scoresNuit, activiteSommeil = avant?.activiteSommeil,
                    agePhysio = avant?.agePhysio, saison = avant?.saison, tendancesMoment = avant?.tendancesMoment,
                    activite = avant?.activite?.takeIf { it.periode == _periode.value },
                    regularite = avant?.regularite?.takeIf { it.periode == _periode.value },
                )
                _etat.value = pret
                chargerBilanEtRecords()
                if (_ecran.value == Ecran.TENDANCES) chargerActivite()
                // Le widget reprend les valeurs qu'on vient de lire.
                runCatching {
                    val j = pret.jour
                    publierWidget(getApplication<Application>(), WidgetDonnees(j.steps, j.restingHr, j.lastNight?.asleep?.toMinutes()))
                }
                _arrierePlan.value = runCatching { repo.arrierePlanAutorise() }.getOrDefault(false)
                majNotifications()
            } catch (e: Exception) {
                _etat.value = Etat.Erreur(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** Date du dernier calcul du bilan et des records (lecture de 12 mois : on ne la refait pas à chaque retour). */
    private var extrasA: Instant? = null

    private fun chargerBilanEtRecords(forcer: Boolean = false) {
        val dernier = extrasA
        if (!forcer && dernier != null && Instant.now() < dernier.plus(30, ChronoUnit.MINUTES)) return
        extrasA = Instant.now()
        // Les calculs tournent en parallèle, hors du fil de l'écran ; ceux de l'écran Jour sont lancés en premier.
        viewModelScope.launch(Dispatchers.Default) {
            launch {
                val auj = LocalDate.now()
                val scores = runCatching { repo.scoresNuits(auj.minusDays(29), auj, Reglages.BESOIN_SOMMEIL_H) }.getOrNull()
                if (scores != null) _etat.update { (it as? Etat.Pret)?.copy(scoresNuit = scores) ?: it }
                val forme = runCatching { repo.forme(Reglages.FC_MAX, scores) }.getOrNull()
                if (forme != null) _etat.update { (it as? Etat.Pret)?.copy(forme = forme) ?: it }
                // Objectifs adaptatifs du jour : d'après tes 4 dernières semaines et ta forme du matin.
                runCatching { repo.objectifsAdaptatifs(forme?.aujourdHui?.score) }.onSuccess { (pas, act) ->
                    // Les réglages sont observés par les écrans : la tuile Pas se met à jour toute seule.
                    Reglages.objectifsDuJour(pas, act)
                    (_etat.value as? Etat.Pret)?.jour?.let { j ->
                        runCatching {
                            publierWidget(getApplication<Application>(), WidgetDonnees(j.steps, j.restingHr, j.lastNight?.asleep?.toMinutes()))
                        }
                    }
                }
            }
            launch {
                runCatching { repo.signauxNuit() }.onSuccess { s ->
                    _etat.update { (it as? Etat.Pret)?.copy(signaux = s) ?: it }
                    Reglages.suiviVigilance(s.vigilance.alerte)
                }
            }
            launch {
                runCatching { repo.suiviSommeil(Reglages.BESOIN_SOMMEIL_H) }.onSuccess { s ->
                    _etat.update { (it as? Etat.Pret)?.copy(sommeil = s) ?: it }
                }
            }
            launch {
                runCatching { repo.records(Reglages.OBJECTIF_PAS_FIXE, Reglages.JOURS_REPOS) }.onSuccess { r ->
                    _etat.update { (it as? Etat.Pret)?.copy(records = r) ?: it }
                }
            }
            launch {
                runCatching { repo.bilanSemaine(Reglages.FC_MAX) }.onSuccess { b ->
                    _etat.update { (it as? Etat.Pret)?.copy(bilan = b) ?: it }
                }
            }
            launch {
                runCatching { repo.calories() }.onSuccess { c ->
                    _etat.update { (it as? Etat.Pret)?.copy(calories = c) ?: it }
                }
            }
            launch {
                runCatching { repo.activiteSommeil(Reglages.BESOIN_SOMMEIL_H) }.onSuccess { a ->
                    _etat.update { (it as? Etat.Pret)?.copy(activiteSommeil = a) ?: it }
                }
            }
        }
        if (_ecran.value == Ecran.TENDANCES || _ecran.value == Ecran.BILAN_ANNEE) chargerTendances(forcer = true)
    }

    /** Date du dernier calcul des extras de Tendances (VO2max, âge physio, saison, tendances du moment, an dernier). */
    private var tendancesA: Instant? = null

    /** Calculs propres à l'écran Tendances : lancés seulement quand on l'ouvre, puis gardés 30 min. */
    private fun chargerTendances(forcer: Boolean = false) {
        if (_etat.value !is Etat.Pret) return
        val dernier = tendancesA
        if (!forcer && dernier != null && Instant.now() < dernier.plus(30, ChronoUnit.MINUTES)) return
        tendancesA = Instant.now()
        viewModelScope.launch(Dispatchers.Default) {
            launch {
                runCatching { repo.comparaisonAnnuelle(Reglages.FC_MAX) }.onSuccess { c ->
                    _etat.update { (it as? Etat.Pret)?.copy(annuel = c) ?: it }
                }
            }
            launch {
                runCatching { repo.saisonRecup() }.onSuccess { s ->
                    _etat.update { (it as? Etat.Pret)?.copy(saison = s) ?: it }
                }
            }
            launch {
                val v = runCatching {
                    repo.vo2max(Reglages.FC_MAX, Reglages.NAISSANCE, Reglages.HOMME, Reglages.TAILLE_CM)
                }.getOrNull()
                if (v != null) _etat.update { (it as? Etat.Pret)?.copy(vo2 = v) ?: it }
                launch {
                    runCatching { repo.tendancesDuMoment(Reglages.INDICATEURS_TENDANCES, v, Reglages.OBJECTIF_POIDS) }.onSuccess { t ->
                        _etat.update { (it as? Etat.Pret)?.copy(tendancesMoment = t) ?: it }
                    }
                }
                val naissance = Reglages.NAISSANCE
                val homme = Reglages.HOMME
                if (v != null && naissance != null && homme != null) {
                    runCatching { repo.agePhysio(v, naissance, homme, Reglages.TAILLE_CM) }.onSuccess { a ->
                        _etat.update { (it as? Etat.Pret)?.copy(agePhysio = a) ?: it }
                    }
                }
            }
        }
    }

    private val _bilanAnnee = MutableStateFlow<BilanAnnee?>(null)
    val bilanAnnee: StateFlow<BilanAnnee?> = _bilanAnnee.asStateFlow()

    fun ouvrirBilanAnnee() {
        _ecran.value = Ecran.BILAN_ANNEE
        chargerTendances()
        val annee = anneeDuBilan()
        if (_bilanAnnee.value?.annee == annee) return
        _bilanAnnee.value = null
        viewModelScope.launch {
            runCatching { repo.bilanAnnee(annee, Reglages.OBJECTIF_PAS_FIXE) }.onSuccess { _bilanAnnee.value = it }
        }
    }

    private val _progression = MutableStateFlow<Progression?>(null)
    val progression: StateFlow<Progression?> = _progression.asStateFlow()

    fun ouvrirProgression() {
        _ecran.value = Ecran.PROGRESSION
        if (_progression.value != null) return
        viewModelScope.launch {
            runCatching { repo.progression(Reglages.FC_MAX) }.onSuccess { _progression.value = it }
        }
    }

    /** Adopte la FC max observée : zones, intensité, forme et VO2max sont recalculés. */
    fun utiliserFcMax(fc: Int) {
        enregistrerReglages(fc, Reglages.OBJECTIF_PAS_FIXE, Reglages.OBJECTIF_ACTIVITE_FIXE, Reglages.OBJECTIF_MINUTES_INTENSIVES, Reglages.NOM_CARDIO_SAISI)
    }

    /** Période et date du dernier calcul des tendances d'activité (lecture lourde en vue Année). */
    private var activiteCle: Pair<Periode, Instant>? = null
    private var activiteJob: kotlinx.coroutines.Job? = null

    private fun chargerActivite(forcer: Boolean = false) {
        val p = _periode.value
        val cle = activiteCle
        val deja = (_etat.value as? Etat.Pret)?.activite?.periode == p
        if (!forcer && deja && cle != null && cle.first == p && Instant.now() < cle.second.plus(30, ChronoUnit.MINUTES)) return
        activiteCle = p to Instant.now()
        if (!deja) _etat.update { (it as? Etat.Pret)?.copy(activite = null, regularite = null) ?: it }
        activiteJob?.cancel()
        activiteJob = viewModelScope.launch {
            runCatching { repo.tendancesActivite(p, Reglages.FC_MAX, Reglages.OBJECTIF_PAS_FIXE) }.onSuccess { a ->
                if (_periode.value == a.periode) _etat.update { (it as? Etat.Pret)?.copy(activite = a) ?: it }
            }
            runCatching { repo.regularite(p) }.onSuccess { r ->
                if (_periode.value == r.periode) _etat.update { (it as? Etat.Pret)?.copy(regularite = r) ?: it }
            }
        }
    }

    /** Après une pesée saisie ou supprimée : tout ce qui dépend du poids est recalculé. */
    fun peseeModifiee() {
        extrasA = null
        tendancesA = null
        rafraichir()
    }

    /** Enregistre les réglages et relit ce qui en dépend (zones, minutes intensives, séries). */
    fun enregistrerReglages(fcMax: Int, objectifPas: Int, objectifActivite: Int, objectifIntensif: Int, nomCardio: String) {
        Reglages.enregistrer(fcMax, objectifPas, objectifActivite, objectifIntensif, nomCardio)
        extrasA = null
        tendancesA = null
        activiteCle = null
        _progression.value = null
        _bilanAnnee.value = null
        if (_ecran.value == Ecran.PROGRESSION) ouvrirProgression()
        rafraichir()
    }

    private suspend fun charger(): Etat.Pret = coroutineScope {
        val jour = async { repo.daySummary(Reglages.FC_MAX) }
        val tendances = async { repo.trends(_periode.value) }
        val semaines = async { repo.weeklyActivity() }
        val sommeilFc = async { repo.sleepVsRestingHr() }
        val nuits = async { repo.nuitsDetaillees() }
        val seances = async { repo.workouts(Instant.now().minus(90, ChronoUnit.DAYS)) }
        val compo = async { repo.latestComposition() }
        val demarrage = async { runCatching { repo.demarrage() }.getOrNull() }
        val liste = seances.await()
        val zones = liste.firstOrNull()?.let { repo.hrZones(it, Reglages.FC_MAX) }
        Etat.Pret(
            jour = jour.await(),
            tendances = tendances.await(),
            semaines = semaines.await(),
            sommeilFc = sommeilFc.await(),
            nuits = nuits.await(),
            semaineWeekend = runCatching { repo.semaineWeekend(nuits.await()) }.getOrNull(),
            seances = liste,
            zonesDerniere = zones,
            composition = compo.await(),
            majA = Instant.now(),
            demarrage = demarrage.await(),
        )
    }
}
