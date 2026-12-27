package fr.perso.sante.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx

/** Ouvre Health Connect (Android 14 et plus), ou à défaut l'ancienne appli Health Connect. */
fun ouvrirHealthConnect(context: Context) {
    val actions = listOf(
        "android.health.connect.action.HEALTH_HOME_SETTINGS",
        "androidx.health.ACTION_HEALTH_CONNECT_SETTINGS",
    )
    for (a in actions) {
        val ok = runCatching {
            context.startActivity(Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (ok) return
    }
}

/**
 * Accueil du premier lancement, en 3 pages : ce que fait l'appli, brancher ses appareils, autoriser la lecture.
 * [autorise] : les autorisations sont déjà accordées (la dernière page propose alors de commencer).
 */
@Composable
fun AccueilScreen(autorise: Boolean, onAutoriser: () -> Unit, onFin: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { i ->
                    Box(
                        Modifier.size(width = if (i == page) 22.dp else 8.dp, height = 8.dp).clip(CircleShape)
                            .background(if (i == page) Acier.Glace else Acier.Piste),
                    )
                }
            }
            if (page < 2) Petit(tx("Passer", "Skip"), Acier.GlaceDouce, Modifier.clickable { page = 2 }.padding(8.dp), taille = 13)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 18.dp)) {
            when (page) {
                0 -> PageBienvenue()
                1 -> PageAppareils { ouvrirHealthConnect(context) }
                else -> PageAutorisations(autorise)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) {
                Petit(tx("‹ Retour", "‹ Back"), Acier.GlaceDouce, Modifier.clickable { page -= 1 }.padding(vertical = 14.dp, horizontal = 4.dp), taille = 14)
                Spacer(Modifier.width(12.dp))
            }
            val texte: String
            val action: () -> Unit
            when {
                page < 2 -> { texte = tx("Suivant", "Next"); action = { page += 1 } }
                autorise -> { texte = tx("Commencer", "Get started"); action = onFin }
                else -> { texte = tx("Autoriser la lecture", "Allow access"); action = onAutoriser }
            }
            Button(
                onClick = action,
                colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text(texte, fontSize = 15.sp) }
        }
    }
}

@Composable
private fun Paragraphe(texte: String, modifier: Modifier = Modifier) {
    Text(texte, modifier, style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = Acier.TexteDoux))
}

@Composable
private fun Atout(picto: Picto, couleur: Color, titre: String, texte: String) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(couleur.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Icone(picto, couleur, 18.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titre, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
            Petit(texte, Acier.Secondaire, Modifier.padding(top = 2.dp), taille = 13)
        }
    }
}

@Composable
private fun PageBienvenue() {
    EnTete(tx("BIENVENUE", "WELCOME"), "Santé")
    Paragraphe(
        tx("Cette appli rassemble au même endroit ce que mesurent ta montre, ta balance et ton téléphone : " +
            "sommeil, cœur, activité, poids, forme du jour.", "This app brings together what your watch, scale and phone measure: sleep, heart, activity, weight, daily readiness."),
        Modifier.padding(top = 14.dp),
    )
    Atout(
        Picto.SYNCHRO, Acier.Glace, tx("Elle lit Health Connect", "It reads Health Connect"),
        tx("Health Connect est le carnet de santé d'Android. Les applis de tes appareils y écrivent, celle-ci y lit.", "Health Connect is Android's health record. Your devices' apps write to it, this one reads from it."),
    )
    Atout(
        Picto.REGLAGES, Acier.Vert, tx("Rien ne sort du téléphone", "Nothing leaves your phone"),
        tx("Elle n'écrit rien dans Health Connect et n'a aucun accès à Internet.", "It writes nothing to Health Connect and has no Internet access."),
    )
    Atout(
        Picto.FORME, Acier.Orange, tx("Les tuiles dépendent de tes appareils", "Tiles depend on your devices"),
        tx("Une tuile reste vide si aucun de tes appareils n'envoie cette donnée. " +
            "Par exemple pas de VFC sans une montre qui la mesure, pas de composition sans balance qui l'envoie.", "A tile stays empty if none of your devices sends that data. For example, no HRV without a watch that measures it, no body composition without a scale that sends it."),
    )
    Atout(
        Picto.COEUR, Acier.Coeur, tx("Un repère, pas un diagnostic", "A guide, not a diagnosis"),
        tx("Les chiffres et les tendances servent à te situer. Ce n'est pas un dispositif médical : " +
            "en cas de doute sur ta santé, parles-en à un médecin.", "Numbers and trends help you see where you stand. This is not a medical device: if you have any doubt about your health, talk to a doctor."),
    )
}

