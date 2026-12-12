package com.devil.ruqaiya.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.k2fsa.sherpa.onnx.*
import java.io.File
import kotlin.concurrent.thread

object OfflineVoiceEngine {
    @Volatile private var running = false
    private var record: AudioRecord? = null

    private fun find(dir: File, prefix: String): File? =
        dir.listFiles()?.firstOrNull { it.name.startsWith(prefix) && it.length() > 1000 }

    fun isReady(context: Context): Boolean = listOf("bn","en").all { lang ->
        val d = File(VoiceModelDownloader.dir(context), lang)
        find(d,"encoder") != null && find(d,"decoder") != null &&
        find(d,"joiner") != null && find(d,"tokens") != null
    }

    private fun makeRecognizer(context: Context, lang: String): OnlineRecognizer {
        val d = File(VoiceModelDownloader.dir(context), lang)
        val config = OnlineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
            modelConfig = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig(
                    encoder = find(d,"encoder")!!.absolutePath,
                    decoder = find(d,"decoder")!!.absolutePath,
                    joiner = find(d,"joiner")!!.absolutePath
                ),
                tokens = find(d,"tokens")!!.absolutePath,
                numThreads = 2, debug = false, provider = "cpu"
            ),
            enableEndpoint = true,
            decodingMethod = "greedy_search"
        )
        return OnlineRecognizer(null, config)
    }

    private fun best(bn: String, en: String): String {
        fun score(t: String) = t.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size * 10 + t.length
        return if (score(bn) >= score(en)) bn.trim() else en.trim()
    }

    @SuppressLint("MissingPermission")
    fun start(context: Context, onPartial: (String)->Unit, onFinal: (String)->Unit, onError: (String)->Unit): Boolean {
        if (!isReady(context)) return false
        if (running) return true
        running = true
        thread(name = "offline-voice") {
            try {
                val bnRec = makeRecognizer(context, "bn")
                val enRec = makeRecognizer(context, "en")
                val bnStream = bnRec.createStream()
                val enStream = enRec.createStream()
                val minBuf = AudioRecord.getMinBufferSize(16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf, 16000))
                record = rec
                if (rec.state != AudioRecord.STATE_INITIALIZED) error("mic ready na")
                rec.startRecording()
                val buf = ShortArray(1600)
                var lastPartial = ""
                while (running) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n <= 0) continue
                    val samples = FloatArray(n) { buf[it] / 32768f }
                    bnStream.acceptWaveform(samples, 16000)
                    enStream.acceptWaveform(samples, 16000)
                    while (bnRec.isReady(bnStream)) bnRec.decode(bnStream)
                    while (enRec.isReady(enStream)) enRec.decode(enStream)
                    val bnText = bnRec.getResult(bnStream).text
                    val enText = enRec.getResult(enStream).text
                    val partial = listOf(bnText, enText).filter { it.isNotBlank() }.joinToString(" | ")
                    if (partial.isNotBlank() && partial != lastPartial) {
                        lastPartial = partial; onPartial(partial)
                    }
                    if (bnRec.isEndpoint(bnStream) || enRec.isEndpoint(enStream)) {
                        val finalText = best(bnText, enText)
                        if (finalText.isNotBlank()) onFinal(finalText)
                        bnRec.reset(bnStream); enRec.reset(enStream)
                        lastPartial = ""
                    }
                }
                runCatching { rec.stop(); rec.release() }
                bnStream.release(); enStream.release()
                bnRec.release(); enRec.release()
            } catch (e: Exception) {
                running = false
                onError("Offline model fail boss: ${e.message}")
            }
        }
        return true
    }

    fun stop() {
        running = false
        runCatching { record?.stop() }
        record = null
    }
}
