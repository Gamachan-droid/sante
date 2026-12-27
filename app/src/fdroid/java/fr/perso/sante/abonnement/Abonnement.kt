package fr.perso.sante.abonnement

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Version F-Droid : tout est débloqué, aucune bibliothèque Google.
 * Même interface que la version Play, pour que le reste du code ne fasse aucune différence.
 */
object Abonnement {
    const val VERSION_LIBRE = true

    val statut: StateFlow<Statut> = MutableStateFlow(Statut.ACTIF).asStateFlow()
    val offre: StateFlow<Offre?> = MutableStateFlow<Offre?>(null).asStateFlow()
    val message: StateFlow<String?> = MutableStateFlow<String?>(null).asStateFlow()

    fun demarrer(context: Context) {}
    fun verifier() {}
    fun acheter(activity: Activity) {}
    fun gerer(context: Context) {}
}
