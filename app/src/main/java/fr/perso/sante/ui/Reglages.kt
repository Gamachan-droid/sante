package fr.perso.sante.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

/**
 * Réglages personnels, modifiables dans l'écran Réglages.
 * Enregistrés sur le téléphone uniquement. Les écrans se mettent à jour dès qu'une valeur change.
 */
object Reglages {
    const val DEFAUT_FC_MAX = 185
    const val DEFAUT_OBJECTIF_PAS = 10_000
    const val DEFAUT_OBJECTIF_ACTIVITE_MIN = 60
    const val DEFAUT_OBJECTIF_MINUTES_INTENSIVES = 150
    const val DEFAUT_NOM_CARDIO = ""
    /** Nom affiché tant que l'utilisateur n'a pas nommé son sport. */
    const val NOM_CARDIO_GENERIQUE = "Cardio"

    /** Objectif de distance quotidienne (km), pour l'historique. */
    const val OBJECTIF_DISTANCE_KM = 5.0
    /** Cadence minimale (pas par minute) pour compter une minute comme active. */
    const val CADENCE_ACTIVE = 30

    private var prefs: SharedPreferences? = null

    private val fcMax = mutableIntStateOf(DEFAUT_FC_MAX)
    private val objectifPas = mutableIntStateOf(DEFAUT_OBJECTIF_PAS)
    private val objectifActivite = mutableIntStateOf(DEFAUT_OBJECTIF_ACTIVITE_MIN)
    private val objectifIntensif = mutableIntStateOf(DEFAUT_OBJECTIF_MINUTES_INTENSIVES)
    private val nomCardio = mutableStateOf(DEFAUT_NOM_CARDIO)
    private val notifFc = mutableStateOf(true)
    private val notifBilan = mutableStateOf(true)
    private val bilanDimanche = mutableStateOf(false)
    private val notifPas = mutableStateOf(false)
    private val heurePas = mutableStateOf(19)
    private val notifCouve = mutableStateOf(true)
    private val poidsActif = mutableStateOf(false)
    private val poidsCible = mutableStateOf(0.0)
    private val besoinSommeil = mutableStateOf(7.5)
    private val naissance = mutableIntStateOf(0)
    private val sexe = mutableStateOf("")
    private val tailleCm = mutableIntStateOf(0)
    private val pasAdaptatif = mutableStateOf(false)
    private val activiteAdaptatif = mutableStateOf(false)
    private val pasDuJour = mutableIntStateOf(0)
    private val activiteDuJour = mutableIntStateOf(0)
    private val dateDuJour = mutableStateOf("")
    private val repos = mutableStateOf(false)
    private val accueilVu = mutableStateOf(false)
    private val apprentissageMasque = mutableStateOf(false)
    private val derniereSauvegarde = mutableStateOf("")
    private val notifTendances = mutableStateOf(true)
    private val indicateurs = mutableStateOf<Set<String>>(fr.perso.sante.data.Indicateur.entries.map { it.cle }.toSet())
    private val joursRepos = mutableStateOf<Set<String>>(emptySet())

    /** FC max utilisée pour les zones cardiaques (bpm). */
    val FC_MAX: Int get() = fcMax.intValue
    private fun aujourdHui() = java.time.LocalDate.now().toString()

    /** Objectif de pas du jour : l'objectif adaptatif s'il est choisi et calculé aujourd'hui, sinon l'objectif fixe. */
    val OBJECTIF_PAS: Int get() =
        if (pasAdaptatif.value && pasDuJour.intValue > 0 && dateDuJour.value == aujourdHui()) pasDuJour.intValue else objectifPas.intValue
    /** Objectif d'activité du jour (min), adaptatif ou fixe. */
    val OBJECTIF_ACTIVITE_MIN: Int get() =
        if (activiteAdaptatif.value && activiteDuJour.intValue > 0 && dateDuJour.value == aujourdHui()) activiteDuJour.intValue
        else objectifActivite.intValue
    /** Objectifs fixes, tels que réglés dans l'écran Réglages. */
    val OBJECTIF_PAS_FIXE: Int get() = objectifPas.intValue
    val OBJECTIF_ACTIVITE_FIXE: Int get() = objectifActivite.intValue
    val PAS_ADAPTATIF: Boolean get() = pasAdaptatif.value
    val ACTIVITE_ADAPTATIF: Boolean get() = activiteAdaptatif.value

