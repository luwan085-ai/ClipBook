package com.clipbook.app.billing

import android.app.Activity
import com.clipbook.core.model.Entitlement
import kotlinx.coroutines.flow.StateFlow

const val CLIPBOOK_PRO_PRODUCT_ID = "clipbook_pro_lifetime"

interface BillingRepository {
    val state: StateFlow<BillingUiState>

    fun startConnection()
    fun launchPurchase(activity: Activity)
    fun restorePurchases()
    fun release()
}

data class BillingUiState(
    val connectionState: BillingConnectionState = BillingConnectionState.Disconnected,
    val entitlement: Entitlement = Entitlement.Unknown,
    val product: ProProduct? = null,
    val purchaseState: PurchaseUiState = PurchaseUiState.Idle,
    val message: String? = null,
)

data class ProProduct(
    val productId: String,
    val title: String,
    val formattedPrice: String,
)

enum class BillingConnectionState {
    Disconnected,
    Connecting,
    Connected,
}

enum class PurchaseUiState {
    Idle,
    QueryingProduct,
    ProductUnavailable,
    Purchasing,
    Restoring,
    Purchased,
    Pending,
    Cancelled,
    Error,
}
