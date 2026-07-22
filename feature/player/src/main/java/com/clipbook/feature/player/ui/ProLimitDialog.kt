package com.clipbook.feature.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clipbook.core.usecase.CanCreateSegmentUseCase

@Composable
fun ProLimitDialog(
    priceLabel: String?,
    onDismiss: () -> Unit,
    onOpenPro: () -> Unit,
    onRestorePurchases: (() -> Unit)? = null,
) {
    val limit = CanCreateSegmentUseCase.FREE_SEGMENT_LIMIT
    val priceText = priceLabel?.takeIf { it.isNotBlank() } ?: "스토어 가격 표시"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("저장 구간 ${limit}개를 모두 채웠어요")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "PRO로 업그레이드하면 무제한으로 저장하고 내보낼 수 있어요.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                ProBenefitRow("저장 구간 무제한")
                ProBenefitRow("내보내기 무제한")
                ProBenefitRow("일회성 결제, 평생 이용")
                Text(
                    text = "가격은 국가별로 자동 표시됩니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenPro,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("PRO 평생 이용권 · $priceText")
            }
        },
        dismissButton = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (onRestorePurchases != null) {
                    TextButton(onClick = onRestorePurchases) {
                        Text("구매 복원")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("나중에")
                }
            }
        },
    )
}

@Composable
private fun ProBenefitRow(text: String) {
    RowWithIcon(text = text)
}

@Composable
private fun RowWithIcon(text: String) {
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
