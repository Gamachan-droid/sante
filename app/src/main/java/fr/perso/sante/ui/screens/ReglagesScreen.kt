package fr.perso.sante.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.court
import fr.perso.sante.ui.longue
import kotlinx.coroutines.launch
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx

/** Objectifs et réglages personnels, enregistrés sur le téléphone. */
@Composable
fun ReglagesScreen(
    arrierePlan: Boolean,
    onArrierePlan: () -> Unit,
    notifOk: Boolean,
    onNotifications: () -> Unit,
    onEnregistrer: (fcMax: Int, pas: Int, activite: Int, intensif: Int, nomCardio: String) -> Unit,
    onSources: () -> Unit,
    onRestaure: () -> Unit = {},
    onRetour: () -> Unit,
) {
    var pas by remember { mutableStateOf(Reglages.OBJECTIF_PAS_FIXE.toString()) }
    var activite by remember { mutableStateOf(Reglages.OBJECTIF_ACTIVITE_FIXE.toString()) }
    var pasAdaptatif by remember { mutableStateOf(Reglages.PAS_ADAPTATIF) }
    var activiteAdaptatif by remember { mutableStateOf(Reglages.ACTIVITE_ADAPTATIF) }
    var intensif by remember { mutableStateOf(Reglages.OBJECTIF_MINUTES_INTENSIVES.toString()) }
    var fcMax by remember { mutableStateOf(Reglages.FC_MAX.toString()) }
    var nom by remember { mutableStateOf(Reglages.NOM_CARDIO_SAISI) }
    var enregistre by remember { mutableStateOf(false) }
    var poidsActif by remember { mutableStateOf(Reglages.POIDS_ACTIF) }
    var poidsCible by remember { mutableStateOf(if (Reglages.POIDS_CIBLE > 0) Reglages.POIDS_CIBLE.fr(1) else "") }
    var besoin by remember { mutableStateOf(Reglages.BESOIN_SOMMEIL_H.fr(1)) }
    var naissance by remember { mutableStateOf(Reglages.NAISSANCE?.toString() ?: "") }
    var sexe by remember { mutableStateOf(Reglages.SEXE) }
    var taille by remember { mutableStateOf(Reglages.TAILLE_CM?.toString() ?: "") }
    var nFc by remember { mutableStateOf(Reglages.NOTIF_FC) }
    var nBilan by remember { mutableStateOf(Reglages.NOTIF_BILAN) }
    var nPas by remember { mutableStateOf(Reglages.NOTIF_PAS) }
    var nCouve by remember { mutableStateOf(Reglages.NOTIF_COUVE) }
    var habitudes by remember { mutableStateOf(fr.perso.sante.ui.Journal.ETIQUETTES.joinToString(", ")) }

    fun nombre(t: String, min: Int, max: Int): Int? = t.trim().toIntOrNull()?.takeIf { it in min..max }
    val vPas = nombre(pas, 500, 100_000)
    val vActivite = nombre(activite, 5, 600)
    val vIntensif = nombre(intensif, 10, 2_000)
    val vFc = nombre(fcMax, 120, 230)
    val vCible = poidsCible.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 30.0..250.0 }
    val vBesoin = besoin.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 5.0..11.0 }
    val anneeMax = java.time.LocalDate.now().year - 10
    val vNaissance = nombre(naissance, 1920, anneeMax)
    val vTaille = nombre(taille, 120, 230)
    val naissanceOk = naissance.isBlank() || vNaissance != null
    val tailleOk = taille.isBlank() || vTaille != null
    val valide = naissanceOk && tailleOk && vBesoin != null && vPas != null && vActivite != null && vIntensif != null && vFc != null && (!poidsActif || vCible != null)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.heightIn(min = 44.dp).clickable(onClick = onRetour),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(Picto.RETOUR, Acier.GlaceDouce, 18.dp)
            Spacer(Modifier.width(4.dp))
            Petit(tx("Jour", "Today"), Acier.GlaceDouce, taille = 13)
        }
        EnTete(tx("SUR CE TÉLÉPHONE UNIQUEMENT", "ON THIS PHONE ONLY"), tx("Réglages", "Settings"))
        ChoixLangue()

        Carte(accent = Acier.Vert, padding = 14.dp) {
            TitreTuile(Picto.REPERE, tx("Objectifs", "Goals"), Acier.Vert)
            Champ(if (pasAdaptatif) tx("Pas par jour (de secours)", "Steps per day (fallback)") else tx("Pas par jour", "Steps per day"), pas, tx("pas", "steps"), vPas == null) { pas = it; enregistre = false }
            Interrupteur(tx("Objectif de pas adaptatif", "Adaptive step goal"), pasAdaptatif, tx("ta médiane des 4 dernières semaines + 5 %", "your median over the last 4 weeks + 5%")) {
                pasAdaptatif = it; enregistre = false
            }
            Champ(if (activiteAdaptatif) tx("Activité par jour (de secours)", "Activity per day (fallback)") else tx("Activité par jour", "Activity per day"), activite, "min", vActivite == null) {
                activite = it; enregistre = false
            }
            Interrupteur(tx("Objectif d'activité adaptatif", "Adaptive activity goal"), activiteAdaptatif, tx("même calcul, sur tes minutes d'activité", "same calculation, on your active minutes")) {
                activiteAdaptatif = it; enregistre = false
            }
            if (pasAdaptatif || activiteAdaptatif) Petit(
                tx("Recalculé chaque matin, un peu plus bas (−10 %) si ta forme est sous 50. " +
                    "Le chiffre fixe sert tant qu'il n'y a pas 7 jours de données, et pour les séries et l'historique.", "Recalculated every morning, a bit lower (−10%) if your readiness is below 50. The fixed number is used until there are 7 days of data, and for streaks and history."),
                taille = 11, modifier = Modifier.padding(top = 4.dp),
            )
            Champ(tx("Minutes intensives par semaine", "Intense minutes per week"), intensif, "min", vIntensif == null) { intensif = it; enregistre = false }
            Champ(tx("Besoin de sommeil", "Sleep need"), besoin, "h", vBesoin == null) { besoin = it; enregistre = false }
        }

        Carte(accent = Acier.Violet, padding = 14.dp) {
            TitreTuile(Picto.THERMO, tx("Mode repos / malade", "Rest / sick mode"), Acier.Violet)
            Interrupteur(
                tx("Je suis malade ou au repos", "I'm sick or resting"), Reglages.REPOS,
                if (Reglages.REPOS) tx("actif : objectifs en pause", "on: goals paused") else tx("met les objectifs en pause", "pauses your goals"),
            ) { Reglages.repos(it) }
            Petit(
                tx("Les jours en repos ne cassent pas tes séries, le rappel de pas se tait et l'effort conseillé passe à « repos ». " +
                    "Il se coupe tout seul après 2 matins où tes signaux de la nuit sont redevenus normaux.", "Rest days don't break your streaks, the step reminder goes quiet and the suggested effort switches to \"rest\". It turns off by itself after 2 mornings with normal overnight signals."),
                taille = 11, modifier = Modifier.padding(top = 4.dp),
            )
        }

        Carte(accent = Acier.Coeur, padding = 14.dp) {
            TitreTuile(Picto.COEUR, tx("Cœur et séances", "Heart and workouts"), Acier.Coeur)
            Champ(tx("FC max", "Max HR"), fcMax, "bpm", vFc == null) { fcMax = it; enregistre = false }
            Petit(
                tx("Sert aux zones cardiaques et aux minutes intensives. Estimation courante : 220 moins ton âge.", "Used for heart rate zones and intense minutes. Common estimate: 220 minus your age."),
                taille = 11, modifier = Modifier.padding(top = 4.dp),
            )
            Champ(tx("Nom des séances « cardio »", "Name for \"cardio\" workouts"), nom, null, false, numerique = false, indice = tx("ex. Badminton", "e.g. Badminton")) { nom = it; enregistre = false }
            Champ(tx("Année de naissance", "Year of birth"), naissance, null, !naissanceOk) { naissance = it; enregistre = false }
            ChoixSexe(sexe) { sexe = it; enregistre = false }
            Champ(tx("Taille", "Height"), taille, "cm", !tailleOk) { taille = it; enregistre = false }
            Petit(
                tx("Pour la VO2max (formule de Jackson, pondérée avec celle de la FC). La taille ne sert que si la balance ne donne pas le % de graisse.", "For VO2max (Jackson formula, weighted with the heart rate one). Height is only used if the scale gives no body fat %."),
                taille = 11, modifier = Modifier.padding(top = 4.dp),
            )
        }

        Carte(accent = Acier.GlaceDouce, padding = 14.dp) {
            TitreTuile(Picto.CRAYON, tx("Journal des habitudes", "Habit journal"), Acier.GlaceDouce)
            Petit(tx("Les habitudes proposées dans la tuile Journal, séparées par des virgules.", "Habits offered in the Journal tile, separated by commas."), taille = 11, modifier = Modifier.padding(top = 6.dp))
            OutlinedTextField(
                value = habitudes,
                onValueChange = { habitudes = it; enregistre = false },
                textStyle = TextStyle(fontSize = 14.sp, color = Acier.Texte),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Acier.Glace,
                    unfocusedBorderColor = Acier.Bord,
                    cursorColor = Acier.Glace,
                    focusedContainerColor = Acier.FondBas.copy(alpha = 0.4f),
                    unfocusedContainerColor = Acier.FondBas.copy(alpha = 0.4f),
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Petit(
                tx("Par défaut : ", "Default: ") + fr.perso.sante.ui.Journal.DEFAUT.joinToString(", ") + ".",
                taille = 10,
                modifier = Modifier.padding(top = 4.dp).clickable { habitudes = fr.perso.sante.ui.Journal.DEFAUT.joinToString(", "); enregistre = false },
            )
        }

        Carte(accent = Acier.Cyan, padding = 14.dp) {
            TitreTuile(Picto.BALANCE, tx("Objectif de poids", "Weight goal"), Acier.Cyan)
            Interrupteur(tx("Afficher un objectif", "Show a goal"), poidsActif) { poidsActif = it; enregistre = false }
            if (poidsActif) {
                Champ(tx("Poids visé", "Target weight"), poidsCible, "kg", vCible == null) { poidsCible = it; enregistre = false }
                Petit(
                    tx("La tuile Poids montre la ligne de l'objectif et une date estimée d'après ta tendance sur 30 jours.", "The Weight tile shows the goal line and an estimated date based on your 30-day trend."),
                    taille = 11, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Button(
            onClick = {
                if (valide) {
                    Reglages.objectifPoids(poidsActif, vCible ?: 0.0)
                    Reglages.besoinSommeil(vBesoin!!)
                    Reglages.profil(vNaissance, sexe, vTaille)
                    fr.perso.sante.ui.Journal.etiquettes(habitudes.split(","))
                    Reglages.modesAdaptatifs(pasAdaptatif, activiteAdaptatif)
                    onEnregistrer(vFc!!, vPas!!, vActivite!!, vIntensif!!, nom)
                    enregistre = true
                }
            },
            enabled = valide,
            colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text(if (enregistre) tx("Enregistré ✓", "Saved ✓") else tx("Enregistrer", "Save"), fontSize = 14.sp) }

        Petit(
            tx(
                "Par défaut : ${Reglages.DEFAUT_OBJECTIF_PAS} pas, ${Reglages.DEFAUT_OBJECTIF_ACTIVITE_MIN} min d'activité, " +
                    "${Reglages.DEFAUT_OBJECTIF_MINUTES_INTENSIVES} min intensives, FC max ${Reglages.DEFAUT_FC_MAX}.",
                "Default: ${Reglages.DEFAUT_OBJECTIF_PAS} steps, ${Reglages.DEFAUT_OBJECTIF_ACTIVITE_MIN} min of activity, " +
                    "${Reglages.DEFAUT_OBJECTIF_MINUTES_INTENSIVES} intense min, max HR ${Reglages.DEFAUT_FC_MAX}.",
            ),
            taille = 11,
            modifier = Modifier.fillMaxWidth().clickable {
                pas = Reglages.DEFAUT_OBJECTIF_PAS.toString()
                activite = Reglages.DEFAUT_OBJECTIF_ACTIVITE_MIN.toString()
                intensif = Reglages.DEFAUT_OBJECTIF_MINUTES_INTENSIVES.toString()
                besoin = 7.5.fr(1)
                fcMax = Reglages.DEFAUT_FC_MAX.toString()
                nom = Reglages.DEFAUT_NOM_CARDIO
                enregistre = false
            },
        )

        Carte(accent = Acier.Orange, padding = 14.dp) {
            TitreTuile(Picto.FORME, "Notifications", Acier.Orange)
            if (!notifOk) {
                Petit(tx("Les notifications ne sont pas encore autorisées sur ce téléphone.", "Notifications aren't allowed on this phone yet."), taille = 12, modifier = Modifier.padding(top = 6.dp))
                Button(
                    onClick = onNotifications,
                    colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(44.dp),
                ) { Text(tx("Autoriser les notifications", "Allow notifications"), fontSize = 13.sp) }
            }
            fun maj() = Reglages.notifications(nFc, nBilan, nPas, nCouve)
            Interrupteur(tx("FC au repos élevée", "High resting HR"), nFc, tx("+${Reglages.SEUIL_ALERTE_FC.toInt()} bpm ${Reglages.JOURS_ALERTE_FC} jours de suite", "+${Reglages.SEUIL_ALERTE_FC.toInt()} bpm ${Reglages.JOURS_ALERTE_FC} days in a row")) { nFc = it; maj() }
            Interrupteur(tx("Tu couves quelque chose ?", "Coming down with something?"), nCouve, tx("2 signaux inhabituels la nuit (FC, VFC, respiration, SpO2)", "2 unusual overnight signals (HR, HRV, breathing, SpO2)")) { nCouve = it; maj() }
            Interrupteur(
                tx("Bilan de la semaine", "Weekly review"), nBilan,
                if (Reglages.BILAN_DIMANCHE) tx("le dimanche à 20 h, sur la semaine qui se termine", "Sundays at 8 pm, on the week that's ending")
                else tx("le lundi à 9 h, sur la semaine passée", "Mondays at 9 am, on the past week"),
            ) { nBilan = it; maj() }
            if (nBilan) Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to tx("Lundi matin", "Monday morning"), true to tx("Dimanche soir", "Sunday evening")).forEach { (dim, nom) ->
                    val choisi = Reglages.BILAN_DIMANCHE == dim
                    val forme = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                    Text(
                        nom,
                        Modifier.clip(forme)
                            .background(if (choisi) Acier.Glace.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent)
                            .border(1.dp, if (choisi) Acier.Glace else Acier.Bord, forme)
                            .clickable { Reglages.bilanDimanche(dim) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        style = TextStyle(fontSize = 13.sp, color = if (choisi) Acier.Texte else Acier.Secondaire),
                    )
                }
            }
            Interrupteur(
                tx("Rappel de pas", "Step reminder"), nPas,
                tx("à ${Reglages.HEURE_PAS} h s'il manque plus de 30 %", "at ${Reglages.HEURE_PAS - 12} pm if more than 30% is missing"),
            ) { nPas = it; maj() }
            if (nPas) Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (17..20).forEach { h ->
                    val choisi = Reglages.HEURE_PAS == h
                    val forme = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                    Text(
                        tx("$h h", "${h - 12} pm"),
                        Modifier.clip(forme)
                            .background(if (choisi) Acier.Glace.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent)
                            .border(1.dp, if (choisi) Acier.Glace else Acier.Bord, forme)
                            .clickable { Reglages.heurePas(h) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        style = TextStyle(fontSize = 13.sp, color = if (choisi) Acier.Texte else Acier.Secondaire),
                    )
                }
            }
            Interrupteur(tx("Tendances du moment", "Current trends"), Reglages.NOTIF_TENDANCES, tx("le lundi à 10 h, une par semaine au plus", "Mondays at 10 am, at most one a week")) {
                Reglages.tendances(it, Reglages.INDICATEURS_TENDANCES)
            }
            Petit(tx("Indicateurs suivis (tuile et notification)", "Tracked indicators (tile and notification)"), taille = 11, modifier = Modifier.padding(top = 8.dp))
            ChoixIndicateurs()
            if (!arrierePlan) Petit(
                tx("Les notifications ont besoin de la lecture en arrière-plan (carte Widget ci-dessous).", "Notifications need background reading (Widget card below)."),
                Acier.Orange, Modifier.padding(top = 8.dp), taille = 11,
            )
        }

        Carte(accent = Acier.Glace, padding = 14.dp) {
            TitreTuile(Picto.JOUR, tx("Widget écran d'accueil", "Home screen widget"), Acier.Glace)
            Petit(
                if (arrierePlan) tx("Mise à jour automatique toutes les 30 min : autorisée.", "Automatic update every 30 min: allowed.")
                else tx(
                    "Pour que le widget se mette à jour tout seul, autorise la lecture en arrière-plan. " +
                        "Sinon il se met à jour quand tu ouvres l'appli.",
                    "For the widget to update by itself, allow background reading. Otherwise it updates when you open the app.",
                ),
                taille = 12, modifier = Modifier.padding(top = 6.dp),
            )
            if (!arrierePlan) Button(
                onClick = onArrierePlan,
                colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(44.dp),
            ) { Text(tx("Autoriser la lecture en arrière-plan", "Allow background reading"), fontSize = 13.sp) }
            Petit(
                tx("Pour l'ajouter : appui long sur l'écran d'accueil, Widgets, puis Santé.", "To add it: long-press the home screen, Widgets, then Santé."),
                taille = 11, modifier = Modifier.padding(top = 8.dp),
            )
        }

        fr.perso.sante.ui.CarteSoutien()

        CarteSauvegarde(onRestaure)

        CarteImport(onRestaure)

        Carte(onClick = { Reglages.accueilVu(false) }, padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icone(Picto.JOUR, Acier.Glace, 18.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tx("Revoir l'accueil ›", "Show welcome again ›"), style = TextStyle(fontSize = 15.sp, color = Acier.Texte))
                    Petit(tx("Brancher ses appareils et autoriser la lecture, pas à pas", "Connect your devices and allow access, step by step"), taille = 11)
                }
            }
        }

        val contexte = androidx.compose.ui.platform.LocalContext.current
        Carte(
            onClick = {
                contexte.startActivity(
                    android.content.Intent(contexte, fr.perso.sante.PermissionsRationaleActivity::class.java)
                )
            },
            padding = 14.dp,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icone(Picto.OEIL, Acier.Glace, 18.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tx("Confidentialité ›", "Privacy ›"), style = TextStyle(fontSize = 15.sp, color = Acier.Texte))
                    Petit(tx("Ce que l'appli lit et garde, et ce qu'elle n'est pas", "What the app reads and keeps, and what it isn't"), taille = 11)
                }
            }
        }

        Carte(onClick = onSources, padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icone(Picto.SYNCHRO, Acier.Glace, 18.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Sources ›", style = TextStyle(fontSize = 15.sp, color = Acier.Texte))
                    Petit(tx("Ce que Health Connect contient, et qui l'a écrit", "What Health Connect holds, and who wrote it"), taille = 11)
                }
            }
        }
    }
}

