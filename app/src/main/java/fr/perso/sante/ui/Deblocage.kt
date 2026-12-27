package fr.perso.sante.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.perso.sante.BuildConfig
import fr.perso.sante.abonnement.Abonnement
import fr.perso.sante.abonnement.Statut
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.theme.Acier

/** Affiche [contenu] si la version complète est active, sinon l'écran qui la présente. */
@Composable
fun VersionComplete(nom: String, contenu: @Composable () -> Unit) {
    val statut by Abonnement.statut.collectAsStateWithLifecycle()
    when (statut) {
        Statut.ACTIF -> contenu()
        Statut.INCONNU -> Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Acier.Glace)
        }
        Statut.INACTIF -> EcranDeblocage(nom)
    }
}

@Composable
private fun EcranDeblocage(nom: String) {
    val activite = LocalActivity.current
    val offre by Abonnement.offre.collectAsStateWithLifecycle()
    val message by Abonnement.message.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EnTete(tx("VERSION COMPLÈTE", "FULL VERSION"), nom)
        Carte(accent = Acier.Vert, padding = 16.dp) {
            TitreTuile(Picto.TENDANCES, tx("Ce que tu débloques", "What you unlock"), Acier.Vert)
            Ligne(Picto.TENDANCES, tx("Tendances", "Trends"), tx("Poids, sommeil, FC au repos, VO2max et âge physio sur la semaine, le mois et l'année", "Weight, sleep, resting HR, VO2max and fitness age over the week, month and year"))
            Ligne(Picto.CROISEES, tx("Croisées", "Links"), tx("Ce qui va ensemble : poids et pas, sommeil et FC au repos, semaine et week-end", "What goes together: weight and steps, sleep and resting HR, weekdays and weekends"))
            Petit(
                tx("L'écran Jour, les séances et le widget restent gratuits.", "The Today screen, workouts and the widget stay free."),
                taille = 12, modifier = Modifier.padding(top = 10.dp),
            )
        }
        val o = offre
        Button(
            onClick = { activite?.let(Abonnement::acheter) },
            colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(
                when {
                    o?.essaiJours != null -> tx("Essayer ${o.essaiJours} jours gratuitement", "Try ${o.essaiJours} days for free")
                    o != null -> tx("S'abonner pour ${o.prix} par mois", "Subscribe for ${o.prix} a month")
                    else -> tx("S'abonner", "Subscribe")
                },
                fontSize = 15.sp,
            )
        }
        Petit(
            when {
                o?.essaiJours != null -> tx("Puis ${o.prix} par mois. Résiliable à tout moment dans le Play Store, sans frais.", "Then ${o.prix} a month. Cancel anytime in the Play Store, at no cost.")
                o != null -> tx("Résiliable à tout moment dans le Play Store, sans frais.", "Cancel anytime in the Play Store, at no cost.")
                else -> tx("Recherche de l'offre dans le Play Store…", "Looking up the offer in the Play Store…")
            },
            taille = 12,
        )
        message?.let { Petit(it, Acier.Orange, taille = 12) }
        Petit(
            tx("Le paiement passe uniquement par Google Play. Tes données de santé ne quittent jamais le téléphone.", "Payment goes through Google Play only. Your health data never leaves the phone."),
            taille = 11,
        )
        Text(
            tx("Déjà abonné ? Restaurer mon abonnement", "Already subscribed? Restore my subscription"),
            modifier = Modifier.clickable { Abonnement.verifier() }.padding(vertical = 8.dp),
            style = TextStyle(fontSize = 13.sp, color = Acier.GlaceDouce),
        )
    }
}

@Composable
private fun Ligne(picto: Picto, titre: String, detail: String) {
    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Top) {
        Icone(picto, Acier.GlaceDouce, 18.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(titre, style = TextStyle(fontSize = 15.sp, color = Acier.Texte))
            Petit(detail, taille = 12)
        }
    }
}

