package com.devil.ruqaiya.voice

import android.content.Context
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File

object OfflineVoiceExtractor {
    fun extractAll(context: Context, onProgress: (String) -> Unit): String {
        val base = VoiceModelDownloader.dir(context)
        for (lang in listOf("bn", "en")) {
            val tar = File(base, "$lang.tar.bz2")
            val outDir = File(base, lang).apply { mkdirs() }
            if (outDir.walkTopDown().any { it.name == "tokens.txt" }) {
                onProgress("$lang agei khola ache ✅"); continue
            }
            if (!tar.exists()) { onProgress("$lang.tar.bz2 nai ❌"); continue }
            onProgress("$lang packet khulchi...")
            TarArchiveInputStream(BZip2CompressorInputStream(tar.inputStream().buffered())).use { tis ->
                var e = tis.nextEntry
                while (e != null) {
                    if (!e.isDirectory) {
                        val name = File(e.name).name
                        if (name.endsWith(".onnx") || name == "tokens.txt") {
                            File(outDir, name).outputStream().use { tis.copyTo(it) }
                            onProgress("$lang/$name ✅")
                        }
                    }
                    e = tis.nextEntry
                }
            }
        }
        val list = listOf("bn", "en").joinToString("\n") { lang ->
            val files = File(base, lang).listFiles()?.joinToString { "${it.name} ${it.length()/1000000}MB" } ?: "khali"
            "$lang: $files"
        }
        return "Boss packet khola sesh:\n$list"
    }
}