@Composable
private fun Champ(
    nom: String,
    valeur: String,
    unite: String?,
    erreur: Boolean,
    numerique: Boolean = true,
    indice: String? = null,
    onChange: (String) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(nom, Modifier.weight(1f), style = TextStyle(fontSize = 14.sp, color = Acier.TexteDoux))
        OutlinedTextField(
            value = valeur,
            onValueChange = onChange,
            singleLine = true,
            isError = erreur,
            textStyle = TextStyle(fontSize = 15.sp, color = Acier.Texte, textAlign = TextAlign.End),
            keyboardOptions = KeyboardOptions(keyboardType = if (numerique) KeyboardType.Number else KeyboardType.Text),
            suffix = unite?.let { { Text(" $it", fontSize = 12.sp, color = Acier.Secondaire) } },
            placeholder = if (indice != null) {
                { Text(indice, fontSize = 13.sp, color = Acier.Secondaire, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth()) }
            } else null,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Acier.Glace,
                unfocusedBorderColor = Acier.Bord,
                errorBorderColor = Acier.Coeur,
                cursorColor = Acier.Glace,
                focusedContainerColor = Acier.FondBas.copy(alpha = 0.4f),
                unfocusedContainerColor = Acier.FondBas.copy(alpha = 0.4f),
                errorContainerColor = Acier.FondBas.copy(alpha = 0.4f),
            ),
            modifier = Modifier.width(if (numerique) 130.dp else 160.dp),
        )
    }
}

