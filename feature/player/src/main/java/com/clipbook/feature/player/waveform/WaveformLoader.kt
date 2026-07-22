package com.clipbook.feature.player.waveform

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class WaveformLoader(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val cacheStore = WaveformCacheStore(appContext)
    private val peakGenerator = WaveformPeakGenerator(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<WaveformLoadState>>()
    private val mutex = Mutex()

    suspend fun load(
        audioSourceId: String,
        contentUri: Uri,
        durationMs: Long,
        fileSizeBytes: Long?,
    ): WaveformLoadState {
        if (durationMs <= 0L) return WaveformLoadState.Failed

        val fingerprint = WaveformFingerprint(
            contentUri = contentUri.toString(),
            durationMs = durationMs,
            fileSizeBytes = fileSizeBytes ?: -1L,
        )

        cacheStore.read(audioSourceId, fingerprint)?.let { cached ->
            return WaveformLoadState.Ready(cached)
        }

        val deferred = mutex.withLock {
            inFlight[audioSourceId] ?: CompletableDeferred<WaveformLoadState>().also { newDeferred ->
                inFlight[audioSourceId] = newDeferred
                scope.launch {
                    val result = runCatching {
                        generateAndCache(
                            audioSourceId = audioSourceId,
                            contentUri = contentUri,
                            durationMs = durationMs,
                            fingerprint = fingerprint,
                        )
                    }.getOrElse { WaveformLoadState.Failed }
                    newDeferred.complete(result)
                    mutex.withLock {
                        inFlight.remove(audioSourceId)
                    }
                }
            }
        }

        return deferred.await()
    }

    fun invalidate(audioSourceId: String) {
        cacheStore.invalidate(audioSourceId)
    }

    private suspend fun generateAndCache(
        audioSourceId: String,
        contentUri: Uri,
        durationMs: Long,
        fingerprint: WaveformFingerprint,
    ): WaveformLoadState = withContext(Dispatchers.IO) {
        val sampleCount = computeWaveformSampleCount(durationMs)
        val amplitudes = peakGenerator.generate(
            contentUri = contentUri,
            durationMs = durationMs,
            sampleCount = sampleCount,
        )
        cacheStore.write(
            audioSourceId = audioSourceId,
            fingerprint = fingerprint,
            durationMs = durationMs,
            amplitudes = amplitudes,
        )
        WaveformLoadState.Ready(
            WaveformData(
                audioSourceId = audioSourceId,
                durationMs = durationMs,
                amplitudes = amplitudes,
                sampleCount = amplitudes.size,
            ),
        )
    }
}
