package com.clipbook.feature.segments

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clipbook.core.data.repository.ClipBookRepository
import com.clipbook.core.model.AudioSource
import com.clipbook.core.model.Entitlement
import com.clipbook.core.model.SavedSegment
import com.clipbook.core.usecase.CanCreateSegmentUseCase
import com.clipbook.core.usecase.SegmentValidationResult
import com.clipbook.core.usecase.ValidateSegmentUseCase
import com.clipbook.core.util.formatPlaybackTime
import com.clipbook.feature.player.audio.AudioMetadataReader
import com.clipbook.feature.player.ui.AbMarkerConstraints
import com.clipbook.feature.player.ui.WaveformSectionimport com.clipbook.feature.segments.export.SegmentExporter
import kotlinx.coroutines.launch

@Composable
fun SegmentListRoute(
    repository: ClipBookRepository,
    entitlement: Entitlement,
    savedSegmentCount: Int,
    onOpenHome: () -> Unit,
    onOpenPlayer: (audioSourceId: String, segmentId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isPro = entitlement == Entitlement.Pro
    val contentResolver = context.contentResolver
    val metadataReader = remember(contentResolver) { AudioMetadataReader(contentResolver) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val segmentsFlow = if (searchQuery.isBlank()) {
        repository.observeSegments()
    } else {
        repository.searchSegments(searchQuery.trim())
    }
    val segments by segmentsFlow.collectAsState(initial = emptyList())
    val audioSources by repository.observeAudioSources().collectAsState(initial = emptyList())
    val audioSourceMap = remember(audioSources) { audioSources.associateBy { it.id } }
    val coroutineScope = rememberCoroutineScope()
    var editingSegmentId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExportSegmentId by rememberSaveable { mutableStateOf<String?>(null) }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val editingSegment = segments.firstOrNull { segment -> segment.id == editingSegmentId }
    val exporter = remember(context) { SegmentExporter(context.applicationContext) }
    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/mp4"),
    ) { destinationUri ->
        val segmentId = pendingExportSegmentId
        pendingExportSegmentId = null
        if (destinationUri == null || segmentId == null) return@rememberLauncherForActivityResult

        coroutineScope.launch {
            val segment = repository.getSegment(segmentId)
            val audioSource = segment?.let { repository.getAudioSource(it.audioSourceId) }
            if (segment == null || audioSource == null) {
                statusMessage = "내보낼 저장 구간의 원본 오디오를 찾을 수 없어요."
                return@launch
            }

            statusMessage = "구간 내보내기 중입니다."
            exporter.exportM4a(audioSource, segment, destinationUri)
                .onSuccess {
                    statusMessage = "구간 내보내기를 완료했어요."
                }
                .onFailure {
                    statusMessage = "구간 내보내기에 실패했어요. 저장 공간과 원본 파일 접근 권한을 확인해 주세요."
                }
        }
    }

    if (editingSegment != null) {
        SegmentEditScreen(
            segment = editingSegment,
            repository = repository,
            modifier = modifier,
            onCancel = { editingSegmentId = null },
            onSaved = { editingSegmentId = null },
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
        ) {
            Text("저장 구간", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            SegmentUsageHeader(savedCount = savedSegmentCount, isPro = isPro)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("제목 검색") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            if (segments.isEmpty()) {
                Text(if (searchQuery.isBlank()) "아직 저장한 구간이 없어요." else "검색 결과가 없어요.")
                if (searchQuery.isBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onOpenHome) {
                        Text("홈에서 오디오 가져오기")
                    }
                }
            } else {
                statusMessage?.let { message ->
                    Text(text = message, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(
                        items = segments,
                        key = { segment -> segment.id },
                    ) { segment ->
                        SegmentRow(
                            segment = segment,
                            sourceName = audioSourceMap[segment.audioSourceId]?.displayName,
                            onCardClick = {
                                coroutineScope.launch {
                                    when (
                                        val result = validateSegmentPlayback(
                                            segment = segment,
                                            repository = repository,
                                            metadataReader = metadataReader,
                                        )
                                    ) {
                                        is SegmentPlaybackValidation.Success -> {
                                            onOpenPlayer(result.audioSourceId, result.segmentId)
                                        }
                                        is SegmentPlaybackValidation.Failure -> {
                                            statusMessage = result.message
                                        }
                                    }
                                }
                            },
                            onEdit = { editingSegmentId = segment.id },
                            onExport = {
                                pendingExportSegmentId = segment.id
                                exportDocumentLauncher.launch(segment.exportFileName())
                            },
                            onToggleFavorite = {
                                coroutineScope.launch {
                                    repository.updateSegment(
                                        segment.copy(
                                            isFavorite = !segment.isFavorite,
                                            updatedAtEpochMs = System.currentTimeMillis(),
                                        ),
                                    )
                                }
                            },
                            onDelete = {
                                coroutineScope.launch {
                                    repository.deleteSegmentById(segment.id)
                                }
                            },
                        )
                    }
                }
            }
            if (!isPro) {
                Spacer(Modifier.height(12.dp))
                AdBannerPlaceholder()
            }
        }
    }
}

@Composable
private fun SegmentUsageHeader(
    savedCount: Int,
    isPro: Boolean,
) {
    if (isPro) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "저장 구간 ${savedCount}개",
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = "ClipBook PRO · 무제한",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        val limit = CanCreateSegmentUseCase.FREE_SEGMENT_LIMIT
        val progress = (savedCount.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$savedCount / ${limit}개 저장",
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = "무료 플랜",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )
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
            Text("광고 영역", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SegmentRow(
    segment: SavedSegment,
    sourceName: String?,
    onCardClick: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    val mono = FontFamily.Monospace
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = segment.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatPlaybackTime(segment.durationMs),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = mono),
                )
            }
            sourceName?.let { name ->
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "${formatPlaybackTime(segment.startMs)}–${formatPlaybackTime(segment.endMs)} · " +
                    "${formatPlaybackTime(segment.durationMs)}",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = mono),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onEdit) {
                    Text("수정")
                }
                OutlinedButton(onClick = onExport) {
                    Text("내보내기")
                }
                TextButton(onClick = onToggleFavorite) {
                    Text(if (segment.isFavorite) "★" else "☆")
                }
                TextButton(onClick = onDelete) {
                    Text("삭제")
                }
            }
        }
    }
}