@Composable
private fun Interrupteur(nom: String, actif: Boolean, detail: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(nom, style = TextStyle(fontSize = 14.sp, color = Acier.TexteDoux))
            if (detail != null) Petit(detail, taille = 11)
        }
        Switch(
            checked = actif,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Acier.Texte,
                checkedTrackColor = Acier.Bleu,
                uncheckedThumbColor = Acier.Secondaire,
                uncheckedTrackColor = Acier.Piste,
                uncheckedBorderColor = Acier.Bord,
            ),
        )
    }
}

@Composable
private fun CarteSauvegarde(onRestaure: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var apercu by remember { mutableStateOf<fr.perso.sante.ui.Sauvegarde.Apercu?>(null) }
    var restaure by remember { mutableStateOf<String?>(null) }
    val exporter = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) message = runCatching { fr.perso.sante.ui.Sauvegarde.exporter(context, uri) }
            .fold({ tx("Sauvegarde enregistrée ✓", "Backup saved ✓") }, { tx("Échec de la sauvegarde : ", "Backup failed: ") + it.message })
    }
    val importer = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) runCatching { fr.perso.sante.ui.Sauvegarde.lire(context, uri) }
            .onSuccess { apercu = it }
            .onFailure { message = it.message ?: tx("Fichier illisible", "Unreadable file") }
    }
    Carte(accent = Acier.Glace, padding = 14.dp) {
        TitreTuile(Picto.SYNCHRO, tx("Sauvegarde", "Backup"), Acier.Glace)
        Petit(
            tx("Ce fichier garde tes réglages, pas ton historique.", "This file keeps your settings, not your history."),
            Acier.Orange, Modifier.padding(top = 6.dp), taille = 13,
        )
        Petit(
            tx("Réglages, journal, pesées saisies à la main et disposition des tuiles, " +
                "dans un fichier que tu ranges où tu veux (téléphone, clé USB, Drive…).", "Settings, journal, manual weigh-ins and tile layout, in a file you keep wherever you like (phone, USB stick, Drive…)."),
            taille = 12, modifier = Modifier.padding(top = 4.dp),
        )
        val derniere = Reglages.DERNIERE_SAUVEGARDE
        val vieille = derniere == null || derniere < java.time.LocalDate.now().minusMonths(3)
        Petit(
            derniere?.let { tx("Dernière sauvegarde le ", "Last backup on ") + it.court() } ?: tx("Aucune sauvegarde pour l'instant", "No backup yet"),
            if (vieille) Acier.Orange else Acier.Secondaire, Modifier.padding(top = 6.dp), taille = 11,
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { exporter.launch(fr.perso.sante.ui.Sauvegarde.nomFichier()) },
                colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
                modifier = Modifier.weight(1f).height(44.dp),
            ) { Text(tx("Exporter", "Export"), fontSize = 13.sp) }
            Button(
                onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                colors = ButtonDefaults.buttonColors(containerColor = Acier.FondBas, contentColor = Acier.Texte),
                modifier = Modifier.weight(1f).height(44.dp),
            ) { Text(tx("Importer", "Import"), fontSize = 13.sp) }
        }
        message?.let { Petit(it, Acier.GlaceDouce, Modifier.padding(top = 8.dp), taille = 12) }
        Petit(
            tx("Ton historique (pas, sommeil, FC, poids, séances) est dans Health Connect. Pour le transférer : " +
                "Paramètres du téléphone > Sécurité et confidentialité > Confidentialité > Health Connect > " +
                "Sauvegarder et restaurer. Exporte sur l'ancien téléphone, importe sur le nouveau.", "Your history (steps, sleep, heart rate, weight, workouts) is in Health Connect. To move it: phone Settings > Security and privacy > Privacy > Health Connect > Backup and restore. Export on the old phone, import on the new one."),
            taille = 10, modifier = Modifier.padding(top = 8.dp),
        )
    }
    apercu?.let { a ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { apercu = null },
            containerColor = Acier.Carte,
            title = { Text(tx("Restaurer cette sauvegarde ?", "Restore this backup?"), color = Acier.Texte) },
            text = {
                Text(
                    (a.date?.let { tx("Sauvegarde du ", "Backup from ") + it.atZone(java.time.ZoneId.systemDefault()).toLocalDate().court() + ". " } ?: "") +
                        if (fr.perso.sante.ui.Langue.EN) (
                            "${a.pesees} manual weigh-in${if (a.pesees > 1) "s" else ""}, " +
                                "${a.joursJournal} journal day${if (a.joursJournal > 1) "s" else ""}. " +
                                "Your current settings, journal and weigh-ins will be replaced."
                            ) else (
                            "${a.pesees} pesée${if (a.pesees > 1) "s" else ""} saisie${if (a.pesees > 1) "s" else ""}, " +
                                "${a.joursJournal} jour${if (a.joursJournal > 1) "s" else ""} de journal. " +
                                "Tes réglages, ton journal et tes pesées actuels seront remplacés."
                            ),
                    color = Acier.TexteDoux,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    apercu = null
                    runCatching { fr.perso.sante.ui.Sauvegarde.restaurer(context, a) }
                        .onSuccess { restaure = it }
                        .onFailure { message = tx("Échec de la restauration : ", "Restore failed: ") + (it.message ?: tx("erreur inconnue", "unknown error")) }
                }) { Text(tx("Restaurer", "Restore"), color = Acier.Glace) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { apercu = null }) { Text(tx("Annuler", "Cancel"), color = Acier.Secondaire) }
            },
        )
    }
    // Résultat de la restauration : l'appli ne se relance qu'après OK, pour qu'on ait le temps de le lire.
    restaure?.let { resume ->
        val relancer: () -> Unit = {
            restaure = null
            onRestaure()
            (context as? android.app.Activity)?.recreate()
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = relancer,
            containerColor = Acier.Carte,
            title = { Text(tx("Sauvegarde restaurée ✓", "Backup restored ✓"), color = Acier.Texte) },
            text = {
                Text(
                    tx(
                        "Maintenant sur ce téléphone : $resume\n\n" +
                            "Ton historique revient via la sauvegarde de Health Connect.\n\n" +
                            "L'appli va se relancer pour tout recharger.",
                        "Now on this phone: $resume\n\n" +
                            "Your history comes back through the Health Connect backup.\n\n" +
                            "The app will restart to reload everything.",
                    ),
                    color = Acier.TexteDoux,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = relancer) { Text("OK", color = Acier.Glace) }
            },
        )
    }
}

