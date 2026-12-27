package fr.perso.sante.widget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import fr.perso.sante.MainActivity
import fr.perso.sante.R
import fr.perso.sante.data.HealthRepository
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.tx
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.IsoFields
import kotlin.math.abs

/** Notifications locales, vérifiées toutes les 30 minutes par le WidgetWorker. Rien ne sort du téléphone. */
object Alertes {
    private const val CANAL = "sante_alertes"

    fun autorisees(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    suspend fun verifier(context: Context, repo: HealthRepository) {
        if (!autorisees(context)) return
        val maintenant = LocalTime.now()
        val auj = LocalDate.now()
        val jour = auj.toString()

        // FC au repos anormalement haute plusieurs jours de suite : le matin, une fois par jour.
        if (Reglages.NOTIF_FC && maintenant.hour >= 8 && !Reglages.dejaEnvoye("fc", jour)) {
            repo.alerteFcRepos(Reglages.SEUIL_ALERTE_FC, Reglages.JOURS_ALERTE_FC)?.let { (valeurs, ref) ->
                envoyer(
                    context, 1, tx("FC au repos élevée", "High resting HR"),
                    tx("${Reglages.JOURS_ALERTE_FC} jours au-dessus de ta moyenne (${ref.fr(0)} bpm) : ", "${Reglages.JOURS_ALERTE_FC} days above your average (${ref.fr(0)} bpm): ") +
                        valeurs.joinToString(", ") { "${it.toInt()}" } + tx(" bpm. Fatigue ou début de maladie ? Lève le pied.", " bpm. Tiredness or something coming on? Ease off."),
                )
                Reglages.marquerEnvoye("fc", jour)
            }
        }

        // Signaux de la nuit inhabituels : le matin, une fois par jour.
        if (Reglages.NOTIF_COUVE && maintenant.hour >= 8 && !Reglages.dejaEnvoye("couve", jour)) {
            val v = repo.signauxNuit().vigilance
            if (v.alerte) {
                envoyer(
                    context, 4, tx("Tu couves peut-être quelque chose", "You may be coming down with something"),
                    tx("${v.anormaux.size} signaux inhabituels cette nuit : ", "${v.anormaux.size} unusual signals last night: ") +
                        v.anormaux.joinToString(" ; ") { "${it.nom} ${it.detail}" } + tx(". Journée tranquille conseillée.", ". A quiet day is suggested."),
                )
                Reglages.marquerEnvoye("couve", jour)
            } else if (maintenant.hour >= 12) {
                // Rien d'anormal une fois la synchro du matin passée : plus besoin de revérifier aujourd'hui.
                Reglages.marquerEnvoye("couve", jour)
            }
        }

        // Bilan de la semaine : le lundi à partir de 9 h, ou le dimanche à partir de 20 h, une fois par semaine.
        val semaine = "${auj.get(IsoFields.WEEK_BASED_YEAR)}-${auj.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"
        val dimanche = Reglages.BILAN_DIMANCHE
        val momentBilan = if (dimanche) auj.dayOfWeek == DayOfWeek.SUNDAY && maintenant.hour >= 20
        else auj.dayOfWeek == DayOfWeek.MONDAY && maintenant.hour >= 9
        // Repéré par le dimanche qui clôt la semaine : pas deux bilans de la même semaine si le réglage change.
        val finBilan = "fin_" + (if (dimanche) auj else auj.minusDays(1))
        if (Reglages.NOTIF_BILAN && momentBilan && !Reglages.dejaEnvoye("bilan", finBilan)) {
            val b = repo.bilanSemaine(Reglages.FC_MAX, semaineEnCours = dimanche)
            val lignes = listOfNotNull(
                b.sommeilH.actuel?.let { tx("Sommeil ", "Sleep ") + "${(it * 60).toInt() / 60} h ${"%02d".format((it * 60).toInt() % 60)}" },
                b.pas.actuel?.let { tx("${it.toLong().milliers()} pas/j", "${it.toLong().milliers()} steps/d") },
                b.seances.actuel?.let { tx("${it.toInt()} séance(s)", "${it.toInt()} workout(s)") },
                b.intensives.actuel?.let { tx("${it.toInt()} min intensives", "${it.toInt()} intense min") },
            )
            envoyer(context, 2, tx("Ta semaine", "Your week"), lignes.joinToString(" · "))
            Reglages.marquerEnvoye("bilan", finBilan)
        }

        // Tendances du moment : le lundi à partir de 10 h, au plus une par semaine.
        if (Reglages.NOTIF_TENDANCES && auj.dayOfWeek == DayOfWeek.MONDAY && maintenant.hour >= 10 &&
            !Reglages.dejaEnvoye("tendances", semaine)
        ) {
            val vo2 = runCatching {
                repo.vo2max(Reglages.FC_MAX, Reglages.NAISSANCE, Reglages.HOMME, Reglages.TAILLE_CM)
            }.getOrNull()
            val tendances = repo.tendancesDuMoment(Reglages.INDICATEURS_TENDANCES, vo2, Reglages.OBJECTIF_POIDS)
            // Pas deux fois le même indicateur en 4 semaines, sauf s'il change de sens.
            val choisie = tendances.firstOrNull { t ->
                val avant = Reglages.derniereTendance(t.indicateur.cle)?.split("|")
                val date = avant?.getOrNull(0)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val sens = avant?.getOrNull(1)
                date == null || date <= auj.minusWeeks(4) || sens != (if (t.hausse) "+" else "-")
            }
            if (choisie != null) {
                envoyer(context, 5, choisie.titre, choisie.phrase)
                Reglages.noterTendance(choisie.indicateur.cle, "$auj|${if (choisie.hausse) "+" else "-"}")
            }
            Reglages.marquerEnvoye("tendances", semaine)
        }

        // Rappel de pas : à partir de l'heure choisie (19 h par défaut), s'il manque plus de 30 % de l'objectif.
        if (Reglages.NOTIF_PAS && !Reglages.REPOS && maintenant.hour >= Reglages.HEURE_PAS && !Reglages.dejaEnvoye("pas", jour)) {
            val pas = repo.resumeWidget().pas
            if (pas < Reglages.OBJECTIF_PAS * 0.7) {
                val manque = Reglages.OBJECTIF_PAS - pas
                envoyer(context, 3, tx("Encore un peu de marche ?", "A bit more walking?"), tx("Il te manque ${abs(manque).milliers()} pas pour ton objectif du jour.", "You're ${abs(manque).milliers()} steps short of today's goal."))
            }
            Reglages.marquerEnvoye("pas", jour)
        }
    }

    private fun envoyer(context: Context, id: Int, titre: String, texte: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, tx("Alertes santé", "Health alerts"), NotificationManager.IMPORTANCE_DEFAULT))
        val ouvrir = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(titre)
            .setContentText(texte)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texte))
            .setContentIntent(ouvrir)
            .setAutoCancel(true)
            .build()
        if (autorisees(context)) {
            try { NotificationManagerCompat.from(context).notify(id, n) } catch (_: SecurityException) {}
        }
    }
}