@Composable
private fun PageAppareils(onOuvrir: () -> Unit) {
    EnTete(tx("ÉTAPE 1", "STEP 1"), tx("Brancher tes appareils", "Connect your devices"))
    Paragraphe(
        tx("Dans l'appli de chaque appareil, active l'envoi vers Health Connect. " +
            "Le réglage s'appelle souvent « Health Connect » ou se trouve dans « Applis connectées ».", "In each device's app, turn on syncing to Health Connect. The setting is often called \"Health Connect\" or sits under \"Connected apps\"."),
        Modifier.padding(top = 14.dp),
    )
    Carte(Modifier.padding(top = 14.dp), padding = 14.dp) {
        listOf(
            tx("Montres et bracelets", "Watches and bands") to "Gadgetbridge, Samsung Health, Fitbit, Garmin Connect, Polar, Oura…",
            tx("Balances", "Scales") to "Withings, Renpho, Eufy, Xiaomi…",
            tx("Téléphone seul", "Phone only") to tx("Les pas peuvent venir directement d'Android ou de Google Fit.", "Steps can come straight from Android or Google Fit."),
        ).forEachIndexed { i, (titre, texte) ->
            Column(Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else 12.dp)) {
                Text(titre, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
                Petit(texte, taille = 12, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
    GuideMarques()
    Paragraphe(
        tx("Pour vérifier, ouvre Health Connect : tes appareils doivent apparaître dans les applis autorisées à écrire.", "To check, open Health Connect: your devices should be listed among the apps allowed to write."),
        Modifier.padding(top = 14.dp),
    )
    Text(
        tx("Ouvrir Health Connect ›", "Open Health Connect ›"),
        Modifier.padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Acier.Bord, RoundedCornerShape(14.dp))
            .clickable(onClick = onOuvrir).padding(horizontal = 14.dp, vertical = 10.dp),
        style = TextStyle(fontSize = 14.sp, color = Acier.GlaceDouce),
    )
}

@Composable
private fun PageAutorisations(autorise: Boolean) {
    EnTete(tx("ÉTAPE 2", "STEP 2"), tx("Autoriser la lecture", "Allow access"))
    Paragraphe(
        tx("Health Connect va te demander ce que l'appli peut lire. Pour que toutes les tuiles fonctionnent :", "Health Connect will ask what this app may read. For every tile to work:"),
        Modifier.padding(top = 14.dp),
    )
    Atout(Picto.REPERE, Acier.Vert, tx("Coche tout", "Tick everything"), tx("Une donnée non autorisée laisse sa tuile vide. Tu pourras changer d'avis dans Health Connect.", "Data you don't allow leaves its tile empty. You can change your mind later in Health Connect."))
    Atout(
        Picto.TENDANCES, Acier.Glace, tx("Accepte l'accès à l'historique", "Allow access to past data"),
        tx("Sans lui, Android limite la lecture aux 30 derniers jours : pas de tendances sur l'année, de records ni de bilan annuel.", "Without it, Android limits reading to the last 30 days: no yearly trends, records or annual review."),
    )
    Atout(
        Picto.SYNCHRO, Acier.Orange, tx("Historique raté ?", "Missed past data?"),
        tx("Pas de souci : Health Connect > Autorisations des applis > Santé, puis active l'accès aux données passées.", "No problem: Health Connect > App permissions > Santé, then turn on access to past data."),
    )
    Atout(
        Picto.JOUR, Acier.Cyan, tx("Plus tard, dans ⚙", "Later, in ⚙"),
        tx("La lecture en arrière-plan (pour le widget et les notifications) se demande à part, dans les Réglages.", "Background reading (for the widget and notifications) is requested separately, in Settings."),
    )
    if (autorise) {
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(12.dp))
                .background(Acier.Vert.copy(alpha = 0.14f)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tx("Autorisations accordées ✓", "Permissions granted ✓"), style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Vert))
        }
    }
    Petit(tx("Tu peux revoir cet accueil dans ⚙ > Revoir l'accueil.", "You can see this welcome again in ⚙ > Show welcome again."), taille = 11, modifier = Modifier.padding(top = 14.dp))
}

