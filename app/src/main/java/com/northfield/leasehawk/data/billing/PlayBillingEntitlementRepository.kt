package com.northfield.leasehawk.data.billing

import android.app.Activity
import android.content.Context
import com.northfield.leasehawk.BuildConfig
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.northfield.leasehawk.data.prefs.PreferencesRepository
import com.northfield.leasehawk.domain.AppTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

object LeaseHawkProducts {
    const val PRO_MONTHLY = "leasehawk_pro_monthly"
    const val PRO_YEARLY = "leasehawk_pro_yearly"
    const val PRO_LIFETIME = "leasehawk_pro_lifetime"
}

data class BillingPlanOffer(
    val productId: String,
    val title: String,
    val fallbackPrice: String,
    val liveFormattedPrice: String?,
    val cadenceLabel: String,
    val isBestValue: Boolean,
    val isOneTime: Boolean,
) {
    val displayPrice: String get() = liveFormattedPrice ?: fallbackPrice
}

data class BillingUiState(
    val isBillingConnected: Boolean = false,
    val hasLivePlayPurchase: Boolean = false,
    val hasPendingPurchase: Boolean = false,
    val activeProductId: String? = null,
    val statusMessage: String? = null,
    val offers: List<BillingPlanOffer> = defaultOffers(),
) {
    companion object {
        fun defaultOffers(): List<BillingPlanOffer> = listOf(
            BillingPlanOffer(
                productId = LeaseHawkProducts.PRO_YEARLY,
                title = "Pro Annual",
                fallbackPrice = "$29.99",
                liveFormattedPrice = null,
                cadenceLabel = "/ year · Best Value",
                isBestValue = true,
                isOneTime = false,
            ),
            BillingPlanOffer(
                productId = LeaseHawkProducts.PRO_MONTHLY,
                title = "Pro Monthly",
                fallbackPrice = "$4.99",
                liveFormattedPrice = null,
                cadenceLabel = "/ month",
                isBestValue = false,
                isOneTime = false,
            ),
            BillingPlanOffer(
                productId = LeaseHawkProducts.PRO_LIFETIME,
                title = "Pro Lifetime",
                fallbackPrice = "$49.99",
                liveFormattedPrice = null,
                cadenceLabel = "one-time unlock",
                isBestValue = false,
                isOneTime = true,
            ),
        )
    }
}

interface EntitlementRepository {
    val billingState: StateFlow<BillingUiState>
    val currentTier: Flow<AppTier>
    val proPreviewEnabled: Flow<Boolean>

    fun startConnection()
    fun refreshEntitlements()
    fun launchPurchase(activity: Activity, productId: String)
    fun restorePurchases()
    suspend fun setProPreviewEnabled(enabled: Boolean)
    fun clearStatusMessage()
}

