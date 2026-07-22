package com.clipbook.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("저장 구간 ${CanCreateSegmentUseCase.FREE_SEGMENT_LIMIT}개 한도")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "무료 버전에서는 저장 구간을 ${CanCreateSegmentUseCase.FREE_SEGMENT_LIMIT}개까지 만들 수 있어요. " +
                        "기존 구간은 계속 사용할 수 있습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "ClipBook PRO",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text("· 저장 구간 무제한")
                Text("· 광고 없음")
                Text("· 평생 이용")
                priceLabel?.let { price ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "스토어 표시 가격: $price",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onOpenPro) {
                Text("PRO 알아보기")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("닫기")
            }
        },
    )
}
