package com.clipbook.feature.player

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.clipbook.core.data.repository.ClipBookRepository
import com.clipbook.core.model.AudioSource
import com.clipbook.core.model.Entitlement
import com.clipbook.core.model.SavedSegment
import com.clipbook.core.usecase.CanCreateSegmentUseCase
import com.clipbook.core.usecase.CreateSegmentAccess
import com.clipbook.core.usecase.SegmentValidationResult
import com.clipbook.core.usecase.ValidateSegmentUseCase
import com.clipbook.core.util.formatPlaybackTime
import com.clipbook.feature.player.audio.AudioMetadataReader
import com.clipbook.feature.player.audio.ClipBookAudioPlayer
import com.clipbook.feature.player.audio.MAX_PLAYBACK_SPEED
import com.clipbook.feature.player.audio.MIN_PLAYBACK_SPEED
import com.clipbook.feature.player.audio.PLAYBACK_SPEED_STEP
import com.clipbook.feature.player.model.RepeatSegment
import com.clipbook.feature.player.model.SelectedAudio
import com.clipbook.feature.player.ui.AbHandleDragSessionPolicy
import com.clipbook.feature.player.ui.AbHandleDragSnapshot
import com.clipbook.feature.player.ui.AbHandleDragFinishCommand
import com.clipbook.feature.player.ui.AbMarkerConstraints
import com.clipbook.feature.player.ui.ProLimitDialog
import com.clipbook.feature.player.ui.WaveformSection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

private data class HandleDragSession(
    val snapshot: AbHandleDragSnapshot,
)

