package fr.perso.sante.abonnement

/** Où en est l'abonnement « version complète ». */
enum class Statut { INCONNU, ACTIF, INACTIF }

/** Offre proposée par Google Play : prix mensuel déjà formaté (« 1,49 € ») et durée de l'essai gratuit s'il y en a un. */
data class Offre(val prix: String, val essaiJours: Int?)