    fun modesAdaptatifs(pas: Boolean, activite: Boolean) {
        pasAdaptatif.value = pas; activiteAdaptatif.value = activite
        prefs?.edit()?.putBoolean("pas_adaptatif", pas)?.putBoolean("activite_adaptatif", activite)?.apply()
    }

    /** Objectifs adaptatifs calculés pour aujourd'hui. */
    fun objectifsDuJour(pas: Int?, activite: Int?) {
        pasDuJour.intValue = pas ?: 0
        activiteDuJour.intValue = activite ?: 0
        dateDuJour.value = aujourdHui()
        prefs?.edit()?.putInt("pas_du_jour", pas ?: 0)?.putInt("activite_du_jour", activite ?: 0)
            ?.putString("date_du_jour", dateDuJour.value)?.apply()
    }

    /** Notification des tendances du moment, le lundi à 10 h. */
    val NOTIF_TENDANCES: Boolean get() = notifTendances.value
    /** Indicateurs suivis par les tendances du moment (tuile et notification). */
    val INDICATEURS_TENDANCES: Set<fr.perso.sante.data.Indicateur> get() =
        fr.perso.sante.data.Indicateur.entries.filter { it.cle in indicateurs.value }.toSet()

    fun tendances(actif: Boolean, choisis: Set<fr.perso.sante.data.Indicateur>) {
        notifTendances.value = actif
        indicateurs.value = choisis.map { it.cle }.toSet()
        prefs?.edit()?.putBoolean("notif_tendances", actif)?.putStringSet("indicateurs", indicateurs.value)?.apply()
    }

    /** Dernière tendance notifiée pour un indicateur : « 2026-12-14|+ » (date et sens). */
    fun derniereTendance(cle: String): String? = prefs?.getString("tendance_$cle", null)

    fun noterTendance(cle: String, valeur: String) {
        prefs?.edit()?.putString("tendance_$cle", valeur)?.apply()
    }

    /** Date de la dernière sauvegarde exportée, null si jamais. */
    val DERNIERE_SAUVEGARDE: java.time.LocalDate? get() =
        runCatching { java.time.LocalDate.parse(derniereSauvegarde.value) }.getOrNull()

    fun sauvegardeFaite() {
        derniereSauvegarde.value = aujourdHui()
        prefs?.edit()?.putString("derniere_sauvegarde", derniereSauvegarde.value)?.apply()
    }

    /** Accueil du premier lancement déjà vu. */
    val ACCUEIL_VU: Boolean get() = accueilVu.value

    /** Carte « L'appli apprend à te connaître » masquée par l'utilisateur. */
    val APPRENTISSAGE_MASQUE: Boolean get() = apprentissageMasque.value

    /** Langue de l'appli : auto, fr ou en. */
    fun langue(code: String) {
        Langue.appliquer(code)
        prefs?.edit()?.putString("langue", Langue.CHOIX)?.apply()
    }

    fun masquerApprentissage() {
        apprentissageMasque.value = true
        prefs?.edit()?.putBoolean("apprentissage_masque", true)?.apply()
    }

    fun accueilVu(vu: Boolean) {
        accueilVu.value = vu
        prefs?.edit()?.putBoolean("accueil_vu", vu)?.apply()
    }

    /** Mode repos / malade : objectifs en pause, rappel de pas coupé, effort conseillé « repos ». */
    val REPOS: Boolean get() = repos.value
    /** Jours passés en mode repos (ils ne cassent pas les séries). */
    val JOURS_REPOS: Set<java.time.LocalDate> get() =
        joursRepos.value.mapNotNull { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }.toSet()

    fun repos(actif: Boolean) {
        repos.value = actif
        if (actif) noterJourRepos()
        val e = prefs?.edit()?.putBoolean("repos", actif)
        // On repart de zéro pour la sortie automatique : il faudra 2 matins normaux à partir de demain.
        if (actif) e?.putString("vigilance_date", aujourdHui())?.putInt("vigilance_normale", 0)
        e?.apply()
    }

    /** Ajoute aujourd'hui aux jours de repos si le mode est actif. */
    fun noterJourRepos() {
        if (!repos.value) return
        val j = aujourdHui()
        if (j in joursRepos.value) return
        joursRepos.value = joursRepos.value + j
        prefs?.edit()?.putStringSet("jours_repos", joursRepos.value)?.apply()
    }