private fun applyHandleDragFinishCommand(
    command: AbHandleDragFinishCommand,
    audioPlayer: ClipBookAudioPlayer,
    onStartMs: (Long?) -> Unit,
    onEndMs: (Long?) -> Unit,
) {
    onStartMs(command.startMs)
    onEndMs(command.endMs)
    command.seekToMs?.let { audioPlayer.seekTo(it) }
    if (command.restoreRepeat && command.startMs != null && command.endMs != null) {
        audioPlayer.setRepeatSegment(
            RepeatSegment(command.startMs, command.endMs),
            seekToStart = false,
        )
    }
    if (command.resumePlaying) {
        audioPlayer.play()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerRoute(
    repository: ClipBookRepository,
    entitlement: Entitlement,
    savedSegmentCount: Int,
    initialAudioSourceId: String?,
    initialSegmentId: String? = null,
    priceLabel: String?,
    onNavigateBack: () -> Unit,
    onOpenSegments: () -> Unit,
    onOpenPro: () -> Unit,
    onRestorePurchases: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val contentResolver = context.contentResolver
    val metadataReader = remember(contentResolver) { AudioMetadataReader(contentResolver) }
    val audioPlayer = remember(context) { ClipBookAudioPlayer(context.applicationContext) }
    val playerState by audioPlayer.state.collectAsState()
    var selectedAudio by remember { mutableStateOf<SelectedAudio?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var startMs by remember { mutableStateOf<Long?>(null) }
    var endMs by remember { mutableStateOf<Long?>(null) }
    var showProLimitDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val validateSegment = remember { ValidateSegmentUseCase() }
    val canCreateSegment = remember { CanCreateSegmentUseCase() }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var handleDragSession by remember { mutableStateOf<HandleDragSession?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        audioPlayer.playPause()
    }

    LaunchedEffect(initialAudioSourceId, initialSegmentId) {
        if (initialAudioSourceId.isNullOrBlank()) return@LaunchedEffect
        val audioSource = repository.getAudioSource(initialAudioSourceId) ?: run {
            errorMessage = "오디오 파일을 찾을 수 없어요. 홈에서 다시 선택해 주세요."
            return@LaunchedEffect
        }
        val savedSegment = initialSegmentId?.let { repository.getSegment(it) }
        if (initialSegmentId != null && savedSegment == null) {
            errorMessage = "저장 구간을 찾을 수 없어요."
            return@LaunchedEffect
        }
        if (savedSegment != null && savedSegment.audioSourceId != audioSource.id) {
            errorMessage = "저장 구간과 원본 오디오가 일치하지 않아요."
            return@LaunchedEffect
        }
        val uri = Uri.parse(audioSource.contentUri)
        metadataReader.read(uri)
            .onSuccess { audio ->
                selectedAudio = audio
                errorMessage = null
                if (savedSegment != null) {
                    startMs = savedSegment.startMs
                    endMs = savedSegment.endMs
                } else {
                    startMs = null
                    endMs = null
                }
                repository.touchAudioSource(audioSource.id, System.currentTimeMillis())
                audioPlayer.load(audio.uri, audio.displayName, audio.durationMs)
                audioPlayer.setPlaybackSpeed(playbackSpeed)
                if (savedSegment != null) {
                    val repeat = RepeatSegment(savedSegment.startMs, savedSegment.endMs)
                    audioPlayer.setRepeatSegment(repeat)
                    audioPlayer.seekTo(savedSegment.startMs)
                    audioPlayer.play()
                } else {
                    audioPlayer.setRepeatSegment(null)
                }
            }
            .onFailure {
                errorMessage = "이 오디오 파일은 재생할 수 없어요. 원본 파일 접근 권한을 확인해 주세요."
            }
    }

    LaunchedEffect(playerState.isPlaying) {
        while (playerState.isPlaying) {
            audioPlayer.syncPosition()
            delay(if (playerState.repeatSegment != null) 100L else 500L)
        }
    }

    DisposableEffect(audioPlayer) {
        onDispose { audioPlayer.release() }
    }

    if (showProLimitDialog) {
        ProLimitDialog(
            priceLabel = priceLabel,
            onDismiss = { showProLimitDialog = false },
            onOpenPro = {
                showProLimitDialog = false
                onOpenPro()
            },
            onRestorePurchases = onRestorePurchases,
        )
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = selectedAudio?.displayName ?: "플레이어",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
            )
        },
    ) { padding ->
        PlayerScreen(
            selectedAudio = selectedAudio,
            positionMs = playerState.positionMs,
            durationMs = playerState.durationMs,
            isPlaying = playerState.isPlaying,
            playbackSpeed = playbackSpeed,
            startMs = startMs,
            endMs = endMs,
            isRepeatEnabled = playerState.repeatSegment != null,
            errorMessage = errorMessage ?: playerState.errorMessage,
            onPlayPause = {
                val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                if (needsNotificationPermission) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    audioPlayer.playPause()
                }
            },
            onSeek = audioPlayer::seekTo,
            onSetStart = {
                startMs = playerState.positionMs
                errorMessage = null
            },
            onSetEnd = {
                endMs = playerState.positionMs
                errorMessage = null
            },
            onSpeedChange = { speed ->
                playbackSpeed = speed
                audioPlayer.setPlaybackSpeed(speed)
            },
            onSegmentChange = { start, end ->
                startMs = start
                endMs = end
                errorMessage = null
            },
            onStartChange = { start ->
                startMs = start
                errorMessage = null
            },
            onMarkerAdjust = { start, end, previewMs ->
                startMs = start
                endMs = end
                errorMessage = null
                audioPlayer.seekTo(previewMs)
                if (playerState.repeatSegment != null) {
                    audioPlayer.setRepeatSegment(RepeatSegment(start, end), seekToStart = false)
                }
            },
            onStartAdjust = { start, previewMs ->
                startMs = start
                errorMessage = null
                audioPlayer.seekTo(previewMs)
            },
            onHandleDragStart = {
                handleDragSession = HandleDragSession(
                    snapshot = AbHandleDragSnapshot(
                        repeatWasEnabled = playerState.repeatSegment != null,
                        wasPlaying = playerState.isPlaying,
                        startMs = startMs,
                        endMs = endMs,
                    ),
                )
                audioPlayer.setRepeatSegment(null)
                if (playerState.isPlaying) {
                    audioPlayer.pause()
                }
            },
            onHandleDragFinish = { previewMs, committed ->
                val session = handleDragSession ?: return@PlayerScreen
                handleDragSession = null
                val command = if (committed) {
                    AbHandleDragSessionPolicy.resolveCommitted(
                        snapshot = session.snapshot,
                        startMs = startMs,
                        endMs = endMs,
                        previewMs = previewMs,
                    )
                } else {
                    AbHandleDragSessionPolicy.resolveCancelled(session.snapshot)
                }
                applyHandleDragFinishCommand(
                    command = command,
                    audioPlayer = audioPlayer,
                    onStartMs = { startMs = it },
                    onEndMs = { endMs = it },
                )
            },
            onToggleRepeat = {
                val start = startMs
                val end = endMs
                if (start == null || end == null) {
                    errorMessage = "시작점과 종료점을 먼저 지정해 주세요."
                    return@PlayerScreen
                }
                when (validateSegment(start, end, playerState.durationMs)) {
                    SegmentValidationResult.Valid -> {
                        val nextEnabled = playerState.repeatSegment == null
                        audioPlayer.setRepeatSegment(if (nextEnabled) RepeatSegment(start, end) else null)
                        errorMessage = null
                    }
                    SegmentValidationResult.AudioTooShortForSegment -> {
                        errorMessage = "이 오디오는 구간을 만들기에는 너무 짧아요."
                    }
                    is SegmentValidationResult.SegmentTooShort -> {
                        errorMessage = "저장 구간은 최소 100ms 이상이어야 해요."
                    }
                    SegmentValidationResult.StartBeforeBeginning -> {
                        errorMessage = "시작점이 올바르지 않아요."
                    }
                    SegmentValidationResult.EndNotAfterStart -> {
                        errorMessage = "종료점은 시작점보다 뒤에 있어야 해요."
                    }
                    SegmentValidationResult.EndAfterAudioDuration -> {
                        errorMessage = "종료점이 오디오 길이를 넘었어요."
                    }
                    is SegmentValidationResult.TooLong -> {
                        errorMessage = "저장 구간은 최대 60초까지 만들 수 있어요."
                    }
                }
            },
            onSaveSegment = {
                val audio = selectedAudio
                val start = startMs
                val end = endMs
                if (audio == null || start == null || end == null) {
                    errorMessage = "오디오와 시작점·종료점을 먼저 지정해 주세요."
                    return@PlayerScreen
                }
                when (validateSegment(start, end, playerState.durationMs)) {
                    SegmentValidationResult.Valid -> {
                        coroutineScope.launch {
                            when (canCreateSegment(entitlement, repository.getSegmentCount())) {
                                CreateSegmentAccess.Allowed -> Unit
                                is CreateSegmentAccess.BlockedByFreeLimit -> {
                                    showProLimitDialog = true
                                    return@launch
                                }
                            }
                            val now = System.currentTimeMillis()
                            val audioSourceId = audio.uri.toString()
                            repository.saveAudioSource(
                                AudioSource(
                                    id = audioSourceId,
                                    contentUri = audio.uri.toString(),
                                    displayName = audio.displayName,
                                    mimeType = audio.mimeType.orEmpty(),
                                    durationMs = audio.durationMs,
                                    fileSizeBytes = audio.fileSizeBytes,
                                    createdAtEpochMs = now,
                                    lastOpenedAtEpochMs = now,
                                ),
                            )
                            repository.saveSegment(
                                SavedSegment(
                                    id = UUID.randomUUID().toString(),
                                    audioSourceId = audioSourceId,
                                    title = "저장 구간 ${formatPlaybackTime(start)}",
                                    startMs = start,
                                    endMs = end,
                                    sortOrder = now,
                                    isFavorite = false,
                                    createdAtEpochMs = now,
                                    updatedAtEpochMs = now,
                                ),
                            )
                            errorMessage = null
                            val result = snackbarHostState.showSnackbar(
                                message = "저장 구간을 저장했어요.",
                                actionLabel = "목록 보기",
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                onOpenSegments()
                            }
                        }
                    }
                    SegmentValidationResult.AudioTooShortForSegment -> {
                        errorMessage = "이 오디오는 구간을 만들기에는 너무 짧아요."
                    }
                    is SegmentValidationResult.SegmentTooShort -> {
                        errorMessage = "저장 구간은 최소 100ms 이상이어야 해요."
                    }
                    SegmentValidationResult.StartBeforeBeginning -> {
                        errorMessage = "시작점이 올바르지 않아요."
                    }
                    SegmentValidationResult.EndNotAfterStart -> {
                        errorMessage = "종료점은 시작점보다 뒤에 있어야 해요."
                    }
                    SegmentValidationResult.EndAfterAudioDuration -> {
                        errorMessage = "종료점이 오디오 길이를 넘었어요."
                    }
                    is SegmentValidationResult.TooLong -> {
                        errorMessage = "저장 구간은 최대 60초까지 만들 수 있어요."
                    }
                }
            },
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
private fun PlayerScreen(
    selectedAudio: SelectedAudio?,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    startMs: Long?,
    endMs: Long?,
    isRepeatEnabled: Boolean,
    errorMessage: String?,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetStart: () -> Unit,
    onSetEnd: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSegmentChange: (startMs: Long, endMs: Long) -> Unit,
    onStartChange: (startMs: Long) -> Unit,
    onMarkerAdjust: (startMs: Long, endMs: Long, previewMs: Long) -> Unit,
    onStartAdjust: (startMs: Long, previewMs: Long) -> Unit,
    onHandleDragStart: () -> Unit,
    onHandleDragFinish: (previewMs: Long, committed: Boolean) -> Unit,
    onToggleRepeat: () -> Unit,
    onSaveSegment: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mono = FontFamily.Monospace
    val segmentEditingEnabled = AbMarkerConstraints.supportsSegmentEditing(durationMs)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatPlaybackTime(positionMs),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = mono),
            )
            Text(
                text = formatPlaybackTime(durationMs),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = mono),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        WaveformSection(
            audioSourceId = selectedAudio?.uri?.toString(),
            contentUri = selectedAudio?.uri,
            durationMs = durationMs,
            fileSizeBytes = selectedAudio?.fileSizeBytes,
            positionMs = positionMs,
            startMs = startMs,
            endMs = endMs,
            onSeek = onSeek,
            onSegmentChange = onSegmentChange,
            onStartChange = onStartChange,
            onMarkerAdjust = onMarkerAdjust,
            onStartAdjust = onStartAdjust,
            onHandleDragStart = onHandleDragStart,
            onHandleDragFinish = onHandleDragFinish,
        )

        if (!segmentEditingEnabled && selectedAudio != null && durationMs > 0L) {
            Text(
                text = "이 오디오는 구간을 만들기에는 너무 짧아요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (startMs != null && endMs != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Text(
                    text = "구간 ${formatPlaybackTime(startMs)} – ${formatPlaybackTime(endMs)}",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = mono),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            if (AbMarkerConstraints.isSegmentVeryShort(startMs, endMs)) {
                Text(
                    text = "구간이 매우 짧아요. 반복 재생이 부정확할 수 있어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        PlaybackSpeedSelector(
            selectedSpeed = playbackSpeed,
            enabled = selectedAudio != null,
            onSpeedChange = onSpeedChange,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                enabled = durationMs > 0L,
                onClick = { onSeek(positionMs - 5_000L) },
            ) {
                Text("-5초")
            }
            Spacer(Modifier.padding(horizontal = 12.dp))
            FilledIconButton(
                onClick = onPlayPause,
                enabled = selectedAudio != null,
                modifier = Modifier.size(72.dp),
                colors = ButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "일시정지" else "재생",
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.padding(horizontal = 12.dp))
            OutlinedButton(
                enabled = durationMs > 0L,
                onClick = { onSeek(positionMs + 5_000L) },
            ) {
                Text("+5초")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                enabled = selectedAudio != null && segmentEditingEnabled,
                onClick = onSetStart,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.secondary,
                ),
            ) {
                Text("시작점 지정")
            }
            FilledTonalButton(
                enabled = selectedAudio != null && segmentEditingEnabled,
                onClick = onSetEnd,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.secondary,
                ),
            ) {
                Text("종료점 지정")
            }
        }

        Button(
            enabled = selectedAudio != null &&
                segmentEditingEnabled &&
                startMs != null &&
                endMs != null,
            onClick = onSaveSegment,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("구간 저장")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("구간 반복", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = isRepeatEnabled,
                onCheckedChange = { if (it != isRepeatEnabled) onToggleRepeat() },
                enabled = selectedAudio != null && segmentEditingEnabled,
            )
        }

        errorMessage?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun PlaybackSpeedSelector(
    selectedSpeed: Float,
    enabled: Boolean,
    onSpeedChange: (Float) -> Unit,
) {
    val speeds = remember {
        buildList {
            var speed = MIN_PLAYBACK_SPEED
            while (speed <= MAX_PLAYBACK_SPEED + 0.001f) {
                add(((speed * 10).roundToInt()) / 10f)
                speed += PLAYBACK_SPEED_STEP
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        speeds.forEach { speed ->
            val selected = kotlin.math.abs(speed - selectedSpeed) < 0.01f
            val label = "${speed}x"
            if (selected) {
                Button(
                    enabled = enabled,
                    onClick = { onSpeedChange(speed) },
                    modifier = Modifier.weight(1f),
                    contentPadding = ButtonDefaults.ContentPadding,
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall)
                }
            } else {
                OutlinedButton(
                    enabled = enabled,
                    onClick = { onSpeedChange(speed) },
                    modifier = Modifier.weight(1f),
                    contentPadding = ButtonDefaults.ContentPadding,
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
