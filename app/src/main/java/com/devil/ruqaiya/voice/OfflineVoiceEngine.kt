package com.devil.ruqaiya.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File
import kotlin.concurrent.thread

object OfflineVoiceEngine {
    @Volatile private var running = false
    @Volatile private var cbPartial: (String) -> Unit = {}
    @Volatile private var cbFinal: (String) -> Unit = {}
    @Volatile private var cbError: (String) -> Unit = {}
    private var record: AudioRecord? = null

    private fun find(dir: File, prefix: String): File? =
        dir.listFiles()
            ?.filter { it.name.startsWith(prefix) && it.length() > 1000 }
            ?.sortedBy { if (it.name.contains("int8")) 0 else 1 }
            ?.firstOrNull()

    fun isReady(context: Context): Boolean {
        val base = VoiceModelDownloader.dir(context)
        return listOf("bn", "en").all { lang ->
            val d = File(base, lang)
            find(d, "encoder") != null && find(d, "decoder") != null &&
            find(d, "joiner") != null && File(d, "tokens.txt").exists()
        }
    }

    private fun makeRecognizer(context: Context, lang: String): OnlineRecognizer {
        val d = File(VoiceModelDownloader.dir(context), lang)
        val config = OnlineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
            modelConfig = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig(
                    encoder = find(d, "encoder")!!.absolutePath,
                    decoder = find(d, "decoder")!!.absolutePath,
                    joiner = find(d, "joiner")!!.absolutePath
                ),
                tokens = File(d, "tokens.txt").absolutePath,
                numThreads = 2,
                debug = false,
                provider = "cpu"
            ),
            endpointConfig = EndpointConfig(),
            enableEndpoint = true,
            decodingMethod = "greedy_search"
        )
        return OnlineRecognizer(null, config)
    }

    @SuppressLint("MissingPermission")
    fun start(
        context: Context,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        if (!isReady(context)) return false
        cbPartial = onPartial; cbFinal = onFinal; cbError = onError
        if (running) return true
        running = true
        thread(name = "ruqaiya-offline-voice") {
            try {
                val bn = makeRecognizer(context, "bn")
                val en = makeRecognizer(context, "en")
                var bnStream = bn.createStream()
                var enStream = en.createStream()
                val minBuf = AudioRecord.getMinBufferSize(
                    16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                val rec = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf, 16000)
                )
                record = rec
                rec.startRecording()
                val buf = ShortArray(1600)
                var lastPartial = ""
                while (running) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n <= 0) continue
                    val samples = FloatArray(n) { buf[it] / 32768f }
                    bnStream.acceptWaveform(samples, 16000)
                    enStream.acceptWaveform(samples, 16000)
                    while (bn.isReady(bnStream)) bn.decode(bnStream)
                    while (en.isReady(enStream)) en.decode(enStream)
                    val bnText = bn.getResult(bnStream).text.trim()
                    val enText = en.getResult(enStream).text.trim()
                    val best = pickBest(bnText, enText)
                    if (best.isNotBlank() && best != lastPartial) {
                        lastPartial = best
                        cbPartial(best)
                    }
                    if (bn.isEndpoint(bnStream) || en.isEndpoint(enStream)) {
                        if (best.isNotBlank()) cbFinal(best)
                        lastPartial = ""
                        bn.reset(bnStream); en.reset(enStream)
                    }
                }
                runCatching { rec.stop(); rec.release() }
                runCatching { bnStream.release(); enStream.release() }
                runCatching { bn.release(); en.release() }
            } catch (e: Exception) {
                running = false
                cbError("Offline model fail boss: ${e.message}")
            }
        }
        return true
    }

    private fun pickBest(bn: String, en: String): String {
        if (bn.isBlank()) return en
        if (en.isBlank()) return bn
        val bnWords = bn.split(Regex("\\s+")).size
        val enWords = en.split(Regex("\\s+")).size
        return if (bnWords >= enWords) bn else en
    }

    fun stop() {
        running = false
        runCatching { record?.stop() }
        record = null
    }
}
