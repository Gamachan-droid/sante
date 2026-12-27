package fr.perso.sante.abonnement

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Version Play : abonnement mensuel « version complète » (Tendances et Croisées).
 *
 * Pas de serveur : l'appli demande à l'appli Play Store du téléphone si l'abonnement est actif.
 * Le dernier état connu est gardé, pour que l'appli marche aussi quand le Play Store ne répond pas
 * (mode avion, par exemple).
 *
 * Dans la Play Console : abonnement d'identifiant [PRODUIT], forfait de base mensuel,
 * et une offre « essai gratuit 7 jours » pour les nouveaux abonnés.
 */
object Abonnement {
    const val VERSION_LIBRE = false
    const val PRODUIT = "complet_mensuel"

    private val _statut = MutableStateFlow(Statut.INCONNU)
    val statut: StateFlow<Statut> = _statut.asStateFlow()
    private val _offre = MutableStateFlow<Offre?>(null)
    val offre: StateFlow<Offre?> = _offre.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var client: BillingClient? = null
    private var prefs: SharedPreferences? = null
    private var details: ProductDetails? = null
    private var jetonOffre: String? = null

    fun demarrer(context: Context) {
        if (client != null) return
        val app = context.applicationContext
        val p = app.getSharedPreferences("abonnement", Context.MODE_PRIVATE)
        prefs = p
        if (p.contains("actif")) _statut.value = if (p.getBoolean("actif", false)) Statut.ACTIF else Statut.INACTIF
        val c = BillingClient.newBuilder(app)
            .setListener { r, achats ->
                when (r.responseCode) {
                    BillingResponseCode.OK -> traiter(achats.orEmpty(), complet = false)
                    BillingResponseCode.ITEM_ALREADY_OWNED -> verifier()
                    BillingResponseCode.USER_CANCELED -> Unit
                    else -> _message.value = "Paiement interrompu (${r.responseCode}). Réessaie dans un instant."
                }
            }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
        client = c
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(r: BillingResult) {
                if (r.responseCode == BillingResponseCode.OK) {
                    verifier()
                    chargerOffre()
                } else {
                    injoignable()
                }
            }

            override fun onBillingServiceDisconnected() {
                // La reconnexion est automatique (enableAutoServiceReconnection).
            }
        })
    }

    /** Redemande l'état de l'abonnement au Play Store (au démarrage, à chaque retour dans l'appli, ou « Restaurer »). */
    fun verifier() {
        val c = client ?: return
        val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.SUBS).build()
        c.queryPurchasesAsync(params) { r, achats ->
            if (r.responseCode == BillingResponseCode.OK) traiter(achats, complet = true) else injoignable()
        }
    }

    fun acheter(activity: Activity) {
        val c = client
        val d = details
        val jeton = jetonOffre
        if (c == null || d == null || jeton == null) {
            _message.value = "Le Play Store ne répond pas encore. Réessaie dans un instant."
            chargerOffre()
            return
        }
        _message.value = null
        val produit = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(d)
            .setOfferToken(jeton)
            .build()
        c.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(produit)).build())
    }

    /** Ouvre la page de l'abonnement dans le Play Store (résilier, changer de moyen de paiement). */
    fun gerer(context: Context) {
        val uri = Uri.parse(
            "https://play.google.com/store/account/subscriptions?sku=$PRODUIT&package=${context.packageName}"
        )
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            _message.value = "Ouvre le Play Store, puis Paiements et abonnements."
        }
    }

    private fun chargerOffre() {
        val c = client ?: return
        val produit = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PRODUIT)
            .setProductType(ProductType.SUBS)
            .build()
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(produit)).build()
        c.queryProductDetailsAsync(params) { r, resultat ->
            if (r.responseCode != BillingResponseCode.OK) return@queryProductDetailsAsync
            val d = resultat.productDetailsList.firstOrNull() ?: return@queryProductDetailsAsync
            val offres = d.subscriptionOfferDetails.orEmpty()
            // Google ne renvoie l'offre d'essai qu'aux personnes qui y ont droit : on la prend si elle est là.
            val choisie = offres.firstOrNull { o -> o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }
                ?: offres.firstOrNull()
                ?: return@queryProductDetailsAsync
            val phases = choisie.pricingPhases.pricingPhaseList
            val payante = phases.lastOrNull { it.priceAmountMicros > 0L } ?: phases.lastOrNull() ?: return@queryProductDetailsAsync
            val essai = phases.firstOrNull { it.priceAmountMicros == 0L }?.billingPeriod?.let(::jours)
            details = d
            jetonOffre = choisie.offerToken
            _offre.value = Offre(payante.formattedPrice, essai)
        }
    }

    private fun traiter(achats: List<Purchase>, complet: Boolean) {
        val miens = achats.filter { PRODUIT in it.products }
        val payes = miens.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        // Un abonnement non confirmé dans les 3 jours est remboursé automatiquement par Google.
        payes.filter { !it.isAcknowledged }.forEach { achat ->
            client?.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(achat.purchaseToken).build()
            ) { }
        }
        when {
            payes.isNotEmpty() -> enregistrer(true)
            complet -> enregistrer(false)
        }
        if (miens.any { it.purchaseState == Purchase.PurchaseState.PENDING }) {
            _message.value = "Paiement en attente de validation par Google Play."
        }
    }

    private fun enregistrer(actif: Boolean) {
        _statut.value = if (actif) Statut.ACTIF else Statut.INACTIF
        prefs?.edit()?.putBoolean("actif", actif)?.apply()
        if (actif) _message.value = null
    }

    /** Play Store indisponible : on garde le dernier état connu, sinon on considère l'abonnement inactif. */
    private fun injoignable() {
        if (_statut.value == Statut.INCONNU) _statut.value = Statut.INACTIF
    }

    /** « P7D », « P1W », « P1M » → nombre de jours. */
    private fun jours(periode: String): Int? = runCatching {
        val p = java.time.Period.parse(periode)
        p.years * 365 + p.months * 30 + p.days
    }.getOrNull()
}
