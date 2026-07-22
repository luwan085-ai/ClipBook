package com.clipbook.app.ui.home

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clipbook.app.ui.components.SegmentUsageBar
import com.clipbook.app.ui.theme.MonospaceTime
import com.clipbook.core.data.repository.ClipBookRepository
import com.clipbook.core.model.AudioSource
import com.clipbook.core.model.Entitlement
import com.clipbook.core.util.formatPlaybackTime
import com.clipbook.feature.player.audio.AudioMetadataReader
import kotlinx.coroutines.launch

@Composable
fun HomeRoute(
    repository: ClipBookRepository,
    entitlement: Entitlement,
    savedSegmentCount: Int,
    onOpenPlayer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val contentResolver = context.contentResolver
    val metadataReader = remember(contentResolver) { AudioMetadataReader(contentResolver) }
    val audioSources by repository.observeAudioSources().collectAsState(initial = emptyList())
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val isPro = entitlement == Entitlement.Pro

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            importAudioFromUri(
                uri = uri,
                contentResolver = contentResolver,
                metadataReader = metadataReader,
                repository = repository,
                onSuccess = { audioSourceId ->
                    errorMessage = null
                    onOpenPlayer(audioSourceId)
                },
                onFailure = { message ->
                    errorMessage = message
                },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
    ) {
        Text("ClipBook", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "오디오 구간을 저장하고 반복해서 들어요",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        if (!isPro) {
            SegmentUsageBar(savedCount = savedSegmentCount, isPro = false)
            Spacer(Modifier.height(16.dp))
        }
        errorMessage?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
        }
        if (audioSources.isEmpty()) {
            EmptyHomeState(onImport = { importLauncher.launch(arrayOf("audio/*")) })
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                item {
                    Button(
                        onClick = { importLauncher.launch(arrayOf("audio/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("내 파일에서 가져오기")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                items(audioSources, key = { it.id }) { source ->
                    AudioSourceRow(
                        source = source,
                        onClick = {
                            coroutineScope.launch {
                                val now = System.currentTimeMillis()
                                repository.touchAudioSource(source.id, now)
                                onOpenPlayer(source.id)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHomeState(onImport: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.AudioFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.height(56.dp),
        )
        Text(
            text = "아직 가져온 오디오가 없어요",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "내 파일에서 오디오를 선택하면\n구간 지정과 반복 재생을 시작할 수 있어요.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onImport) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("내 파일에서 가져오기")
            }
        }
    }
}

@Composable
private fun AudioSourceRow(
    source: AudioSource,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = source.displayName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatPlaybackTime(source.durationMs),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonospaceTime),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private suspend fun importAudioFromUri(
    uri: Uri,
    contentResolver: android.content.ContentResolver,
    metadataReader: AudioMetadataReader,
    repository: ClipBookRepository,
    onSuccess: (String) -> Unit,
    onFailure: (String) -> Unit,
) {
    runCatching {
        contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    }.onFailure {
        onFailure("파일 접근 권한을 저장하지 못했어요. 파일을 다시 선택해 주세요.")
        return
    }

    metadataReader.read(uri)
        .onSuccess { audio ->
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
            onSuccess(audioSourceId)
        }
        .onFailure {
            onFailure("이 오디오 파일은 재생할 수 없어요. 다른 파일을 선택해 주세요.")
        }
}