/** Une appli d'appareil : comment activer l'envoi vers Health Connect, et ce qu'elle envoie. */
/** [importable] : son export peut être importé dans ⚙ > Importer un historique. */
private class Marque(val nom: String, val etapes: List<String>, val note: String, val importable: Boolean = false)

private val MARQUES: List<Marque> get() = listOf(
    Marque(
        "Garmin Connect",
        listOf(tx("Ouvre Garmin Connect, menu « Plus » (☰).", "Open Garmin Connect, \"More\" menu (☰)."), tx("Paramètres > Applis connectées > Health Connect.", "Settings > Connected apps > Health Connect."), tx("Active le partage et coche tout.", "Turn on sharing and tick everything.")),
        tx("Envoie pas, sommeil, FC et séances, mais ni VFC ni SpO2 : la tuile VFC devient alors « Récupération nocturne ».", "Sends steps, sleep, heart rate and workouts, but no HRV or SpO2: the HRV tile then becomes \"Overnight recovery\"."),
        importable = true,
    ),
    Marque(
        "Gadgetbridge",
        listOf(tx("Ouvre Gadgetbridge, menu ☰ > Paramètres.", "Open Gadgetbridge, menu ☰ > Settings."), tx("Cherche « Health Connect » et active la synchro.", "Look for \"Health Connect\" and turn on sync."), tx("Accepte les autorisations demandées.", "Accept the requested permissions.")),
        tx("Les données ne partent qu'après une synchro de la montre avec Gadgetbridge.", "Data only goes out after the watch syncs with Gadgetbridge."),
    ),
    Marque(
        "Samsung Health",
        listOf(tx("Ouvre Samsung Health, menu ⋮ > Paramètres.", "Open Samsung Health, menu ⋮ > Settings."), tx("Health Connect, puis autorise l'écriture.", "Health Connect, then allow writing."), tx("Coche tout ce que ta montre mesure.", "Tick everything your watch measures.")),
        tx("Envoie en général pas, sommeil, FC et séances. La VFC dépend du modèle de montre.", "Usually sends steps, sleep, heart rate and workouts. HRV depends on the watch model."),
        importable = true,
    ),
    Marque(
        "Fitbit",
        listOf(tx("Ouvre Fitbit, touche ta photo de profil.", "Open Fitbit, tap your profile picture."), tx("Paramètres de l'appli > Health Connect.", "App settings > Health Connect."), tx("Active le partage et coche tout.", "Turn on sharing and tick everything.")),
        tx("Envoie en général pas, sommeil, FC et poids.", "Usually sends steps, sleep, heart rate and weight."),
    ),
    Marque(
        "Withings",
        listOf(tx("Ouvre l'appli Withings, onglet Profil.", "Open the Withings app, Profile tab."), tx("Applis et appareils connectés (ou Partage) > Health Connect.", "Connected apps and devices (or Sharing) > Health Connect."), tx("Active et coche poids et composition.", "Turn it on and tick weight and body composition.")),
        tx("Pour la balance : poids, masse grasse, masse musculaire, et plus selon le modèle.", "For the scale: weight, fat mass, muscle mass, and more depending on the model."),
        importable = true,
    ),
    Marque(
        "Xiaomi (Mi Fitness)",
        listOf(tx("Ouvre Mi Fitness, onglet Profil.", "Open Mi Fitness, Profile tab."), tx("Cherche les applis tierces, puis Health Connect.", "Look for third-party apps, then Health Connect."), tx("Active la synchro et coche tout.", "Turn on sync and tick everything.")),
        tx("Envoie en général pas, sommeil et FC. La VFC n'est pas toujours envoyée : la tuile passe alors en « Récupération nocturne ». Gadgetbridge gère aussi beaucoup de bracelets Xiaomi.", "Usually sends steps, sleep and heart rate. HRV isn't always sent: the tile then switches to \"Overnight recovery\". Gadgetbridge also supports many Xiaomi bands."),
    ),
    Marque(
        "Coros",
        listOf(tx("Ouvre l'appli Coros, onglet Profil.", "Open the Coros app, Profile tab."), tx("Réglages > Applis tierces (ou Health Connect).", "Settings > Third-party apps (or Health Connect)."), tx("Active Health Connect et coche tout.", "Turn on Health Connect and tick everything.")),
        tx("Envoie en général pas, sommeil, FC et séances. La VFC n'est pas toujours envoyée : la tuile passe alors en « Récupération nocturne ».", "Usually sends steps, sleep, heart rate and workouts. HRV isn't always sent: the tile then switches to \"Overnight recovery\"."),
    ),
    Marque(
        tx("Autre", "Other"),
        listOf(tx("Ouvre l'appli de ton appareil, puis ses réglages.", "Open your device's app, then its settings."), tx("Cherche « Health Connect », souvent dans Applis connectées, Partage ou Intégrations.", "Look for \"Health Connect\", often under Connected apps, Sharing or Integrations."), tx("Active et coche tout.", "Turn it on and tick everything.")),
        tx("Si l'appli ne propose pas Health Connect, ses données ne pourront pas arriver ici.", "If the app doesn't offer Health Connect, its data can't reach this app."),
    ),
)