/**
 * Import d'un historique depuis l'export de données de Withings, Garmin Connect ou Samsung Health.
 * Le fichier est reconnu tout seul ; les données restent dans l'appli et comblent les trous de Health Connect.
 */
@Composable
private fun CarteImport(onImporte: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val portee = androidx.compose.runtime.rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var enCours by remember { mutableStateOf(false) }
    var apercu by remember { mutableStateOf<fr.perso.sante.data.HistoriqueImporte.Apercu?>(null) }
    /** Ce qu'on propose de retirer : "withings", ou la clé d'une source. */
    var aRetirer by remember { mutableStateOf<String?>(null) }
    val zone = java.time.ZoneId.systemDefault()
    fun java.time.Instant.jour() = atZone(zone).toLocalDate().longue()
    fun pluriel(n: Int, mot: String) = "${"%,d".format(java.util.Locale.FRANCE, n).replace('\u202f', ' ').replace('\u00a0', ' ')} $mot${if (n > 1) "s" else ""}"

    val choisir = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        enCours = true
        message = tx("Lecture de l'export… (jusqu'à une minute pour un gros fichier)", "Reading the export… (up to a minute for a large file)")
        portee.launch {
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    fr.perso.sante.data.HistoriqueImporte.lire(context, uri)
                }
            }
                .onSuccess { apercu = it; message = null }
                .onFailure { message = it.message ?: tx("Fichier illisible", "Unreadable file") }
            enCours = false
        }
    }
    val withings = fr.perso.sante.data.PeseesImportees.TOUTES
    val sources = fr.perso.sante.data.HistoriqueImporte.SOURCES

    Carte(accent = Acier.Cyan, padding = 14.dp) {
        TitreTuile(Picto.SYNCHRO, tx("Importer un historique", "Import history"), Acier.Cyan)
        Petit(
            tx("Health Connect ne reçoit les données qu'à partir du jour où tu y connectes ton appli. " +
                "Pour retrouver ce qui précède, importe l'export de données de Withings, Garmin Connect ou " +
                "Samsung Health (le zip tel que tu l'as reçu). L'appli reconnaît le fichier toute seule.", "Health Connect only receives data from the day you connect your app to it. To get back what came before, import the data export from Withings, Garmin Connect or Samsung Health (the zip as you received it). The app recognises the file by itself."),
            taille = 12, modifier = Modifier.padding(top = 6.dp),
        )
        Petit(
            tx("Poids, pas, sommeil et FC au repos restent sur le téléphone : rien n'est écrit dans Health Connect, " +
                "et un jour déjà présent dans Health Connect n'est jamais compté deux fois.", "Weight, steps, sleep and resting HR stay on the phone: nothing is written to Health Connect, and a day already in Health Connect is never counted twice."),
            taille = 11, modifier = Modifier.padding(top = 4.dp),
        )
        if (withings.isNotEmpty()) LigneImport(
            "Withings",
            pluriel(withings.size, tx("pesée", "weigh-in")) + tx(", du ", ", from ") + withings.first().time.jour() + tx(" au ", " to ") + withings.last().time.jour(),
        ) { aRetirer = "withings" }
        sources.values.forEach { d ->
            LigneImport(
                d.source.nom,
                listOfNotNull(
                    d.joursPas.takeIf { it > 0 }?.let { pluriel(it, tx("jour", "day")) + tx(" de pas", " of steps") },
                    d.nuits.size.takeIf { it > 0 }?.let { pluriel(it, tx("nuit", "night")) },
                    d.pesees.size.takeIf { it > 0 }?.let { pluriel(it, tx("pesée", "weigh-in")) },
                ).joinToString(", ") + (d.premierJour?.let { tx(", depuis le ", ", since ") + it.longue() } ?: ""),
            ) { aRetirer = d.source.cle }
        }
        Button(
            onClick = {
                if (!enCours) choisir.launch(
                    arrayOf("application/zip", "application/x-zip-compressed", "text/csv",
                        "text/comma-separated-values", "text/plain", "application/octet-stream")
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(44.dp),
        ) { Text(if (enCours) tx("Lecture en cours…", "Reading…") else tx("Choisir un export", "Choose an export"), fontSize = 13.sp) }
        message?.let { Petit(it, Acier.GlaceDouce, Modifier.padding(top = 8.dp), taille = 12) }
        Petit(
            tx("Obtenir l'export : Withings, site web > Paramètres > Télécharger mes données. " +
                "Garmin, garmin.com > Compte > Gestion des données > Exporter vos données. " +
                "Samsung Health, Réglages > Télécharger les données personnelles. " +
                "Les menus peuvent varier selon les versions.", "Getting the export: Withings, website > Settings > Download my data. Garmin, garmin.com > Account > Data management > Export your data. Samsung Health, Settings > Download personal data. Menus may vary between versions."),
            taille = 10, modifier = Modifier.padding(top = 8.dp),
        )
    }

    apercu?.let { a ->
        val (titre, texte) = when (a) {
            is fr.perso.sante.data.HistoriqueImporte.Apercu.Withings -> {
                val p = a.pesees.pesees
                "Export Withings" to (
                    pluriel(p.size, tx("pesée", "weigh-in")) + tx(", du ", ", from ") + p.first().time.jour() + tx(" au ", " to ") + p.last().time.jour() +
                        tx(
                            ", dont ${a.pesees.avecComposition} avec la composition. Dernière : ${p.last().weightKg.fr(1)} kg.",
                            ", ${a.pesees.avecComposition} with body composition. Latest: ${p.last().weightKg.fr(1)} kg.",
                        ) +
                        (if (withings.isNotEmpty()) tx(
                            "\n\nRemplace les ${withings.size} pesées Withings importées la dernière fois.",
                            "\n\nReplaces the ${withings.size} Withings weigh-ins imported last time.",
                        ) else "")
                    )
            }
            is fr.perso.sante.data.HistoriqueImporte.Apercu.Historique -> {
                val d = a.donnees
                "Export ${d.source.nom}" to (
                    listOfNotNull(
                        d.joursPas.takeIf { it > 0 }?.let { pluriel(it, tx("jour", "day")) + tx(" de pas", " of steps") },
                        d.joursFc.takeIf { it > 0 }?.let { pluriel(it, tx("jour", "day")) + tx(" de FC au repos", " of resting HR") },
                        d.nuits.size.takeIf { it > 0 }?.let { pluriel(it, tx("nuit", "night")) + tx(" de sommeil", " of sleep") },
                        d.pesees.size.takeIf { it > 0 }?.let { pluriel(it, tx("pesée", "weigh-in")) },
                    ).joinToString(", ") +
                        (if (d.premierJour != null && d.dernierJour != null) tx(", du ", ", from ") + d.premierJour!!.longue() + tx(" au ", " to ") + d.dernierJour!!.longue() + "." else ".") +
                        (if (d.source == fr.perso.sante.data.HistoriqueImporte.Source.SAMSUNG && d.joursFc > 0)
                            tx("\n\nSamsung n'exporte pas de FC au repos : l'appli prend la plus basse mesure de chaque jour.", "\n\nSamsung doesn't export resting HR: the app uses the lowest reading of each day.") else "") +
                        (if (sources.containsKey(d.source)) tx("\n\nRemplace l'historique ${d.source.nom} importé la dernière fois.", "\n\nReplaces the ${d.source.nom} history imported last time.") else "")
                    )
            }
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { apercu = null },
            containerColor = Acier.Carte,
            title = { Text(tx("Importer cet historique ?", "Import this history?"), color = Acier.Texte) },
            text = { Text("$titre\n\n$texte", color = Acier.TexteDoux) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    when (a) {
                        is fr.perso.sante.data.HistoriqueImporte.Apercu.Withings ->
                            fr.perso.sante.data.PeseesImportees.enregistrer(a.pesees)
                        is fr.perso.sante.data.HistoriqueImporte.Apercu.Historique ->
                            fr.perso.sante.data.HistoriqueImporte.enregistrer(a.donnees)
                    }
                    apercu = null
                    message = tx("Import terminé ✓ Les écrans se mettent à jour.", "Import done ✓ Screens are updating.")
                    onImporte()
                }) { Text(tx("Importer", "Import"), color = Acier.Glace) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { apercu = null }) { Text(tx("Annuler", "Cancel"), color = Acier.Secondaire) }
            },
        )
    }

    aRetirer?.let { cle ->
        val source = fr.perso.sante.data.HistoriqueImporte.Source.entries.firstOrNull { it.cle == cle }
        val nom = source?.nom ?: "Withings"
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { aRetirer = null },
            containerColor = Acier.Carte,
            title = { Text(tx("Retirer l'historique $nom ?", "Remove $nom history?"), color = Acier.Texte) },
            text = {
                Text(
                    tx("Les données importées depuis l'export $nom seront retirées de l'appli. " +
                        "Celles de Health Connect restent. Tu pourras réimporter l'export.", "Data imported from the $nom export will be removed from the app. Health Connect data stays. You can import the export again."),
                    color = Acier.TexteDoux,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    if (source == null) fr.perso.sante.data.PeseesImportees.effacer()
                    else fr.perso.sante.data.HistoriqueImporte.effacer(source)
                    aRetirer = null
                    message = tx("Historique $nom retiré", "$nom history removed")
                    onImporte()
                }) { Text(tx("Retirer", "Remove"), color = Acier.Coeur) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { aRetirer = null }) { Text(tx("Annuler", "Cancel"), color = Acier.Secondaire) }
            },
        )
    }
}

