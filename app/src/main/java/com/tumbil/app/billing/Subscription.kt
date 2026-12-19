package com.tumbil.app.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.tumbil.app.BuildConfig
import com.tumbil.app.data.DeviceSettings
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

/**
 * The Tumbil Pro subscription through Google Play.
 *
 * Only the Play build enables billing; the GitHub build reports that there
 * is nothing to manage. Prices and plans live in the Play Console.
 */
class Subscription(private val context: Context, private val settings: DeviceSettings) {

    /** True when this build sells through Google Play. */
    fun isAvailable(): Boolean = BuildConfig.ENABLE_BILLING

    /** True when Pro conveniences are unlocked (always in the sideloaded build). */
    fun isPro(now: Instant = Clock.System.now()): Boolean =
        !BuildConfig.ENABLE_BILLING || (settings.proUntil()?.let { it > now } ?: false)

    /** Days left of Pro, or null when not subscribed. */
    fun proDaysLeft(now: Instant = Clock.System.now()): Long? =
        settings.proUntil()?.let { until -> (until - now).inWholeDays.takeIf { it >= 0 } }

    /** Opens the Play subscription management page. */
    fun manage() {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/account/subscriptions"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /**
     * Starts the subscription flow for [productId] and reports a short message.
     *
     * Does nothing but report when this build or the device cannot bill.
     */
    fun subscribe(activity: Activity, productId: String = PRO_MONTHLY, report: (String) -> Unit) {
        if (!isAvailable()) {
            report("Subscriptions are only sold on Google Play")
            return
        }
        lateinit var client: BillingClient
        client = BillingClient.newBuilder(activity)
            .setListener { result: BillingResult, purchases: List<Purchase>? ->
                if (result.responseCode != BillingClient.BillingResponseCode.OK || purchases == null) return@setListener
                purchases.forEach { purchase ->
                    if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return@forEach
                    if (purchase.isAcknowledged) {
                        report("Subscribed")
                        return@forEach
                    }
                    val params = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    client.acknowledgePurchase(params) { acknowledged ->
                        if (acknowledged.responseCode == BillingClient.BillingResponseCode.OK) {
                            settings.saveProUntil(Clock.System.now() + 30.days)
                            report("Subscribed")
                        } else {
                            report("Could not finish the purchase (${acknowledged.responseCode})")
                        }
                    }
                }
            }
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
            )
            .build()

        client.startConnection(object : BillingClientStateListener {
            override fun onBillingServiceDisconnected() = Unit

            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                    report("Google Play is not available (${result.responseCode})")
                    return
                }
                val query = QueryProductDetailsParams.newBuilder()
                    .setProductList(
                        listOf(
                            QueryProductDetailsParams.Product.newBuilder()
                                .setProductId(productId)
                                .setProductType(BillingClient.ProductType.SUBS)
                                .build(),
                        ),
                    )
                    .build()
                client.queryProductDetailsAsync(query) { queryResult: BillingResult, details ->
                    val product = details.productDetailsList.firstOrNull()
                    if (queryResult.responseCode != BillingClient.BillingResponseCode.OK || product == null) {
                        report("This subscription is not set up yet")
                        return@queryProductDetailsAsync
                    }
                    val params = BillingFlowParams.newBuilder()
                        .setProductDetailsParamsList(
                            listOf(
                                BillingFlowParams.ProductDetailsParams.newBuilder()
                                    .setProductDetails(product)
                                    .apply {
                                        product.subscriptionOfferDetails?.firstOrNull()?.let {
                                            setOfferToken(it.offerToken)
                                        }
                                    }
                                    .build(),
                            ),
                        )
                        .build()
                    client.launchBillingFlow(activity, params)
                }
            }
        })
    }

    companion object {
        /** Monthly Pro product id. */
        const val PRO_MONTHLY = "tumbil_pro_monthly"

        /** Yearly Pro product id. */
        const val PRO_YEARLY = "tumbil_pro_yearly"
    }
}
