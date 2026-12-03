package com.example.photoeditor.core.ads.billing

import android.app.Activity
import android.content.Context
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.AcknowledgePurchaseResponseListener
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
import com.example.photoeditor.core.ads.utils.ITag
import com.example.photoeditor.core.ads.preference.SharedPrefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

class BillingManager(
    private val context: Context,
    private val prefs: SharedPrefs,
) : ITag {

    private var billingClient: BillingClient? = null
    private var weekly = ""
    private var weeklyFirst = ""
    private var monthly = ""
    private var yearly = ""
    var isPurchased = prefs.isPurchased
    private val _isPurchasedFlow = MutableStateFlow(prefs.isPurchased)
    val isPurchasedFlow: StateFlow<Boolean> = _isPurchasedFlow.asStateFlow()

    var isBpClientReady = false
    var weeklyDetails: ProductDetails? = null
    var weeklyFirstDetail: ProductDetails? = null
    var monthlyDetails: ProductDetails? = null
    var yearlyDetails: ProductDetails? = null

    fun updatePurchaseStatus(active: Boolean) {
        isPurchased = active
        prefs.isPurchased = active
        _isPurchasedFlow.value = active
    }

    var onPurchaseCompleted: ((Purchase) -> Unit)? = null
    var onProductsReady: (() -> Unit)? = null

    var onPurchaseCheckComplete: ((Boolean) -> Unit)? = null
    var onSubscriptionSync: ((SubscriptionSyncData) -> Unit)? = null

    private var latestActivePurchase: Purchase? = null

    data class SubscriptionSyncData(
        val isActive: Boolean,
        val purchaseToken: String = "",
        val orderId: String = "",
        val productId: String = "",
        val hasFreeTrial: Boolean = false,
        val trialEndTimeMillis: Long = 0L,
        val freeTrialTokens: Int = 100,
        val planTokens: Int = 0
    )

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, list ->
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && list != null) {
            for (purchase in list) {
                handlePurchase(purchase)
            }
        } else {
            try {
                if (billingResult.debugMessage.isNotEmpty())
                    Timber.tag("_inApp").d(billingResult.debugMessage)

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private val billingClientStateListener: BillingClientStateListener =
        object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    isBpClientReady = true
                    checkPurchases()
                    subscriptionsDetails()
                }
            }

            override fun onBillingServiceDisconnected() {}
        }

    val pendingPurchasesParams = PendingPurchasesParams.newBuilder()
        .enableOneTimeProducts()
        .enablePrepaidPlans()
        .build()

    fun setupBillingClient() {
        weekly = "" // add your playconcole billing keys here
        weeklyFirst = "" // add your playconcole billing keys here
        monthly = "" // add your playconcole billing keys here
        yearly = "" // add your playconcole billing keys here
        billingClient = BillingClient.newBuilder(context)
            .setListener(purchasesUpdatedListener)
            .enablePendingPurchases(pendingPurchasesParams)
            .build()
        billingClient?.let {
            if (!it.isReady) {
                it.startConnection(billingClientStateListener)
            }
        }
    }

    suspend fun waitForBillingReady(timeoutMillis: Long = 5000): Boolean {
        return withTimeoutOrNull(timeoutMillis.milliseconds) {
            while (!isBpClientReady) {
                delay(100.milliseconds)
            }
            true
        } ?: false
    }

    fun launchBillingFlow(activity: Activity, productDetails: ProductDetails) {
        val billingFlowParams = if (productDetails.productType == BillingClient.ProductType.SUBS) {
            val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken == null) {
                Toast.makeText(activity, "Offer token missing!", Toast.LENGTH_SHORT).show()
                return
            }

            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams.newBuilder()
                            .setProductDetails(productDetails)
                            .setOfferToken(offerToken)
                            .build()
                    )
                )
                .build()
        } else {

            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams.newBuilder()
                            .setProductDetails(productDetails)
                            .build()
                    )
                )
                .build()
        }

        val responseCode = billingClient?.launchBillingFlow(activity, billingFlowParams)?.responseCode
        when (responseCode) {
            BillingClient.BillingResponseCode.OK -> Timber.tag("_inApp").d("Billing flow launched")
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> {
                Toast.makeText(activity, "Billing Unavailable!", Toast.LENGTH_SHORT).show()
            }
            else -> {
                Toast.makeText(activity, "Something went wrong!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun subscriptionsDetails() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(weekly)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(weeklyFirst)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(monthly)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(yearly)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )

        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()

        billingClient?.queryProductDetailsAsync(params
        ) { billingResult, queryProductDetailsResult ->
            val productDetailsList = queryProductDetailsResult.productDetailsList ?: emptyList()

            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                Timber.tag("_inApp").d("Query result size: ${productDetailsList.size}")
                productDetailsList.forEach {
                    Timber.tag("_inApp").d("Found product: ${it.productId}")
                }

                for (pd in productDetailsList) {
                    when (pd.productId) {
                        weekly -> {
                            weeklyDetails = pd
                            Timber.tag("_inApp").d("weekly subscription found")
                        }

                        weeklyFirst -> {
                            weeklyFirstDetail = pd
                            Timber.tag("_inApp").d("weekly First flow subscription found")
                        }

                        monthly -> {
                            monthlyDetails = pd
                            Timber.tag("_inApp").d("monthly subscription found")
                        }

                        yearly -> {
                            yearlyDetails = pd
                            Timber.tag("_inApp").d("Yearly subscription found")
                        }

                        else -> {
                            Timber.tag("_inApp").w("Unexpected productId: ${pd.productId}")
                        }
                    }
                }
                onProductsReady?.invoke()
                latestActivePurchase?.let { emitSubscriptionSync(it) }
            } else {
                Timber.tag("_inApp")
                    .e("Product details query failed: ${billingResult.debugMessage}")
            }
        }
    }

    private fun checkPurchases() {
        var foundPurchase = false

        billingClient?.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        ) { billingResult: BillingResult?, subList: List<Purchase> ->

            if (billingResult?.responseCode == BillingClient.BillingResponseCode.OK) {
                var activePurchase: Purchase? = null
                for (purchase in subList) {
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                        (purchase.products.contains(weekly) || purchase.products.contains(weeklyFirst) || purchase.products.contains(monthly) || purchase.products.contains(yearly))
                    ) {
                        foundPurchase = true
                        activePurchase = purchase
                        Timber.tag("_inApp").d("Subscription purchase found (${purchase.products.firstOrNull()})")
                        break
                    }
                }

                latestActivePurchase = activePurchase
                if (!foundPurchase) {
                    Timber.tag("_inApp").d("No active purchases found")
                    onSubscriptionSync?.invoke(SubscriptionSyncData(isActive = false))
                } else if (activePurchase != null) {
                    emitSubscriptionSync(activePurchase)
                }
                updatePurchaseStatus(foundPurchase)
            }
            onPurchaseCheckComplete?.invoke(isPurchased)
        }
    }

    private fun emitSubscriptionSync(purchase: Purchase) {
        val productId = purchase.products.firstOrNull().orEmpty()
        val matchingDetails = when (productId) {
            weekly -> weeklyDetails
            weeklyFirst -> weeklyFirstDetail
            monthly -> monthlyDetails
            yearly -> yearlyDetails
            else -> null
        }

        val planTokens = when (productId) {
            weekly, weeklyFirst -> prefs.weeklyTokens.toInt()
            monthly -> prefs.monthlyTokens.toInt()
            yearly -> prefs.yearlyTokens.toInt()
            else -> 0
        }

        val trialPhase = matchingDetails?.subscriptionOfferDetails
            ?.firstOrNull { offer -> offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L } }
            ?.pricingPhases?.pricingPhaseList
            ?.firstOrNull { it.priceAmountMicros == 0L }

        val trialDurationMillis = parseIsoDurationMillis(trialPhase?.billingPeriod)
        val hasFreeTrial = trialDurationMillis > 0L
        val trialEndTimeMillis = if (hasFreeTrial) purchase.purchaseTime + trialDurationMillis else 0L

        onSubscriptionSync?.invoke(
            SubscriptionSyncData(
                isActive = true,
                purchaseToken = purchase.purchaseToken,
                orderId = purchase.orderId.orEmpty(),
                productId = productId,
                hasFreeTrial = hasFreeTrial,
                trialEndTimeMillis = trialEndTimeMillis,
                freeTrialTokens = prefs.freeTrialTokens.toInt(),
                planTokens = planTokens
            )
        )
    }

    private fun parseIsoDurationMillis(period: String?): Long {
        if (period.isNullOrBlank()) return 0L
        val dayMs = 24L * 60L * 60L * 1000L
        return when {
            period.endsWith("D") -> (period.removePrefix("P").removeSuffix("D").toLongOrNull() ?: 0L) * dayMs
            period.endsWith("W") -> (period.removePrefix("P").removeSuffix("W").toLongOrNull() ?: 0L) * 7L * dayMs
            period.endsWith("M") -> (period.removePrefix("P").removeSuffix("M").toLongOrNull() ?: 0L) * 30L * dayMs
            period.endsWith("Y") -> (period.removePrefix("P").removeSuffix("Y").toLongOrNull() ?: 0L) * 365L * dayMs
            else -> 0L
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
            if (!purchase.isAcknowledged) {
                val acknowledgePurchaseParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                val acknowledgePurchaseResponseListener =
                    AcknowledgePurchaseResponseListener { billingResult: BillingResult ->
                        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            checkPurchases()
                            onPurchaseCompleted?.invoke(purchase)

                        }
                    }
                billingClient?.acknowledgePurchase(
                    acknowledgePurchaseParams,
                    acknowledgePurchaseResponseListener
                )
            } else {
                checkPurchases()
                onPurchaseCompleted?.invoke(purchase)
            }
        }
    }
}
