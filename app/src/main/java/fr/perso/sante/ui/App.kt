package fr.perso.sante.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.perso.sante.data.Periode
import fr.perso.sante.data.Vue
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.fondAcier
import fr.perso.sante.ui.screens.AccueilScreen
import fr.perso.sante.ui.screens.CompositionScreen
import fr.perso.sante.ui.screens.CroiseesScreen
import fr.perso.sante.ui.screens.HistoriqueScreen
import fr.perso.sante.ui.screens.JourScreen
import fr.perso.sante.ui.screens.ProgressionScreen
import fr.perso.sante.ui.screens.ReglagesScreen
import fr.perso.sante.ui.screens.BilanAnneeScreen
import fr.perso.sante.ui.screens.SeanceDetailScreen
import fr.perso.sante.ui.screens.SeancesScreen
import fr.perso.sante.ui.screens.SourcesScreen
import fr.perso.sante.ui.screens.TendancesScreen
import fr.perso.sante.ui.theme.Acier

@Composable
fun SanteApp(
    vm: SanteViewModel,
    demanderAutorisation: () -> Unit,
    demanderArrierePlan: () -> Unit,
    demanderNotifications: () -> Unit,
    demanderDetailSeances: () -> Unit = {},
    demanderTrace: (String) -> Unit = {},
) {
    val etat by vm.etat.collectAsStateWithLifecycle()
    val ecran by vm.ecran.collectAsStateWithLifecycle()
    val periode by vm.periode.collectAsStateWithLifecycle()
    val detail by vm.detail.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    val histo by vm.histo.collectAsStateWithLifecycle()
    val arrierePlan by vm.arrierePlan.collectAsStateWithLifecycle()
    val notifOk by vm.notifOk.collectAsStateWithLifecycle()
    val progression by vm.progression.collectAsStateWithLifecycle()
    val bilanAnnee by vm.bilanAnnee.collectAsStateWithLifecycle()

    BackHandler(enabled = ecran != Ecran.JOUR) {
        vm.aller(
            when (ecran) {
                Ecran.SEANCE -> Ecran.SEANCES
                Ecran.PROGRESSION -> Ecran.SEANCES
                Ecran.HISTO -> vm.retourHisto
                Ecran.SOURCES -> Ecran.REGLAGES
                else -> Ecran.JOUR
            }
        )
    }

    Box(Modifier.fillMaxSize().fondAcier()) {
        // Accueil du premier lancement (ou revu depuis les Réglages), tant qu'Health Connect est présent.
        if (!Reglages.ACCUEIL_VU && etat != Etat.HealthConnectAbsent) {
            AccueilScreen(
                autorise = etat is Etat.Pret,
                onAutoriser = demanderAutorisation,
            ) {
                Reglages.accueilVu(true)
                vm.aller(Ecran.JOUR)
            }
        } else when (val e = etat) {
            Etat.Chargement -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Acier.Glace)
            }
            Etat.HealthConnectAbsent -> Message(
                tx("Health Connect introuvable", "Health Connect not found"),
                tx("Cette appli lit tes données dans Health Connect, intégré à Android 14 et plus. ", "This app reads your data from Health Connect, built into Android 14 and later. ") +
                    tx("Vérifie qu'il est activé dans les Paramètres du téléphone.", "Check that it's enabled in the phone's Settings."),
            )
            Etat.AutorisationRequise -> Message(
                tx("Autoriser la lecture", "Allow access"),
                tx("L'appli a besoin de lire dans Health Connect les données de ta montre, de ta balance ", "The app needs to read your watch, scale ") +
                    tx("et de ton téléphone. Coche tout et accepte l'accès à l'historique. Elle n'écrit rien ", "and phone data in Health Connect. Tick everything and allow access to past data. It writes nothing ") +
                    tx("et n'a aucun accès à Internet : rien ne sort du téléphone.", "and has no Internet access: nothing leaves the phone."),
                bouton = tx("Autoriser", "Allow") to demanderAutorisation,
            )
            is Etat.Erreur -> Message(tx("Lecture impossible", "Can't read data"), e.message, bouton = tx("Réessayer", "Try again") to vm::rafraichir)
            is Etat.Pret -> Column(Modifier.fillMaxSize()) {
                androidx.compose.runtime.SideEffect { Apprentissage.etat.value = e.demarrage }
                Column(
                    Modifier.weight(1f).verticalScroll(key(ecran) { rememberScrollState() })
                        .statusBarsPadding().padding(horizontal = 22.dp).padding(top = 22.dp, bottom = 12.dp),
                ) {
                    when (ecran) {
                        Ecran.JOUR -> JourScreen(
                            e.jour, e.majA, e.bilan, e.records, e.forme, e.sommeil, e.signaux, e.scoresNuit,
                            onTuile = { m -> vm.ouvrirHisto(m) },
                            onJour = { m, v, d -> vm.ouvrirHisto(m, v, d) },
                            onSeance = vm::ouvrirSeance,
                            onSynchro = vm::rafraichir,
                            onReglages = { vm.aller(Ecran.REGLAGES) },
                            onAnnee = vm::ouvrirBilanAnnee,
                            onPesee = vm::peseeModifiee,
                        )
                        Ecran.TENDANCES -> VersionComplete(tx("Tendances", "Trends")) {
                            TendancesScreen(e.tendances, e.activite, e.annuel, e.vo2, e.calories, e.scoresNuit, e.regularite, e.agePhysio, e.saison, e.tendancesMoment, periode, vm::choisirPeriode) { m ->
                                vm.ouvrirHisto(m, if (periode == Periode.SEMAINE) Vue.SEMAINE else Vue.MOIS)
                            }
                        }
                        Ecran.CROISEES -> VersionComplete(tx("Croisées", "Links")) {
                            CroiseesScreen(e.semaines, e.sommeilFc, e.nuits, e.semaineWeekend, e.activiteSommeil)
                        }
                        Ecran.SEANCES -> SeancesScreen(e.seances, e.zonesDerniere, vm::ouvrirSeance, vm::ouvrirProgression)
                        Ecran.PROGRESSION -> ProgressionScreen(progression, vm::utiliserFcMax) { vm.aller(Ecran.SEANCES) }
                        Ecran.HISTO -> histo?.let {
                            HistoriqueScreen(it, vm::changerVue, vm::decaler, vm::voirJour, vm.retourHisto) { vm.aller(vm.retourHisto) }
                        }
                        Ecran.SOURCES -> SourcesScreen(sources, onRelire = vm::relireSources) { vm.aller(Ecran.REGLAGES) }
                        Ecran.REGLAGES -> ReglagesScreen(
                            arrierePlan = arrierePlan,
                            onArrierePlan = demanderArrierePlan,
                            notifOk = notifOk,
                            onNotifications = demanderNotifications,
                            onEnregistrer = vm::enregistrerReglages,
                            onSources = vm::ouvrirSources,
                            onRestaure = vm::peseeModifiee,
                        ) { vm.aller(Ecran.JOUR) }
                        Ecran.SEANCE -> detail?.let {
                            SeanceDetailScreen(it, demanderDetailSeances, demanderTrace) { vm.aller(Ecran.SEANCES) }
                        }
                        Ecran.BILAN_ANNEE -> BilanAnneeScreen(bilanAnnee, e.vo2) { vm.aller(Ecran.JOUR) }
                        Ecran.COMPOSITION -> CompositionScreen(e.composition, e.jour.weightDelta30d) { vm.aller(Ecran.JOUR) }
                    }
                }
                BarreOnglets(ecran, vm.retourHisto, vm::aller)
            }
        }
    }
}