/** Choix de la marque, puis les étapes pour elle. */
@Composable
private fun GuideMarques() {
    var choix by rememberSaveable { mutableIntStateOf(-1) }
    Text(
        tx("Ta montre ou ta balance :", "Your watch or scale:"),
        Modifier.padding(top = 16.dp),
        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
    )
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp)
            .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MARQUES.forEachIndexed { i, m ->
            val actif = i == choix
            Text(
                m.nom,
                Modifier.clip(RoundedCornerShape(14.dp))
                    .background(if (actif) Acier.Glace.copy(alpha = 0.22f) else Color.Transparent)
                    .border(1.dp, if (actif) Acier.Glace else Acier.Bord, RoundedCornerShape(14.dp))
                    .clickable { choix = if (actif) -1 else i }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                style = TextStyle(fontSize = 13.sp, color = if (actif) Acier.Texte else Acier.Secondaire),
            )
        }
    }
    val m = MARQUES.getOrNull(choix) ?: return
    Carte(Modifier.padding(top = 10.dp), accent = Acier.Glace, padding = 14.dp) {
        m.etapes.forEachIndexed { i, e ->
            Row(Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else 6.dp), verticalAlignment = Alignment.Top) {
                Text("${i + 1}.", Modifier.width(20.dp), style = TextStyle(fontSize = 14.sp, color = Acier.Glace))
                Text(e, Modifier.weight(1f), style = TextStyle(fontSize = 14.sp, color = Acier.TexteDoux))
            }
        }
        Petit(m.note, Acier.Secondaire, Modifier.padding(top = 10.dp), taille = 12)
        if (m.importable) Petit(
            tx("Pour récupérer ton historique d'avant, exporte tes données depuis ${m.nom} (appli ou site web), " +
                "puis utilise ⚙ > Importer un historique.", "To recover your earlier history, export your data from ${m.nom} (app or website), then use ⚙ > Import history."),
            Acier.Cyan, Modifier.padding(top = 6.dp), taille = 12,
        )
        Petit(tx("Les menus changent selon les versions : au besoin, cherche « Health Connect » dans les réglages de l'appli.", "Menus change between versions: if needed, look for \"Health Connect\" in the app's settings."), taille = 10, modifier = Modifier.padding(top = 6.dp))
    }
}