/** Un historique déjà importé, avec un lien pour le retirer. */
@Composable
private fun LigneImport(nom: String, detail: String, onRetirer: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(nom, style = TextStyle(fontSize = 14.sp, color = Acier.TexteDoux))
            Petit(detail, taille = 11)
        }
        Text(
            tx("Retirer", "Remove"),
            style = TextStyle(fontSize = 12.sp, color = Acier.Secondaire),
            modifier = Modifier.clickable(onClick = onRetirer).padding(6.dp),
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ChoixIndicateurs() {
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        fr.perso.sante.data.Indicateur.entries.forEach { ind ->
            val choisi = ind in Reglages.INDICATEURS_TENDANCES
            Box(
                Modifier
                    .background(if (choisi) Acier.Selection else Acier.FondBas.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .clickable {
                        val actuels = Reglages.INDICATEURS_TENDANCES
                        Reglages.tendances(Reglages.NOTIF_TENDANCES, if (choisi) actuels - ind else actuels + ind)
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text((if (choisi) "✓ " else "") + ind.nom, fontSize = 12.sp, color = if (choisi) Acier.Texte else Acier.Secondaire)
            }
        }
    }
}

@Composable
private fun ChoixSexe(valeur: String, onChange: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tx("Sexe", "Sex"), Modifier.weight(1f), style = TextStyle(fontSize = 14.sp, color = Acier.TexteDoux))
        listOf("H" to tx("Homme", "Male"), "F" to tx("Femme", "Female")).forEach { (code, nom) ->
            val choisi = valeur == code
            Box(
                Modifier.padding(start = 8.dp)
                    .background(if (choisi) Acier.Selection else Acier.FondBas.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .clickable { onChange(if (choisi) "" else code) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(nom, fontSize = 13.sp, color = if (choisi) Acier.Texte else Acier.Secondaire)
            }
        }
    }
}

/** Langue de l'appli : celle du téléphone, ou forcée. */
@Composable
private fun ChoixLangue() {
    Carte(accent = Acier.Glace, padding = 14.dp) {
        TitreTuile(Picto.REGLAGES, "Langue · Language", Acier.Glace)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                fr.perso.sante.ui.Langue.AUTO to tx("Auto (téléphone)", "Auto (phone)"),
                fr.perso.sante.ui.Langue.FR to "Français",
                fr.perso.sante.ui.Langue.EN_CODE to "English",
            ).forEach { (code, nom) ->
                val choisi = fr.perso.sante.ui.Langue.CHOIX == code
                val forme = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                Text(
                    nom,
                    Modifier.clip(forme)
                        .background(if (choisi) Acier.Glace.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent)
                        .border(1.dp, if (choisi) Acier.Glace else Acier.Bord, forme)
                        .clickable { Reglages.langue(code) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    style = TextStyle(fontSize = 13.sp, color = if (choisi) Acier.Texte else Acier.Secondaire),
                )
            }
        }
    }
}