private fun SavedSegment.exportFileName(): String {
    val sanitizedTitle = title
        .replace(Regex("""[\\/:*?"<>|]"""), "_")
        .trim()
        .ifBlank { "clipbook-segment" }
    return "$sanitizedTitle.m4a"
}

@Composable
private fun SegmentEditScreen(
    segment: SavedSegment,
    repository: ClipBookRepository,
    modifier: Modifier = Modifier,
    onCancel: () -> Unit,
    onSaved: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val validateSegment = ValidateSegmentUseCase()
    var audioSource by remember(segment.audioSourceId) { mutableStateOf<AudioSource?>(null) }
    var title by rememberSaveable(segment.id) { mutableStateOf(segment.title) }
    var startMs by rememberSaveable(segment.id) { mutableLongStateOf(segment.startMs) }
    var endMs by rememberSaveable(segment.id) { mutableLongStateOf(segment.endMs) }
    var previewPositionMs by rememberSaveable(segment.id) { mutableLongStateOf(segment.startMs) }
    val mono = FontFamily.Monospace

    LaunchedEffect(segment.audioSourceId) {
        audioSource = repository.getAudioSource(segment.audioSourceId)
    }

    val validation = validateSegment(
        startMs = startMs,
        endMs = endMs,
        audioDurationMs = audioSource?.durationMs ?: Long.MAX_VALUE,
    )
    val canSave = title.isNotBlank() &&
        audioSource != null &&
        validation == SegmentValidationResult.Valid

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("구간 편집", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("제목") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (audioSource != null) {
            val zoomPaddingMs = 5_000L
            WaveformSection(
                audioSourceId = segment.audioSourceId,
                contentUri = Uri.parse(audioSource!!.contentUri),
                durationMs = audioSource!!.durationMs,
                fileSizeBytes = audioSource!!.fileSizeBytes,
                positionMs = previewPositionMs,
                startMs = startMs,
                endMs = endMs,
                onSeek = { previewPositionMs = it },
                visibleStartMs = (startMs - zoomPaddingMs).coerceAtLeast(0L),
                visibleEndMs = (endMs + zoomPaddingMs).coerceAtMost(audioSource!!.durationMs),
                onSegmentChange = { newStart, newEnd ->
                    startMs = newStart
                    endMs = newEnd
                },
                onHandleDragFinish = { previewMs, committed ->
                    if (committed) previewPositionMs = previewMs
                },
                onMarkerAdjust = { newStart, newEnd, previewMs ->
                    startMs = newStart
                    endMs = newEnd
                    previewPositionMs = previewMs
                },
            )
        }
        TimeAdjuster(
            label = "시작점",
            valueMs = startMs,
            onMove = { deltaMs ->
                val duration = audioSource?.durationMs ?: return@TimeAdjuster
                startMs = AbMarkerConstraints.clampStart(
                    proposedStartMs = startMs + deltaMs,
                    endMs = endMs,
                    durationMs = duration,
                )
            },
            mono = mono,
        )
        TimeAdjuster(
            label = "종료점",
            valueMs = endMs,
            onMove = { deltaMs ->
                val duration = audioSource?.durationMs ?: return@TimeAdjuster
                endMs = AbMarkerConstraints.clampEnd(
                    startMs = startMs,
                    proposedEndMs = endMs + deltaMs,
                    durationMs = duration,
                )
            },
            mono = mono,
        )
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(
                text = "구간 길이 ${formatPlaybackTime((endMs - startMs).coerceAtLeast(0L))}",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = mono),
            )
        }
        val message = validation.message(audioSourceLoaded = audioSource != null, title = title)
        if (message != null) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onCancel) {
                Text("취소")
            }
            Button(
                enabled = canSave,
                onClick = {
                    coroutineScope.launch {
                        repository.updateSegment(
                            segment.copy(
                                title = title.trim(),
                                startMs = startMs,
                                endMs = endMs,
                                updatedAtEpochMs = System.currentTimeMillis(),
                            ),
                        )
                        onSaved()
                    }
                },
            ) {
                Text("저장")
            }
        }
    }
}

