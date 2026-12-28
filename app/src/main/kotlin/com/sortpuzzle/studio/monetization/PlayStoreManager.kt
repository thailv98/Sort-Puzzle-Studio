package com.sortpuzzle.studio.monetization

import android.app.Activity
import android.content.Context
import android.util.Base64
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.sortpuzzle.studio.data.Entitlements
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Google Play Billing for the one-time Premium product.
 *
 * @param onEntitlements receives the full set of owned products after every successful sync, so
 * refunds revoke access just as purchases grant it.
 */
class PlayStoreManager(
    context: Context,
    private val config: StoreConfig,
    private val scope: CoroutineScope,
    private val onEntitlements: suspend (Entitlements) -> Unit,
) : StoreManager {

    override val state = MutableStateFlow<StoreState>(StoreState.Connecting)
    private val messageChannel = Channel<StoreMessage>(Channel.BUFFERED)
    override val messages = messageChannel.receiveAsFlow()

    private var products: Map<String, ProductDetails> = emptyMap()
    private var connecting = false
    private val syncLock = Mutex()

    private val client = BillingClient.newBuilder(context)
        .setListener(::onPurchasesUpdated)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    override fun refresh() = connected { sync() }

    override fun restore() {
        connected {
            val owned = syncPurchases()
            messageChannel.send(
                when {
                    owned == null -> StoreMessage.FAILED
                    owned.isEmpty() -> StoreMessage.NOTHING_TO_RESTORE
                    else -> StoreMessage.RESTORED
                },
            )
        }
    }

    private fun connected(action: suspend () -> Unit) {
        if (client.isReady) {
            scope.launch { action() }
            return
        }
        if (connecting) return
        connecting = true
        if (state.value !is StoreState.Ready) state.value = StoreState.Connecting
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                if (result.responseCode == BillingResponseCode.OK) {
                    scope.launch { action() }
                } else {
                    Log.i(TAG, "Billing unavailable: ${result.debugMessage}")
                    state.value = StoreState.Unavailable
                }
            }

            override fun onBillingServiceDisconnected() {
                connecting = false
            }
        })
    }

    private suspend fun sync() {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            config.productIds.map {
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(it)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            },
        ).build()
        products = client.queryProductDetails(params).productDetailsList.orEmpty().associateBy { it.productId }
        val offers = config.productIds.mapNotNull { id ->
            products[id]?.oneTimePurchaseOfferDetails?.let { StoreProduct(id, it.formattedPrice) }
        }
        state.value = if (offers.isEmpty()) StoreState.Unavailable else StoreState.Ready(offers)
        syncPurchases()
    }

    /** Returns the owned product IDs, or null when Google Play could not answer. */
    private suspend fun syncPurchases(): Set<String>? = syncLock.withLock {
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        val result = client.queryPurchasesAsync(params)
        // Without an answer the stored entitlements stay in force; being offline must not lock anyone out.
        if (result.billingResult.responseCode != BillingResponseCode.OK) return null
        val valid = result.purchasesList.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED && isAuthentic(it) }
        val owned = valid.flatMap { it.products }.toSet()
        onEntitlements(config.entitlementsFor(owned))
        // Google refunds purchases that are not acknowledged within three days; failures retry on the next sync.
        valid.filterNot { it.isAcknowledged }.forEach {
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(it.purchaseToken).build())
        }
        owned
    }

    override fun buy(activity: Activity, productId: String) {
        val details = products[productId]
        if (details == null) {
            messageChannel.trySend(StoreMessage.FAILED)
            return
        }
        val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()),
        ).build()
        val result = client.launchBillingFlow(activity, params)
        if (result.responseCode != BillingResponseCode.OK) onPurchasesUpdated(result, null)
    }

    private fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        scope.launch {
            when (result.responseCode) {
                BillingResponseCode.OK -> {
                    syncPurchases()
                    val pending = purchases.orEmpty().any { it.purchaseState == Purchase.PurchaseState.PENDING }
                    messageChannel.send(if (pending) StoreMessage.PENDING else StoreMessage.PURCHASED)
                }
                BillingResponseCode.ITEM_ALREADY_OWNED -> {
                    syncPurchases()
                    messageChannel.send(StoreMessage.RESTORED)
                }
                BillingResponseCode.USER_CANCELED -> Unit
                else -> {
                    Log.w(TAG, "Purchase failed: ${result.debugMessage}")
                    messageChannel.send(StoreMessage.FAILED)
                }
            }
        }
    }

    private fun isAuthentic(purchase: Purchase): Boolean =
        config.licenseKey.isBlank() || PurchaseVerifier.verify(config.licenseKey, purchase.originalJson, purchase.signature)

    private companion object {
        const val TAG = "Store"
    }
}

/** Checks Google Play's signature locally. A server-side check would be stronger but needs a backend. */
internal object PurchaseVerifier {
    fun verify(base64Key: String, signedData: String, signature: String): Boolean = try {
        val key: PublicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(Base64.decode(base64Key, Base64.DEFAULT)))
        Signature.getInstance("SHA1withRSA").run {
            initVerify(key)
            update(signedData.toByteArray())
            verify(Base64.decode(signature, Base64.DEFAULT))
        }
    } catch (e: GeneralSecurityException) {
        false
    } catch (e: IllegalArgumentException) {
        false
    }
}