    /**
     * Sortie automatique du mode repos : après 2 matins de suite où les signaux de la nuit sont redevenus normaux.
     * [alerte] : au moins 2 signaux inhabituels ce matin.
     */
    fun suiviVigilance(alerte: Boolean) {
        val p = prefs ?: return
        val j = aujourdHui()
        if (p.getString("vigilance_date", null) == j) return
        val hier = java.time.LocalDate.now().minusDays(1).toString()
        val avant = if (p.getString("vigilance_date", null) == hier) p.getInt("vigilance_normale", 0) else 0
        val suite = if (alerte) 0 else avant + 1
        p.edit().putString("vigilance_date", j).putInt("vigilance_normale", suite).apply()
        if (repos.value && suite >= 2) repos(false)
    }

    /** Objectif hebdomadaire de minutes intensives (recommandation OMS : 150). */
    val OBJECTIF_MINUTES_INTENSIVES: Int get() = objectifIntensif.intValue
    /** Nom donné aux séances sans type précis (enregistrées en « cardio » sur la montre). */
    val NOM_CARDIO: String get() = nomCardio.value.ifBlank { NOM_CARDIO_GENERIQUE }
    /** Valeur saisie telle quelle (vide si jamais renseignée). */
    val NOM_CARDIO_SAISI: String get() = nomCardio.value

    /** Alerte si la FC au repos dépasse la moyenne de 7 bpm trois jours de suite. */
    val NOTIF_FC: Boolean get() = notifFc.value
    /** Bilan de la semaine le lundi à 9 h (ou le dimanche à 20 h, voir [BILAN_DIMANCHE]). */
    val NOTIF_BILAN: Boolean get() = notifBilan.value
    /** true : bilan le dimanche à 20 h sur la semaine en cours ; false : le lundi à 9 h sur la semaine passée. */
    val BILAN_DIMANCHE: Boolean get() = bilanDimanche.value
    /** Rappel à [HEURE_PAS] s'il manque plus de 30 % de l'objectif de pas. */
    val NOTIF_PAS: Boolean get() = notifPas.value
    /** Heure du rappel de pas : 17, 18, 19 (défaut) ou 20 h. */
    val HEURE_PAS: Int get() = heurePas.value
    /** Alerte le matin si au moins 2 signaux de la nuit sont inhabituels (FC repos, VFC, respiration, SpO2). */
    val NOTIF_COUVE: Boolean get() = notifCouve.value
    /** Objectif de poids (kg), null s'il n'est pas activé. */
    val OBJECTIF_POIDS: Double? get() = poidsCible.value.takeIf { poidsActif.value && it > 0 }
    val POIDS_ACTIF: Boolean get() = poidsActif.value
    val POIDS_CIBLE: Double get() = poidsCible.value

    /** Besoin de sommeil par nuit (heures), pour la dette de sommeil. */
    val BESOIN_SOMMEIL_H: Double get() = besoinSommeil.value

    /** Profil pour la VO2max (formule de Jackson). null tant qu'il n'est pas renseigné. */
    val NAISSANCE: Int? get() = naissance.intValue.takeIf { it > 0 }
    /** true homme, false femme, null non renseigné. */
    val HOMME: Boolean? get() = when (sexe.value) { "H" -> true; "F" -> false; else -> null }
    val SEXE: String get() = sexe.value
    val TAILLE_CM: Int? get() = tailleCm.intValue.takeIf { it > 0 }

    fun profil(annee: Int?, sexe: String, taille: Int?) {
        naissance.intValue = annee ?: 0
        this.sexe.value = sexe
        tailleCm.intValue = taille ?: 0
        prefs?.edit()?.putInt("naissance", annee ?: 0)?.putString("sexe", sexe)?.putInt("taille_cm", taille ?: 0)?.apply()
    }

    fun besoinSommeil(h: Double) {
        besoinSommeil.value = h
        prefs?.edit()?.putFloat("besoin_sommeil", h.toFloat())?.apply()
    }

    const val SEUIL_ALERTE_FC = 7.0
    const val JOURS_ALERTE_FC = 3