@Composable
private fun BarreOnglets(actuel: Ecran, retourHisto: Ecran, onChoix: (Ecran) -> Unit) {
    val forme = RoundedCornerShape(26.dp)
    Row(
        Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            .fillMaxWidth().clip(forme).background(Acier.Carte.copy(alpha = 0.92f))
            .border(1.dp, Acier.Bord, forme).padding(6.dp),
    ) {
        listOf(
            Triple(Ecran.JOUR, Picto.JOUR, tx("Jour", "Today")),
            Triple(Ecran.TENDANCES, Picto.TENDANCES, tx("Tendances", "Trends")),
            Triple(Ecran.CROISEES, Picto.CROISEES, tx("Croisées", "Links")),
            Triple(Ecran.SEANCES, Picto.SEANCES, tx("Séances", "Workouts")),
        ).forEach { (e, picto, nom) ->
            val choisi = actuel == e || (e == Ecran.JOUR && (actuel == Ecran.COMPOSITION || actuel == Ecran.SOURCES || actuel == Ecran.REGLAGES || actuel == Ecran.BILAN_ANNEE)) ||
                (actuel == Ecran.HISTO && e == retourHisto) ||
                (e == Ecran.SEANCES && (actuel == Ecran.SEANCE || actuel == Ecran.PROGRESSION))
            val couleur = if (choisi) Acier.Texte else Acier.GlaceDouce
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                    .background(if (choisi) Acier.Selection else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onChoix(e) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icone(picto, couleur)
                Text(nom, style = TextStyle(fontSize = 11.sp, color = couleur))
            }
        }
    }
}

@Composable
private fun Message(titre: String, texte: String, bouton: Pair<String, () -> Unit>? = null) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        EnTete("SANTÉ", titre)
        Spacer(Modifier.height(14.dp))
        Text(texte, style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = Acier.TexteDoux, textAlign = TextAlign.Start))
        if (bouton != null) {
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = bouton.second,
                colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(bouton.first, fontSize = 15.sp) }
        }
        Spacer(Modifier.height(12.dp))
        Petit(tx("Données lues sur le téléphone uniquement.", "Data read on this phone only."), taille = 11)
    }
}
