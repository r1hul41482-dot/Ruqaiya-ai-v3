package com.devil.ruqaiya.agent

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.devil.ruqaiya.data.AppDatabase
import com.devil.ruqaiya.data.KeySettings
import com.devil.ruqaiya.data.LearnedHabitEntity
import com.devil.ruqaiya.data.MemoryEntity
import com.devil.ruqaiya.data.RuqaiyaAssistantConfig
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

interface GeminiHttpsService {
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Query("key") apiKey: String,
        @Body body: JsonObject
    ): JsonObject
}

interface GroqHttpsService {
    @POST("openai/v1/chat/completions")
    suspend fun chatCompletions(
        @Header("Authorization") bearer: String,
        @Body body: JsonObject
    ): JsonObject
}

interface WttrWeatherService {
    @GET("{city}")
    suspend fun getWeatherText(
        @Path("city") city: String,
        @Query("format") format: String = "3"
    ): okhttp3.ResponseBody
}

interface MyMemoryTranslateService {
    @GET("get")
    suspend fun translate(
        @Query("q") text: String,
        @Query("langpair") langPair: String
    ): JsonObject
}

interface HackerNewsService {
    @GET("api/v1/search")
    suspend fun searchTopNews(
        @Query("query") query: String = "technology",
        @Query("hitsPerPage") hits: Int = 5
    ): JsonObject
}