    /** À appeler au démarrage de l'appli et du widget. */
    fun charger(context: Context) {
        val p = prefs ?: context.applicationContext
            .getSharedPreferences("reglages", Context.MODE_PRIVATE).also { prefs = it }
        fcMax.intValue = p.getInt("fc_max", DEFAUT_FC_MAX)
        objectifPas.intValue = p.getInt("objectif_pas", DEFAUT_OBJECTIF_PAS)
        objectifActivite.intValue = p.getInt("objectif_activite", DEFAUT_OBJECTIF_ACTIVITE_MIN)
        objectifIntensif.intValue = p.getInt("objectif_intensif", DEFAUT_OBJECTIF_MINUTES_INTENSIVES)
        nomCardio.value = p.getString("nom_cardio", null)?.trim() ?: DEFAUT_NOM_CARDIO
        notifFc.value = p.getBoolean("notif_fc", true)
        notifBilan.value = p.getBoolean("notif_bilan", true)
        bilanDimanche.value = p.getBoolean("bilan_dimanche", false)
        notifPas.value = p.getBoolean("notif_pas", false)
        heurePas.value = p.getInt("heure_pas", 19).coerceIn(17, 20)
        notifCouve.value = p.getBoolean("notif_couve", true)
        poidsActif.value = p.getBoolean("poids_actif", false)
        poidsCible.value = p.getFloat("poids_cible", 0f).toDouble()
        besoinSommeil.value = p.getFloat("besoin_sommeil", 7.5f).toDouble()
        naissance.intValue = p.getInt("naissance", 0)
        sexe.value = p.getString("sexe", "") ?: ""
        tailleCm.intValue = p.getInt("taille_cm", 0)
        pasAdaptatif.value = p.getBoolean("pas_adaptatif", false)
        activiteAdaptatif.value = p.getBoolean("activite_adaptatif", false)
        pasDuJour.intValue = p.getInt("pas_du_jour", 0)
        activiteDuJour.intValue = p.getInt("activite_du_jour", 0)
        dateDuJour.value = p.getString("date_du_jour", "") ?: ""
        repos.value = p.getBoolean("repos", false)
        accueilVu.value = p.getBoolean("accueil_vu", false)
        apprentissageMasque.value = p.getBoolean("apprentissage_masque", false)
        Langue.appliquer(p.getString("langue", Langue.AUTO) ?: Langue.AUTO)
        derniereSauvegarde.value = p.getString("derniere_sauvegarde", "") ?: ""
        notifTendances.value = p.getBoolean("notif_tendances", true)
        indicateurs.value = p.getStringSet("indicateurs", null)?.toSet()
            ?: fr.perso.sante.data.Indicateur.entries.map { it.cle }.toSet()
        joursRepos.value = p.getStringSet("jours_repos", emptySet())?.toSet() ?: emptySet()
        noterJourRepos()
    }

    /** Interrupteurs : enregistrés tout de suite. */
    fun notifications(fc: Boolean, bilan: Boolean, pas: Boolean, couve: Boolean) {
        notifFc.value = fc; notifBilan.value = bilan; notifPas.value = pas; notifCouve.value = couve
        prefs?.edit()?.putBoolean("notif_fc", fc)?.putBoolean("notif_bilan", bilan)?.putBoolean("notif_pas", pas)
            ?.putBoolean("notif_couve", couve)?.apply()
    }

    fun heurePas(h: Int) {
        heurePas.value = h.coerceIn(17, 20)
        prefs?.edit()?.putInt("heure_pas", heurePas.value)?.apply()
    }

    fun bilanDimanche(dimanche: Boolean) {
        bilanDimanche.value = dimanche
        prefs?.edit()?.putBoolean("bilan_dimanche", dimanche)?.apply()
    }

    fun objectifPoids(actif: Boolean, cible: Double) {
        poidsActif.value = actif; poidsCible.value = cible
        prefs?.edit()?.putBoolean("poids_actif", actif)?.putFloat("poids_cible", cible.toFloat())?.apply()
    }

    /** Petite mémoire des notifications déjà envoyées (une par jour ou par semaine). */
    fun dejaEnvoye(cle: String, periode: String): Boolean = prefs?.getString("envoi_$cle", null) == periode

    fun marquerEnvoye(cle: String, periode: String) {
        prefs?.edit()?.putString("envoi_$cle", periode)?.apply()
    }

    fun enregistrer(fcMax: Int, objectifPas: Int, objectifActivite: Int, objectifIntensif: Int, nomCardio: String) {
        this.fcMax.intValue = fcMax
        this.objectifPas.intValue = objectifPas
        this.objectifActivite.intValue = objectifActivite
        this.objectifIntensif.intValue = objectifIntensif
        this.nomCardio.value = nomCardio.trim()
        prefs?.edit()
            ?.putInt("fc_max", fcMax)
            ?.putInt("objectif_pas", objectifPas)
            ?.putInt("objectif_activite", objectifActivite)
            ?.putInt("objectif_intensif", objectifIntensif)
            ?.putString("nom_cardio", this.nomCardio.value)
            ?.apply()
    }
}
