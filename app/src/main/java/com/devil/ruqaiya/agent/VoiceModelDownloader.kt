package com.devil.ruqaiya.agent

import android.content.Context
import java.io.File
import java.net.URL

object VoiceModelDownloader {
    private val files = listOf(
        Triple("bn", "encoder.onnx", "https://huggingface.co/csukuangfj2/sherpa-onnx-streaming-zipformer-bn-vosk-2026-02-09/resolve/main/encoder.onnx"),
        Triple("bn", "decoder.onnx", "https://huggingface.co/csukuangfj2/sherpa-onnx-streaming-zipformer-bn-vosk-2026-02-09/resolve/main/decoder.onnx"),
        Triple("bn", "joiner.onnx", "https://huggingface.co/csukuangfj2/sherpa-onnx-streaming-zipformer-bn-vosk-2026-02-09/resolve/main/joiner.onnx"),
        Triple("bn", "tokens.txt", "https://huggingface.co/csukuangfj2/sherpa-onnx-streaming-zipformer-bn-vosk-2026-02-09/resolve/main/tokens.txt"),
        Triple("en", "encoder.onnx", "https://huggingface.co/csukuangfj/sherpa-onnx-streaming-zipformer-en-20M-2023-02-17/resolve/main/encoder-epoch-99-avg-1.int8.onnx"),
        Triple("en", "decoder.onnx", "https://huggingface.co/csukuangfj/sherpa-onnx-streaming-zipformer-en-20M-2023-02-17/resolve/main/decoder-epoch-99-avg-1.int8.onnx"),
        Triple("en", "joiner.onnx", "https://huggingface.co/csukuangfj/sherpa-onnx-streaming-zipformer-en-20M-2023-02-17/resolve/main/joiner-epoch-99-avg-1.int8.onnx"),
        Triple("en", "tokens.txt", "https://huggingface.co/csukuangfj/sherpa-onnx-streaming-zipformer-en-20M-2023-02-17/resolve/main/tokens.txt")
    )

    fun modelDir(context: Context, lang: String): File =
        File(context.filesDir, "voice-models/$lang")

    fun isReady(context: Context): Boolean = files.all {
        val f = File(modelDir(context, it.first), it.second)
        f.exists() && f.length() > 1000
    }

    fun downloadAll(context: Context, onProgress: (String) -> Unit): Boolean {
        return try {
            files.forEachIndexed { index, (lang, name, url) ->
                val dir = modelDir(context, lang).apply { mkdirs() }
                val dest = File(dir, name)
                if (dest.exists() && dest.length() > 1000) {
                    onProgress("Skip $lang/$name (${index + 1}/${files.size})")
                    return@forEachIndexed
                }
                onProgress("Downloading $lang/$name (${index + 1}/${files.size})...")
                val part = File(dir, "$name.part")
                URL(url).openStream().use { input ->
                    part.outputStream().use { output -> input.copyTo(output) }
                }
                if (part.length() < 1000) error("$name download hoyni")
                if (dest.exists()) dest.delete()
                part.renameTo(dest)
            }
            onProgress("Boss model ready, Bangla + English!")
            true
        } catch (e: Exception) {
            onProgress("Download fail boss: ${e.message}")
            false
        }
    }
}