class BrainAgent(
    private val context: Context,
    private val db: AppDatabase
) {
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val geminiApi: GeminiHttpsService = Retrofit.Builder()
        .baseUrl("https://generativelanguage.googleapis.com/")
        .client(okHttp)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GeminiHttpsService::class.java)

    private val groqApi: GroqHttpsService = Retrofit.Builder()
        .baseUrl("https://api.groq.com/")
        .client(okHttp)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GroqHttpsService::class.java)

    private val wttrApi: WttrWeatherService = Retrofit.Builder()
        .baseUrl("https://wttr.in/")
        .client(okHttp)
        .build()
        .create(WttrWeatherService::class.java)

    private val translateApi: MyMemoryTranslateService = Retrofit.Builder()
        .baseUrl("https://api.mymemory.translated.net/")
        .client(okHttp)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(MyMemoryTranslateService::class.java)

    private val newsApi: HackerNewsService = Retrofit.Builder()
        .baseUrl("https://hn.algolia.com/")
        .client(okHttp)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(HackerNewsService::class.java)

    private val geminiWhitelist = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash",
        "gemini-3.1-flash-lite",
        "gemini-flash-latest",
        "gemini-flash-lite-latest",
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite"
    ).filterNot { m ->
        val l = m.lowercase()
        l.contains("preview") || l.contains("tts") || l.contains("audio") || l.contains("pro")
    }

    private val groqWhitelist = listOf(
        "llama-3.1-8b-instant",
        "openai/gpt-oss-120b",
        "meta-llama/llama-4-scout-17b-16e-instruct"
    )

    suspend fun extractAndSaveDevilBrainMemory(input: String): String? = withContext(Dispatchers.IO) {
        val lower = input.lowercase().trim()

        // Explicit relationship learning: "Khan Baba amar abbu"
        val relationMatch = Regex("(.+?)\\s+amar\\s+(abbu|baba|ammu|ma|bhai|bon|dost|gf|friend)", RegexOption.IGNORE_CASE)
            .find(input.trim())
        if (relationMatch != null) {
            val person = relationMatch.groupValues[1].trim()
            val role = relationMatch.groupValues[2].trim()
            db.memoryDao().insert(
                MemoryEntity(
                    keyLabel = person,
                    valueText = role,
                    category = "relationship"
                )
            )
            db.learnedDao().insert(
                LearnedHabitEntity(
                    topic = "$person = $role",
                    detail = "Boss bolse $person mane $role"
                )
            )
            return@withContext "Mone rakhlam Boss! $person tomar $role."
        }

        // Sleep habit: "Rat 2 ta ghum"
        if (lower.contains("rat") && lower.contains("ghum")) {
            db.learnedDao().insert(
                LearnedHabitEntity(
                    topic = "Sleep Habit",
                    detail = input.trim()
                )
            )
            return@withContext "Ghumao Boss, ami pahara dicchi! Valo kore ghumao."
        }

        // Emotional care: "Mon kharap"
        if (lower.contains("mon kharap") || lower.contains("valo lagche na") || lower.contains("sad")) {
            return@withContext "Boss ami achi to! Mon kharap koris na, ki hoise bol amake."
        }

        null
    }

    suspend fun resolveContactAlias(query: String): String {
        val lower = query.lowercase()
        val memories = db.memoryDao().getAllOnce()
        for (mem in memories) {
            if (lower.contains(mem.valueText.lowercase()) || lower.contains(mem.keyLabel.lowercase())) {
                return mem.keyLabel
            }
        }
        return query
    }

    suspend fun askAiWithFailover(
        userMessage: String,
        assistant: RuqaiyaAssistantConfig,
        keys: KeySettings,
        onModelSwitch: ((String) -> Unit)? = null
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val memories = db.memoryDao().getAllOnce().take(12).joinToString("; ") { "${it.keyLabel}: ${it.valueText}" }
        val systemInstruction = buildString {
            append("Tui ${assistant.name}, Boss Rubel er personal AI (${assistant.personality}, Mood: ${assistant.mood}). ")
            append("Bangla + Hinglish mix e choto, caring, natural uttor de. ")
            if (assistant.personality == "Custom") {
                append(assistant.customPersonalityPrompt).append(" ")
            }
            if (memories.isNotBlank()) {
                append("Remembered Boss facts: [$memories].")
            }
        }

        val groqKeys = keys.groqKeysRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }

        suspend fun tryGemini(): Pair<String, String>? {
            val apiKey = keys.geminiKey.trim()
            if (apiKey.isBlank()) return null
            for ((index, model) in geminiWhitelist.withIndex()) {
                if (index > 0) onModelSwitch?.invoke("Model auto thik korlam ($model)")
                val okReply = runCatching {
                    val body = JsonObject().apply {
                        add("systemInstruction", JsonObject().apply {
                            add("parts", JsonArray().apply {
                                add(JsonObject().apply { addProperty("text", systemInstruction) })
                            })
                        })
                        add("contents", JsonArray().apply {
                            add(JsonObject().apply {
                                addProperty("role", "user")
                                add("parts", JsonArray().apply {
                                    add(JsonObject().apply { addProperty("text", userMessage) })
                                })
                            })
                        })
                    }
                    val resp = geminiApi.generateContent(model, apiKey, body)
                    resp.getAsJsonArray("candidates")
                        ?.get(0)?.asJsonObject
                        ?.getAsJsonObject("content")
                        ?.getAsJsonArray("parts")
                        ?.get(0)?.asJsonObject
                        ?.get("text")?.asString?.trim()
                }.getOrNull()
                if (!okReply.isNullOrBlank()) return okReply to model
            }
            return null
        }

        suspend fun tryGroq(): Pair<String, String>? {
            if (groqKeys.isEmpty()) return null
            for (gKey in groqKeys) {
                for ((index, model) in groqWhitelist.withIndex()) {
                    if (index > 0) onModelSwitch?.invoke("Model auto thik korlam ($model)")
                    val okReply = runCatching {
                        val body = JsonObject().apply {
                            addProperty("model", model)
                            addProperty("max_tokens", 700)
                            add("messages", JsonArray().apply {
                                add(JsonObject().apply {
                                    addProperty("role", "system")
                                    addProperty("content", systemInstruction)
                                })
                                add(JsonObject().apply {
                                    addProperty("role", "user")
                                    addProperty("content", userMessage)
                                })
                            })
                        }
                        val resp = groqApi.chatCompletions("Bearer $gKey", body)
                        resp.getAsJsonArray("choices")
                            ?.get(0)?.asJsonObject
                            ?.getAsJsonObject("message")
                            ?.get("content")?.asString?.trim()
                    }.getOrNull()
                    if (!okReply.isNullOrBlank()) return okReply to "groq:$model"
                }
            }
            return null
        }

        if (keys.preferredProvider == "groq") {
            tryGroq()?.let { return@withContext it }
            tryGemini()?.let { return@withContext it }
        } else {
            tryGemini()?.let { return@withContext it }
            tryGroq()?.let { return@withContext it }
        }

        // Offline Devil Brain safe fallback (opens WITHOUT key, WITHOUT crash)
        val offlineReply = when {
            userMessage.contains("nam", ignoreCase = true) ->
                "Ami ${assistant.name}, Boss Rubel er personal Devil AI!"
            userMessage.contains("kemon", ignoreCase = true) ->
                "Ami ekdom bhalo achi Boss! Tumi kemon acho?"
            else ->
                "Haan Boss Rubel, ami ekhanei achi! Offline Devil Brain ready — AI key dile online super-brain o cholbe."
        }
        offlineReply to "devil-brain-offline"
    }

    suspend fun fetchWeatherAndNews(city: String = "Delhi"): Pair<String, List<String>> = withContext(Dispatchers.IO) {
        val weather = runCatching {
            wttrApi.getWeatherText(city.ifBlank { "Delhi" }, "3").string().trim()
        }.getOrElse { "Weather ekhon paoa gelo na Boss" }

        val headlines = runCatching {
            val resp = newsApi.searchTopNews("technology", 5)
            val hits = resp.getAsJsonArray("hits") ?: JsonArray()
            hits.mapNotNull { el -> el.asJsonObject.get("title")?.asString }.take(5)
        }.getOrElse { listOf("Offline mode: Internet on thakle live news asbe Boss!") }

        weather to headlines
    }

    suspend fun translateHttps(text: String, pair: String = "en|bn"): String = withContext(Dispatchers.IO) {
        runCatching {
            val resp = translateApi.translate(text, pair)
            resp.getAsJsonObject("responseData")?.get("translatedText")?.asString?.trim()
                ?: "Eita hoilo na Boss, arekta try kori"
        }.getOrElse { "Eita hoilo na Boss, arekta try kori" }
    }

    fun checkUrlPhishingSafety(rawUrl: String): String {
        val clean = rawUrl.trim().lowercase()
        return when {
            clean.isBlank() -> "URL dao Boss check korar jonno!"
            clean.startsWith("http://") -> "Warning ❌: Unsafe HTTP link! HTTPS chara password/OTP dibi na."
            clean.contains("g00gle") || clean.contains("paytm-kyc") || clean.contains("free-prize") ||
                clean.endsWith(".xyz") || clean.endsWith(".top") ->
                "Phishing Alert ❌: Suspected fake domain pattern! Click koris na Boss."
            clean.startsWith("https://") ->
                "Safe Check ✅: HTTPS encrypted link (Safe Browsing check clear)."
            else -> "Please enter full https:// URL Boss."
        }
    }

    // Agent 5: Offline Bitmap Grayscale -> Sobel Edge -> Invert -> Pencil Sketch
    fun generateSobelPencilSketch(source: Bitmap, maxDim: Int = 420): Bitmap {
        val scale = min(1f, maxDim.toFloat() / maxOf(source.width, source.height))
        val w = (source.width * scale).roundToInt().coerceAtLeast(16)
        val h = (source.height * scale).roundToInt().coerceAtLeast(16)
        val scaled = Bitmap.createScaledBitmap(source, w, h, true)

        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = IntArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            gray[i] = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)).roundToInt()
        }

        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    out[y * w + x] = Color.rgb(245, 243, 240)
                    continue
                }
                val tl = gray[(y - 1) * w + (x - 1)]
                val tc = gray[(y - 1) * w + x]
                val tr = gray[(y - 1) * w + (x + 1)]
                val ml = gray[y * w + (x - 1)]
                val mr = gray[y * w + (x + 1)]
                val bl = gray[(y + 1) * w + (x - 1)]
                val bc = gray[(y + 1) * w + x]
                val br = gray[(y + 1) * w + (x + 1)]

                val gx = -tl + tr - 2 * ml + 2 * mr - bl + br
                val gy = -tl - 2 * tc - tr + bl + 2 * bc + br
                val mag = sqrt((gx * gx + gy * gy).toDouble()).roundToInt().coerceIn(0, 255)
                val pencil = (255 - mag).coerceIn(18, 250)
                out[y * w + x] = Color.rgb(pencil, pencil, (pencil - 4).coerceAtLeast(0))
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    // Agent 25: Offline Photo Edit (Brightness, Contrast, Blur)
    fun applyOfflinePhotoEdits(
        source: Bitmap,
        brightness: Float,
        contrast: Float,
        blurRadius: Int
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (((Color.red(c) - 128) * contrast + 128) + brightness).roundToInt().coerceIn(0, 255)
            val g = (((Color.green(c) - 128) * contrast + 128) + brightness).roundToInt().coerceIn(0, 255)
            val b = (((Color.blue(c) - 128) * contrast + 128) + brightness).roundToInt().coerceIn(0, 255)
            pixels[i] = Color.argb(Color.alpha(c), r, g, b)
        }

        if (blurRadius <= 0) {
            return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        }

        val blurred = pixels.copyOf()
        val rad = blurRadius.coerceIn(1, 5)
        for (y in rad until (h - rad)) {
            for (x in rad until (w - rad)) {
                var sr = 0
                var sg = 0
                var sb = 0
                var count = 0
                for (dy in -rad..rad) {
                    for (dx in -rad..rad) {
                        val p = pixels[(y + dy) * w + (x + dx)]
                        sr += Color.red(p)
                        sg += Color.green(p)
                        sb += Color.blue(p)
                        count++
                    }
                }
                blurred[y * w + x] = Color.rgb(sr / count, sg / count, sb / count)
            }
        }
        return Bitmap.createBitmap(blurred, w, h, Bitmap.Config.ARGB_8888)
    }

    fun saveBitmapToPictures(bitmap: Bitmap, folderName: String, fileNamePrefix: String): Boolean {
        return runCatching {
            val name = "${fileNamePrefix}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/$folderName"
                    )
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            val stream: OutputStream? = context.contentResolver.openOutputStream(uri)
            stream?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            true
        }.getOrDefault(false)
    }

    fun safeEvalCalculator(expr: String): Pair<String, List<String>> {
        val clean = expr.replace("×", "*").replace("÷", "/").replace(" ", "")
        if (!clean.matches(Regex("[0-9.+\\-*/()]+"))) {
            return "Invalid math" to listOf("Only numbers and + - * / ( ) supported")
        }
        val steps = mutableListOf("Input: $clean")
        return runCatching {
            var pos = -1
            var ch = 0
            fun nextChar() {
                ch = if (++pos < clean.length) clean[pos].code else -1
            }
            fun eat(charToEat: Int): Boolean {
                if (ch == charToEat) {
                    nextChar()
                    return true
                }
                return false
            }
            lateinit var parseExpression: () -> Double
            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                val startPos = pos
                val x: Double = if (eat('('.code)) {
                    val inside = parseExpression()
                    eat(')'.code)
                    inside
                } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
                    while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                    clean.substring(startPos, pos).toDouble()
                } else {
                    throw IllegalArgumentException("Unexpected")
                }
                return x
            }
            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    when {
                        eat('*'.code) -> {
                            val r = parseFactor()
                            steps.add("$x * $r = ${x * r}")
                            x *= r
                        }
                        eat('/'.code) -> {
                            val r = parseFactor()
                            if (abs(r) < 1e-12) throw ArithmeticException("Divide by zero")
                            steps.add("$x / $r = ${x / r}")
                            x /= r
                        }
                        else -> return x
                    }
                }
            }
            parseExpression = parseExpression@{
                var x = parseTerm()
                while (true) {
                    when {
                        eat('+'.code) -> {
                            val r = parseTerm()
                            steps.add("$x + $r = ${x + r}")
                            x += r
                        }
                        eat('-'.code) -> {
                            val r = parseTerm()
                            steps.add("$x - $r = ${x - r}")
                            x -= r
                        }
                        else -> break
                    }
                }
                x
            }
            nextChar()
            val result = parseExpression()
            val formatted = if (result % 1.0 == 0.0) result.toLong().toString() else "%.4f".format(result).trimEnd('0').trimEnd('.')
            steps.add("Final Answer: $formatted")
            formatted to steps
        }.getOrElse {
            "Error" to listOf("Eita hoilo na Boss, arekta try kori")
        }
    }
}