@Composable
private fun TimeAdjuster(
    label: String,
    valueMs: Long,
    onMove: (Long) -> Unit,
    mono: FontFamily,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$label ${formatPlaybackTime(valueMs)}",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = mono),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { onMove(-500L) },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Text("-500ms")
            }
            FilledTonalButton(
                onClick = { onMove(-100L) },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Text("-100ms")
            }
            FilledTonalButton(
                onClick = { onMove(100L) },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Text("+100ms")
            }
            FilledTonalButton(
                onClick = { onMove(500L) },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Text("+500ms")
            }
        }
    }
}

private fun SegmentValidationResult.message(
    audioSourceLoaded: Boolean,
    title: String,
): String? {
    if (!audioSourceLoaded) return "원본 오디오 정보를 불러오는 중입니다."
    if (title.isBlank()) return "구간 제목을 입력해 주세요."
    return when (this) {
        SegmentValidationResult.Valid -> null
        SegmentValidationResult.AudioTooShortForSegment -> "이 오디오는 구간을 만들기에는 너무 짧아요."
        is SegmentValidationResult.SegmentTooShort -> "저장 구간은 최소 100ms 이상이어야 해요."
        SegmentValidationResult.StartBeforeBeginning -> "시작점은 0초보다 작을 수 없어요."
        SegmentValidationResult.EndNotAfterStart -> "종료점은 시작점보다 뒤에 있어야 해요."
        SegmentValidationResult.EndAfterAudioDuration -> "종료점은 전체 길이를 넘을 수 없어요."
        is SegmentValidationResult.TooLong -> "저장 구간은 60초를 넘을 수 없어요."
    }
}

private sealed interface SegmentPlaybackValidation {
    data class Success(
        val audioSourceId: String,
        val segmentId: String,
    ) : SegmentPlaybackValidation

    data class Failure(val message: String) : SegmentPlaybackValidation
}

private suspend fun validateSegmentPlayback(
    segment: SavedSegment,
    repository: ClipBookRepository,
    metadataReader: AudioMetadataReader,
): SegmentPlaybackValidation {
    val audioSource = repository.getAudioSource(segment.audioSourceId)
        ?: return SegmentPlaybackValidation.Failure(
            "원본 오디오를 찾을 수 없어요. 홈에서 파일을 다시 가져와 주세요.",
        )
    return metadataReader.read(Uri.parse(audioSource.contentUri))
        .fold(
            onSuccess = {
                SegmentPlaybackValidation.Success(
                    audioSourceId = audioSource.id,
                    segmentId = segment.id,
                )
            },
            onFailure = {
                SegmentPlaybackValidation.Failure(
                    "원본 파일에 접근할 수 없어요. 파일 권한을 확인하거나 홈에서 다시 선택해 주세요.",
                )
            },
        )
}
