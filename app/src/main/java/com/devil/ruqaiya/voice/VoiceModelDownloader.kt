package com.devil.ruqaiya.voice

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object VoiceModelDownloader {
    private val models = listOf(
        "bn.tar.bz2" to "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-streaming-zipformer-bn-vosk-2026-02-09.tar.bz2",
        "en.tar.bz2" to "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-streaming-zipformer-en-20M-2023-02-17.tar.bz2"
    )

    fun dir(context: Context): File =
        File(context.filesDir, "voice-models").apply { mkdirs() }

    fun status(context: Context): String {
        val parts = models.map { (name, _) ->
            val f = File(dir(context), name)
            if (f.exists() && f.length() > 1_000_000) "$name ✅ ${f.length() / 1_000_000}MB"
            else "$name ❌ nai"
        }
        return parts.joinToString("\n")
    }

    fun downloadAll(context: Context, onProgress: (String) -> Unit) {
        for ((name, url) in models) {
            val out = File(dir(context), name)
            if (out.exists() && out.length() > 1_000_000) {
                onProgress("$name agei ache ✅")
                continue
            }
            val part = File(dir(context), "$name.part")
            try {
                onProgress("$name download hocche...")
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 20000
                conn.readTimeout = 60000
                conn.instanceFollowRedirects = true
                if (conn.responseCode !in 200..299) {
                    onProgress("$name fail: HTTP ${conn.responseCode}")
                    continue
                }
                val total = conn.contentLengthLong
                var done = 0L
                conn.inputStream.use { input ->
                    part.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            if (total > 0) onProgress("$name ${done * 100 / total}%")
                        }
                    }
                }
                if (part.length() > 1_000_000 && part.renameTo(out)) {
                    onProgress("$name done ✅ ${out.length() / 1_000_000}MB")
                } else {
                    part.delete()
                    onProgress("$name fail: file choto")
                }
            } catch (e: Exception) {
                part.delete()
                onProgress("$name fail: ${e.message}")
            }
        }
        onProgress("Sesh boss:\n" + status(context))
    }
}
