package com.clipbook.app.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.clipbook.app.BuildConfig
import com.clipbook.app.billing.BillingConnectionState
import com.clipbook.app.billing.BillingUiState
import com.clipbook.app.billing.PurchaseUiState
import com.clipbook.app.ui.components.SegmentUsageBar
import com.clipbook.core.model.Entitlement
import com.clipbook.core.usecase.CanCreateSegmentUseCase

@Composable
fun SettingsRoute(
    billingState: BillingUiState,
    savedSegmentCount: Int,
    onBuyPro: (Activity) -> Unit,
    onRestorePurchases: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activity = LocalContext.current.findActivity()
    val isPro = billingState.entitlement == Entitlement.Pro
    val priceLabel = billingState.product?.formattedPrice?.ifBlank { null } ?: "스토어 가격"

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("설정", style = MaterialTheme.typography.headlineSmall)
        SettingRow("테마", "시스템")
        SettingRow("기본 재생 속도", "1.0x")
        SettingRow("앞뒤 이동 간격", "5초")

        if (isPro) {
            ProStatusCard(
                title = "ClipBook PRO",
                body = "저장 구간 무제한 · 광고 없음 · 평생 이용",
                priceLabel = null,
            )
        } else {
            SegmentUsageBar(savedCount = savedSegmentCount, isPro = false)
            ProStatusCard(
                title = "ClipBook Free",
                body = "PRO로 업그레이드하면 저장 제한과 광고가 사라집니다.",
                priceLabel = priceLabel,
            )
        }

        SettingRow("PRO 상태", billingState.entitlement.label)
        SettingRow("구매 연결", billingState.connectionState.label)
        if (!isPro) {
            SettingRow("PRO 가격", priceLabel)
        }
        billingState.message?.let { message ->
            Text(text = message, color = MaterialTheme.colorScheme.error)
        }
        Button(
            enabled = activity != null &&
                billingState.product != null &&
                !isPro &&
                billingState.purchaseState != PurchaseUiState.Purchasing,
            onClick = {
                val currentActivity = activity ?: return@Button
                onBuyPro(currentActivity)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (isPro) "PRO 이용 중" else "평생 이용권 구매 · $priceLabel")
        }
        TextButton(
            onClick = onRestorePurchases,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("구매 복원")
        }
        if (BuildConfig.DEBUG) {
            Text("DEBUG 빌드: 실제 Billing 상태를 표시합니다.")
        }
        if (!isPro) {
            AdBannerPlaceholder()
        }
        SettingRow("앱 버전", "0.1.0")
    }
}

@Composable
private fun ProStatusCard(
    title: String,
    body: String,
    priceLabel: String?,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            if (priceLabel != null) {
                Text(
                    text = "스토어 표시 가격: $priceLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (title.contains("Free")) {
                Text("· 저장 구간 ${CanCreateSegmentUseCase.FREE_SEGMENT_LIMIT}개 → 무제한")
                Text("· 광고 제거")
                Text("· 평생 이용")
            }
        }
    }
}

@Composable
private fun SettingRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Text(value)
    }
}

@Composable
private fun AdBannerPlaceholder() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "광고 영역",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private val Entitlement.label: String
    get() = when (this) {
        Entitlement.Free -> "무료"
        Entitlement.Pro -> "PRO"
        Entitlement.Pending -> "결제 보류"
        Entitlement.Unknown -> "확인 중"
    }

private val BillingConnectionState.label: String
    get() = when (this) {
        BillingConnectionState.Disconnected -> "연결 안 됨"
        BillingConnectionState.Connecting -> "연결 중"
        BillingConnectionState.Connected -> "연결됨"
    }

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
