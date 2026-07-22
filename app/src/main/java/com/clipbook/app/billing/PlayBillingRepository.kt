package com.clipbook.app.billing

import android.app.Activity
import android.content.Context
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
import com.clipbook.core.model.Entitlement
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class PlayBillingRepository(
    context: Context,
) : BillingRepository, PurchasesUpdatedListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(BillingUiState())
    private var productDetails: ProductDetails? = null
    private var connectionStarted = false

    override val state: StateFlow<BillingUiState> = _state

    private val billingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
        .enableAutoServiceReconnection()
        .build()

    override fun startConnection() {
        if (billingClient.isReady || connectionStarted) return
        connectionStarted = true
        _state.update {
            it.copy(
                connectionState = BillingConnectionState.Connecting,
                entitlement = Entitlement.Unknown,
                message = null,
            )
        }
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    connectionStarted = false
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.update { it.copy(connectionState = BillingConnectionState.Connected) }
                        scope.launch {
                            queryProductDetails()
                            queryPurchases(PurchaseUiState.Restoring)
                        }
                    } else {
                        setUnavailable("구매 정보를 불러올 수 없습니다. 잠시 후 다시 시도해 주세요.")
                    }
                }

                override fun onBillingServiceDisconnected() {
                    connectionStarted = false
                    _state.update {
                        it.copy(
                            connectionState = BillingConnectionState.Disconnected,
                            entitlement = Entitlement.Unknown,
                            message = "구매 서비스 연결이 끊겼어요. 잠시 후 다시 시도해 주세요.",
                        )
                    }
                }
            },
        )
    }

    override fun launchPurchase(activity: Activity) {
        val details = productDetails
        if (!billingClient.isReady || details == null) {
            _state.update {
                it.copy(
                    purchaseState = PurchaseUiState.ProductUnavailable,
                    message = "구매 정보를 불러올 수 없습니다. 잠시 후 다시 시도해 주세요.",
                )
            }
            startConnection()
            return
        }

        _state.update {
            it.copy(
                purchaseState = PurchaseUiState.Purchasing,
                message = null,
            )
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(details.requiredOfferToken)
                        .build(),
                ),
            )
            .build()
        val result = billingClient.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(
                    purchaseState = PurchaseUiState.Error,
                    message = "구매 화면을 열 수 없어요. 잠시 후 다시 시도해 주세요.",
                )
            }
        }
    }

    override fun restorePurchases() {
        if (!billingClient.isReady) {
            startConnection()
            return
        }
        scope.launch {
            queryPurchases(PurchaseUiState.Restoring)
        }
    }

    override fun release() {
        billingClient.endConnection()
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?,
    ) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                scope.launch {
                    processPurchases(purchases.orEmpty())
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update {
                    it.copy(
                        purchaseState = PurchaseUiState.Cancelled,
                        message = "구매가 취소되었어요.",
                    )
                }
            }
            else -> {
                _state.update {
                    it.copy(
                        purchaseState = PurchaseUiState.Error,
                        message = "구매를 완료할 수 없어요. 잠시 후 다시 시도해 주세요.",
                    )
                }
            }
        }
    }

    private suspend fun queryProductDetails() {
        _state.update { it.copy(purchaseState = PurchaseUiState.QueryingProduct, message = null) }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(CLIPBOOK_PRO_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()
        val result = suspendCancellableCoroutine { continuation ->
            billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsResult ->
                continuation.resume(billingResult to productDetailsResult.productDetailsList)
            }
        }
        val billingResult = result.first
        val details = result.second.firstOrNull { it.productId == CLIPBOOK_PRO_PRODUCT_ID }
        productDetails = details
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && details != null) {
            _state.update {
                it.copy(
                    product = details.toProProduct(),
                    purchaseState = PurchaseUiState.Idle,
                    message = null,
                )
            }
        } else {
            _state.update {
                it.copy(
                    product = null,
                    purchaseState = PurchaseUiState.ProductUnavailable,
                    message = "구매 정보를 불러올 수 없습니다. 잠시 후 다시 시도해 주세요.",
                )
            }
        }
    }

    private suspend fun queryPurchases(nextState: PurchaseUiState) {
        _state.update { it.copy(purchaseState = nextState, message = null) }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val result = suspendCancellableCoroutine { continuation ->
            billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
                continuation.resume(billingResult to purchases)
            }
        }
        if (result.first.responseCode == BillingClient.BillingResponseCode.OK) {
            processPurchases(result.second)
        } else {
            _state.update {
                it.copy(
                    entitlement = Entitlement.Unknown,
                    purchaseState = PurchaseUiState.Error,
                    message = "구매 정보를 불러올 수 없습니다. 잠시 후 다시 시도해 주세요.",
                )
            }
        }
    }

    private suspend fun processPurchases(purchases: List<Purchase>) {
        val proPurchase = purchases.firstOrNull { purchase ->
            purchase.products.contains(CLIPBOOK_PRO_PRODUCT_ID)
        }
        when {
            proPurchase == null -> {
                _state.update {
                    it.copy(
                        entitlement = Entitlement.Free,
                        purchaseState = PurchaseUiState.Idle,
                        message = null,
                    )
                }
            }
            proPurchase.purchaseState == Purchase.PurchaseState.PENDING -> {
                _state.update {
                    it.copy(
                        entitlement = Entitlement.Pending,
                        purchaseState = PurchaseUiState.Pending,
                        message = "구매가 보류 중이에요. 결제가 완료되면 PRO가 적용됩니다.",
                    )
                }
            }
            proPurchase.purchaseState == Purchase.PurchaseState.PURCHASED -> {
                acknowledgeIfNeeded(proPurchase)
            }
            else -> {
                _state.update {
                    it.copy(
                        entitlement = Entitlement.Free,
                        purchaseState = PurchaseUiState.Idle,
                        message = null,
                    )
                }
            }
        }
    }

    private suspend fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) {
            grantPro()
            return
        }
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        val result = suspendCancellableCoroutine { continuation ->
            billingClient.acknowledgePurchase(params) { billingResult ->
                continuation.resume(billingResult)
            }
        }
        if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            grantPro()
        } else {
            _state.update {
                it.copy(
                    entitlement = Entitlement.Unknown,
                    purchaseState = PurchaseUiState.Error,
                    message = "구매 확인 처리에 실패했어요. 구매 복원을 다시 시도해 주세요.",
                )
            }
        }
    }

    private fun grantPro() {
        _state.update {
            it.copy(
                entitlement = Entitlement.Pro,
                purchaseState = PurchaseUiState.Purchased,
                message = "PRO가 적용되었어요.",
            )
        }
    }

    private fun setUnavailable(message: String) {
        _state.update {
            it.copy(
                connectionState = BillingConnectionState.Disconnected,
                entitlement = Entitlement.Unknown,
                purchaseState = PurchaseUiState.ProductUnavailable,
                message = message,
            )
        }
    }
}

private fun ProductDetails.toProProduct(): ProProduct {
    val offerDetails = oneTimePurchaseOfferDetailsList?.firstOrNull() ?: oneTimePurchaseOfferDetails
    return ProProduct(
        productId = productId,
        title = title,
        formattedPrice = offerDetails?.formattedPrice ?: "",
    )
}

private val ProductDetails.requiredOfferToken: String
    get() = oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
        ?: oneTimePurchaseOfferDetails?.offerToken
        ?: ""
