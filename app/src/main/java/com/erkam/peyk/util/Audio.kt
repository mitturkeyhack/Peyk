package com.erkam.peyk.util

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import com.erkam.peyk.PeykApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class VoiceRecorder(private val ctx: Context) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L
    private var sampler: Job? = null
    private val samples = mutableListOf<Int>()
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    fun start(): Boolean {
        val f = File(ctx.cacheDir, "ses_${System.currentTimeMillis()}.m4a")
        val r = MediaRecorder(ctx)
        return runCatching {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = f
            startedAt = System.currentTimeMillis()
            samples.clear()
            sampler = PeykApp.appScope.launch {
                while (isActive) {
                    val a = runCatching { r.maxAmplitude }.getOrDefault(0)
                    samples += a
                    _level.value = (a / 20000f).coerceIn(0f, 1f)
                    delay(100)
                }
            }
            true
        }.getOrElse { runCatching { r.release() }; false }
    }

    fun elapsed(): Long = if (recorder != null) System.currentTimeMillis() - startedAt else 0

    /** Kaydı bitirir: dosya, süre (ms), 32 noktalık dalga */
    fun stop(): Triple<File, Long, List<Int>>? {
        val r = recorder ?: return null
        sampler?.cancel()
        val dur = elapsed()
        recorder = null
        runCatching { r.stop() }
        r.release()
        val f = file ?: return null
        if (dur < 700) { f.delete(); return null }
        return Triple(f, dur, compress(samples, 32))
    }

    fun cancel() {
        sampler?.cancel()
        recorder?.let { runCatching { it.stop() }; it.release() }
        recorder = null
        file?.delete()
    }

    private fun compress(s: List<Int>, n: Int): List<Int> {
        if (s.isEmpty()) return List(n) { 3 }
        val max = (s.maxOrNull() ?: 1).coerceAtLeast(1)
        return List(n) { i ->
            val from = i * s.size / n
            val to = ((i + 1) * s.size / n).coerceAtLeast(from + 1).coerceAtMost(s.size)
            val avg = s.subList(from, to).average()
            (avg / max * 10).toInt().coerceIn(1, 10)
        }
    }
}

data class PlayState(val id: String? = null, val playing: Boolean = false, val position: Long = 0, val duration: Long = 0, val speed: Float = 1f)

object VoicePlayer {
    private var player: MediaPlayer? = null
    private val _state = MutableStateFlow(PlayState())
    val state: StateFlow<PlayState> = _state.asStateFlow()
    private var ticker: Job? = null

    fun toggle(id: String, url: String) {
        val s = _state.value
        val p = player
        if (s.id == id && p != null) {
            if (p.isPlaying) { p.pause(); _state.value = s.copy(playing = false) }
            else { p.start(); applySpeed(); _state.value = s.copy(playing = true); tick() }
            return
        }
        stop()
        val mp = MediaPlayer()
        player = mp
        _state.value = PlayState(id = id, playing = false, speed = s.speed)
        runCatching {
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setDataSource(url)
            mp.setOnPreparedListener {
                it.start(); applySpeed()
                _state.value = _state.value.copy(playing = true, duration = it.duration.toLong())
                tick()
            }
            mp.setOnCompletionListener { _state.value = _state.value.copy(playing = false, position = 0) }
            mp.prepareAsync()
        }.onFailure { stop() }
    }

    fun cycleSpeed() {
        val next = when (_state.value.speed) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }
        _state.value = _state.value.copy(speed = next)
        applySpeed()
    }

    private fun applySpeed() {
        val p = player ?: return
        if (!p.isPlaying) return
        runCatching { p.playbackParams = p.playbackParams.setSpeed(_state.value.speed) }
    }

    private fun tick() {
        ticker?.cancel()
        ticker = PeykApp.appScope.launch {
            while (isActive) {
                val p = player ?: break
                runCatching { if (p.isPlaying) _state.value = _state.value.copy(position = p.currentPosition.toLong()) }
                delay(150)
            }
        }
    }

    fun stop() {
        ticker?.cancel()
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        _state.value = PlayState(speed = _state.value.speed)
    }
}
