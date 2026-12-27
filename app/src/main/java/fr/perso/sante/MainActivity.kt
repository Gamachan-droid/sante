package fr.perso.sante

import android.Manifest
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.health.connect.client.PermissionController
import fr.perso.sante.data.HealthRepository
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.SanteApp
import fr.perso.sante.ui.SanteViewModel
import fr.perso.sante.ui.theme.SanteTheme
import fr.perso.sante.widget.WidgetWorker

class MainActivity : ComponentActivity() {

    private val vm: SanteViewModel by viewModels()

    private val autorisation = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { vm.rafraichir(); vm.rechargerSeance() }

    /** Accord Health Connect pour le tracé GPS d'une seule séance. */
    private val trace = registerForActivityResult(
        androidx.health.connect.client.contracts.ExerciseRouteRequestContract()
    ) { vm.recevoirTrace(it) }

    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.majNotifications()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Reglages.charger(this)
        fr.perso.sante.ui.Journal.charger(this)
        fr.perso.sante.data.PeseesManuelles.charger(this)
        fr.perso.sante.data.PeseesImportees.charger(this)
        fr.perso.sante.data.HistoriqueImporte.charger(this)
        WidgetWorker.planifier(this)
        fr.perso.sante.abonnement.Abonnement.demarrer(this)
        setContent {
            SanteTheme {
                SanteApp(
                    vm,
                    demanderAutorisation = { autorisation.launch(HealthRepository.PERMISSIONS_DEMANDEES) },
                    demanderNotifications = { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    demanderDetailSeances = { autorisation.launch(HealthRepository.PERMISSIONS_SEANCE) },
                    demanderTrace = { id -> trace.launch(id) },
                    demanderArrierePlan = {
                        autorisation.launch(HealthRepository.PERMISSIONS_DEMANDEES + HealthRepository.BACKGROUND_PERMISSION)
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Relit Health Connect à chaque retour dans l'appli (après une synchro Gadgetbridge, par exemple).
        vm.auRetour()
        fr.perso.sante.abonnement.Abonnement.verifier()
    }
}