/** Carte des Réglages : l'abonnement (version Play) ou le don (version F-Droid). */
@Composable
fun CarteSoutien() {
    val context = LocalContext.current
    val activite = LocalActivity.current
    val statut by Abonnement.statut.collectAsStateWithLifecycle()
    val message by Abonnement.message.collectAsStateWithLifecycle()
    val bouton = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte)

    if (Abonnement.VERSION_LIBRE) {
        val dons = listOf(
            Triple("Lightning", BuildConfig.DON_LIGHTNING, "lightning:"),
            Triple("Monero", BuildConfig.DON_MONERO, "monero:"),
        ).filter { it.second.isNotBlank() }
        if (dons.isEmpty()) return
        var copie by remember { mutableStateOf<String?>(null) }
        Carte(accent = Acier.Coeur, padding = 14.dp) {
            TitreTuile(Picto.COEUR, tx("Soutenir le projet", "Support the project"), Acier.Coeur)
            Petit(
                tx("Cette appli est libre et gratuite (licence GPLv3). Si elle t'est utile, un don aide à la faire vivre.", "This app is free and open source (GPLv3 licence). If you find it useful, a donation helps keep it alive."),
                taille = 12, modifier = Modifier.padding(top = 6.dp),
            )
            dons.forEach { (nom, adresse, schema) ->
                Text(nom, style = TextStyle(fontSize = 15.sp, color = Acier.Texte), modifier = Modifier.padding(top = 12.dp))
                Petit(adresse, Acier.TexteDoux, taille = 11)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val presse = context.getSystemService(ClipboardManager::class.java)
                            presse?.setPrimaryClip(ClipData.newPlainText(nom, adresse))
                            copie = nom
                        },
                        colors = bouton,
                        modifier = Modifier.weight(1f).height(44.dp),
                    ) { Text(if (copie == nom) tx("Copiée ✓", "Copied ✓") else tx("Copier", "Copy"), fontSize = 13.sp) }
                    Button(
                        onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(schema + adresse)))
                            } catch (_: ActivityNotFoundException) {
                                copie = null
                                Toast.makeText(context, tx("Aucun portefeuille $nom trouvé : copie l'adresse.", "No $nom wallet found: copy the address."), Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = bouton,
                        modifier = Modifier.weight(1f).height(44.dp),
                    ) { Text(tx("Portefeuille", "Wallet"), fontSize = 13.sp) }
                }
            }
        }
        return
    }

    Carte(accent = Acier.Vert, padding = 14.dp) {
        TitreTuile(Picto.TROPHEE, tx("Version complète", "Full version"), Acier.Vert)
        Petit(
            when (statut) {
                Statut.ACTIF -> tx("Abonnement actif ✓ Tendances et Croisées sont débloquées.", "Subscription active ✓ Trends and Links are unlocked.")
                Statut.INCONNU -> tx("Vérification auprès du Play Store…", "Checking with the Play Store…")
                Statut.INACTIF -> tx("Tendances et Croisées sont réservées à la version complète.", "Trends and Links are part of the full version.")
            },
            if (statut == Statut.ACTIF) Acier.Vert else Acier.Secondaire,
            Modifier.padding(top = 6.dp), taille = 12,
        )
        message?.let { Petit(it, Acier.Orange, Modifier.padding(top = 4.dp), taille = 12) }
        Button(
            onClick = {
                if (statut == Statut.ACTIF) Abonnement.gerer(context) else activite?.let(Abonnement::acheter)
            },
            colors = bouton,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(44.dp),
        ) { Text(if (statut == Statut.ACTIF) tx("Gérer dans le Play Store", "Manage in the Play Store") else tx("Voir l'offre", "See the offer"), fontSize = 13.sp) }
        if (statut != Statut.ACTIF) Text(
            tx("Restaurer mon abonnement", "Restore my subscription"),
            modifier = Modifier.clickable { Abonnement.verifier() }.padding(top = 10.dp),
            style = TextStyle(fontSize = 13.sp, color = Acier.GlaceDouce),
        )
    }
}
