package fr.perso.sante

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.abonnement.Abonnement
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.fondAcier
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.theme.SanteTheme
import fr.perso.sante.ui.tx

/**
 * Politique de confidentialité. Android l'ouvre depuis les réglages Health Connect
 * (« Pourquoi ces autorisations ? »), et l'appli depuis ses Réglages.
 * Garder ce texte identique à docs/confidentialite.md (la version publiée sur le web).
 */
class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SanteTheme {
                Column(
                    Modifier.fillMaxSize().fondAcier().verticalScroll(rememberScrollState())
                        .statusBarsPadding().navigationBarsPadding().padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EnTete(tx("CONFIDENTIALITÉ", "PRIVACY"), tx("Tes données restent ici", "Your data stays here"))
                    Paragraphe(
                        tx("Santé n'a pas la permission d'accéder à Internet : elle ne peut rien envoyer, à personne. ", "Santé has no permission to access the Internet: it can't send anything to anyone. ") +
                            tx("Aucun compte, aucune publicité, aucun outil de statistiques. ", "No account, no ads, no analytics. ") +
                            tx("Le développeur ne reçoit, ne voit et ne stocke aucune de tes données.", "The developer receives, sees and stores none of your data."),
                    )
                    Titre(tx("Ce que l'appli lit", "What the app reads"))
                    Paragraphe(
                        tx("Avec ton accord, Santé lit dans Health Connect : poids, masse grasse, masse maigre, ", "With your consent, Santé reads from Health Connect: weight, body fat, lean mass, ") +
                            tx("masse osseuse, eau corporelle, métabolisme de base, fréquence cardiaque (dont au repos), ", "bone mass, body water, basal metabolic rate, heart rate (including resting), ") +
                            tx("variabilité cardiaque, saturation en oxygène, fréquence respiratoire, sommeil, pas, ", "heart rate variability, oxygen saturation, respiratory rate, sleep, steps, ") +
                            tx("distance, calories et séances (avec, si tu l'autorises, vitesse, dénivelé, puissance, cadence et tracé GPS), y compris l'historique et, si tu l'autorises, ", "distance, calories and workouts (with, if you allow it, speed, elevation, power, cadence and GPS route), including past data and, if you allow it, ") +
                            tx("en arrière-plan pour le widget.", "in the background for the widget."),
                    )
                    Paragraphe(
                        tx("Ces données servent uniquement à les afficher, à calculer des tendances et des repères, ", "This data is used only to display it, to calculate trends and benchmarks, ") +
                            tx("et à envoyer les notifications que tu as activées. Santé n'écrit rien dans Health Connect. ", "and to send the notifications you turned on. Santé writes nothing to Health Connect. ") +
                            tx("Tu peux retirer ces autorisations à tout moment dans Paramètres > Health Connect.", "You can withdraw these permissions at any time in Settings > Health Connect."),
                    )
                    Titre(tx("Ce que l'appli garde", "What the app keeps"))
                    Paragraphe(
                        tx("Tes réglages, ton journal, les pesées saisies à la main et les fichiers que tu importes ", "Your settings, journal, manual weigh-ins and the files you import ") +
                            tx("restent dans l'espace privé de l'appli. La sauvegarde automatique d'Android est désactivée. ", "stay in the app's private storage. Android's automatic backup is turned off. ") +
                            tx("La fonction Sauvegarde crée un fichier là où tu le choisis. ", "The Backup feature creates a file wherever you choose. ") +
                            tx("Désinstaller l'appli efface tout.", "Uninstalling the app erases everything."),
                    )
                    if (!Abonnement.VERSION_LIBRE) {
                        Titre(tx("Abonnement", "Subscription"))
                        Paragraphe(
                            tx("Le paiement est entièrement géré par Google Play. Santé reçoit seulement l'information ", "Payment is handled entirely by Google Play. Santé only receives ") +
                                tx("« abonnement actif ou non ». Aucune donnée de santé n'est transmise à Google.", "\"subscription active or not\". No health data is sent to Google."),
                        )
                    }
                    Titre("Health Connect")
                    Paragraphe(
                        tx("L'utilisation des informations reçues de Health Connect respecte la politique ", "The use of information received from Health Connect adheres to the Health Connect ") +
                            tx("d'utilisation des autorisations Health Connect, y compris les exigences d'utilisation limitée.", "Permissions policy, including the Limited Use requirements."),
                    )
                    Titre(tx("Un repère, pas un diagnostic", "A guide, not a diagnosis"))
                    Paragraphe(
                        tx("Santé est une application de bien-être. Elle ne pose pas de diagnostic et ne remplace pas ", "Santé is a wellness app. It doesn't diagnose and doesn't replace ") +
                            tx("l'avis d'un professionnel de santé.", "the advice of a health professional."),
                    )
                    Titre("Contact")
                    Paragraphe("gamachandev@proton.me")
                }
            }
        }
    }
}

@Composable
private fun Titre(texte: String) {
    Text(
        texte,
        modifier = Modifier.padding(top = 8.dp),
        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
    )
}

@Composable
private fun Paragraphe(texte: String) {
    Text(texte, style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = Acier.TexteDoux))
}