class PlayBillingEntitlementRepository(
    context: Context,
    private val preferencesRepository: PreferencesRepository,
) : EntitlementRepository, PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _billingState = MutableStateFlow(BillingUiState())
    override val billingState: StateFlow<BillingUiState> = _billingState.asStateFlow()

    private val productDetailsCache = mutableMapOf<String, ProductDetails>()

    override val proPreviewEnabled: Flow<Boolean> = combine(
        preferencesRepository.observePreferences(),
        _billingState,
    ) { prefs, _ -> BuildConfig.DEBUG && prefs.proPreviewEnabled }

    override val currentTier: Flow<AppTier> = combine(
        _billingState,
        preferencesRepository.observePreferences(),
    ) { billing, prefs ->
        val debugPreview = BuildConfig.DEBUG && prefs.proPreviewEnabled
        if (billing.hasLivePlayPurchase || debugPreview) AppTier.PRO else AppTier.FREE
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enableAutoServiceReconnection()
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
        .build()

    override fun startConnection() {
        if (billingClient.isReady) {
            queryCatalogAndPurchases()
            return
        }
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _billingState.update { it.copy(isBillingConnected = true) }
                        queryCatalogAndPurchases()
                    } else {
                        _billingState.update {
                            it.copy(
                                isBillingConnected = false,
                                statusMessage = "Google Play Billing unavailable offline (${result.debugMessage}).",
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _billingState.update { it.copy(isBillingConnected = false) }
                }
            },
        )
    }

    override fun refreshEntitlements() {
        if (billingClient.isReady) {
            queryPurchases()
        } else {
            startConnection()
        }
    }

    override fun restorePurchases() {
        _billingState.update { it.copy(statusMessage = "Checking Google Play purchase history...") }
        refreshEntitlements()
    }

    override fun launchPurchase(activity: Activity, productId: String) {
        if (!billingClient.isReady) {
            _billingState.update {
                it.copy(statusMessage = "Connecting to Google Play Store... please retry in a moment.")
            }
            startConnection()
            return
        }
        val details = productDetailsCache[productId]
        if (details == null) {
            _billingState.update {
                it.copy(statusMessage = "Offer details not loaded yet for $productId. Refreshing catalog...")
            }
            queryCatalogAndPurchases()
            return
        }

        val paramsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        if (details.productType == BillingClient.ProductType.SUBS) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken.isNullOrBlank()) {
                _billingState.update { it.copy(statusMessage = "No active subscription offer found.") }
                return
            }
            paramsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(paramsBuilder.build()))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _billingState.update {
                it.copy(statusMessage = "Checkout cancelled or unavailable (${result.debugMessage}).")
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                handlePurchaseList(purchases.orEmpty())
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingState.update { it.copy(statusMessage = "Purchase cancelled.") }
            }
            else -> {
                _billingState.update {
                    it.copy(statusMessage = "Play Billing error: ${billingResult.debugMessage}")
                }
            }
        }
    }

    override suspend fun setProPreviewEnabled(enabled: Boolean) {
        preferencesRepository.setProPreviewEnabled(enabled)
    }

    override fun clearStatusMessage() {
        _billingState.update { it.copy(statusMessage = null) }
    }

    private fun queryCatalogAndPurchases() {
        querySubsDetails()
        queryInAppDetails()
        queryPurchases()
    }

    private fun querySubsDetails() {
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(LeaseHawkProducts.PRO_MONTHLY)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(LeaseHawkProducts.PRO_YEARLY)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                ),
            )
            .build()

        billingClient.queryProductDetailsAsync(subsParams) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                detailsResult.productDetailsList.forEach { details ->
                    productDetailsCache[details.productId] = details
                    val formatted = details.subscriptionOfferDetails
                        ?.firstOrNull()
                        ?.pricingPhases
                        ?.pricingPhaseList
                        ?.firstOrNull()
                        ?.formattedPrice
                    updateOfferPrice(details.productId, formatted)
                }
            }
        }
    }

    private fun queryInAppDetails() {
        val inAppParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(LeaseHawkProducts.PRO_LIFETIME)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()

        billingClient.queryProductDetailsAsync(inAppParams) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                detailsResult.productDetailsList.forEach { details ->
                    productDetailsCache[details.productId] = details
                    val formatted = details.oneTimePurchaseOfferDetails?.formattedPrice
                    updateOfferPrice(details.productId, formatted)
                }
            }
        }
    }

    private fun updateOfferPrice(productId: String, formattedPrice: String?) {
        if (formattedPrice.isNullOrBlank()) return
        _billingState.update { state ->
            state.copy(
                offers = state.offers.map { offer ->
                    if (offer.productId == productId) offer.copy(liveFormattedPrice = formattedPrice) else offer
                },
            )
        }
    }

    private fun queryPurchases() {
        val collected = mutableListOf<Purchase>()
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
        ) { subsResult, subsPurchases ->
            val subsOk = subsResult.responseCode == BillingClient.BillingResponseCode.OK
            if (subsOk) {
                collected += subsPurchases
            }
            billingClient.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build(),
            ) { inAppResult, inAppPurchases ->
                val inAppOk = inAppResult.responseCode == BillingClient.BillingResponseCode.OK
                if (inAppOk) {
                    collected += inAppPurchases
                }
                if (subsOk && inAppOk) {
                    handlePurchaseList(collected)
                }
            }
        }
    }

    private fun handlePurchaseList(purchases: List<Purchase>) {
        var hasPurchased = false
        var hasPending = false
        var activeProduct: String? = null

        for (purchase in purchases) {
            val matchesPro = purchase.products.any {
                it == LeaseHawkProducts.PRO_MONTHLY ||
                    it == LeaseHawkProducts.PRO_YEARLY ||
                    it == LeaseHawkProducts.PRO_LIFETIME
            }
            if (!matchesPro) continue

            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    hasPurchased = true
                    activeProduct = purchase.products.firstOrNull()
                    if (!purchase.isAcknowledged) {
                        val ackParams = AcknowledgePurchaseParams.newBuilder()
                            .setPurchaseToken(purchase.purchaseToken)
                            .build()
                        scope.launch {
                            billingClient.acknowledgePurchase(ackParams) { /* acknowledged */ }
                        }
                    }
                }
                Purchase.PurchaseState.PENDING -> {
                    hasPending = true
                }
            }
        }

        _billingState.update { state ->
            state.copy(
                hasLivePlayPurchase = hasPurchased,
                hasPendingPurchase = hasPending,
                activeProductId = activeProduct,
                statusMessage = when {
                    hasPending -> "Purchase is pending approval. Pro unlocks automatically once cleared."
                    hasPurchased -> "LeaseHawk Pro active via Google Play."
                    else -> state.statusMessage
                },
            )
        }
    }
}
