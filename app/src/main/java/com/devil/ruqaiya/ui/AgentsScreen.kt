package com.devil.ruqaiya.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.devil.ruqaiya.agent.AgentManager
import com.devil.ruqaiya.agent.VoiceModelDownloader
import com.devil.ruqaiya.data.ALL_30_AGENT_NAMES
import com.devil.ruqaiya.data.AppDataSnapshot
import com.devil.ruqaiya.service.RuqaiyaAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AgentsScreen(
    agentManager: AgentManager,
    snapshot: AppDataSnapshot,
    initialAgentId: Int,
    onNavigateChat: () -> Unit
) {
    var selectedAgent by remember(initialAgentId) { mutableIntStateOf(initialAgentId.coerceIn(1, 30)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0814))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "30 Real Native Agents",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFBBF24)
        )

        var agentSearch by remember { mutableStateOf("") }
        OutlinedTextField(
            value = agentSearch,
            onValueChange = { agentSearch = it },
            placeholder = { Text("Agent khujo... jemon voice, memory, website", color = Color(0xFFA7A3B8), fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        val shownAgents = ALL_30_AGENT_NAMES.filter {
            agentSearch.isBlank() || it.second.contains(agentSearch, true) || it.first.toString() == agentSearch.trim()
        }
        if (shownAgents.isEmpty()) {
            Text("Boss ei naam e agent nai", color = Color(0xFFFBBF24), fontSize = 13.sp)
        }
        shownAgents.chunked(3).forEach { rowAgents ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowAgents.forEach { (id, title) ->
                    val active = selectedAgent == id
                    Column(
                        modifier = Modifier.weight(1f)
                            .background(if (active) Color(0xFFF59E0B) else Color(0xFF1A1430), RoundedCornerShape(14.dp))
                            .border(1.dp, if (active) Color(0xFFFDE68A) else Color(0xFF33265A), RoundedCornerShape(14.dp))
                            .clickable { selectedAgent = id }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Text("#$id", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            color = if (active) Color(0xFF0B0814) else Color(0xFFFBBF24))
                        Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                            color = if (active) Color(0xFF0B0814) else Color.White)
                    }
                }
                repeat(3 - rowAgents.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }

        AgentWorkspaceCard(
            agentId = selectedAgent,
            agentManager = agentManager,
            snapshot = snapshot,
            onNavigateChat = onNavigateChat
        )

        Spacer(modifier = Modifier.height(74.dp))
    }
}

@Composable
private fun AgentWorkspaceCard(
    agentId: Int,
    agentManager: AgentManager,
    snapshot: AppDataSnapshot,
    onNavigateChat: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151026)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.45f), RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val agentName = ALL_30_AGENT_NAMES.find { it.first == agentId }?.second ?: "Agent"
            Text(
                text = "Agent #$agentId · $agentName",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            when (agentId) {
                1, 2 -> {
                    Text(
                        text = if (agentId == 1) "Gemini / Groq GF Mode Chat with Room History" else "SpeechRecognizer (bn-BD) Continuous + 10 Voices + WakeWordService",
                        color = Color(0xFFC4B5FD),
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = onNavigateChat,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                    ) { Text("Open Chat & Voice", color = Color.White) }
                    if (agentId == 2) {
                        val ctx = LocalContext.current
                        val scope = rememberCoroutineScope()
                        var modelStatus by remember {
                            mutableStateOf(if (VoiceModelDownloader.isReady(ctx)) "Model ready boss" else "Model download kora nai (~140MB)")
                        }
                        Text(modelStatus, color = Color(0xFF34D399), fontSize = 12.sp)
                        Button(
                            onClick = {
                                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    VoiceModelDownloader.downloadAll(ctx) { msg ->
                                        scope.launch(kotlinx.coroutines.Dispatchers.Main) { modelStatus = msg }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34D399))
                        ) { Text("Download Bangla+English Voice Model", color = Color(0xFF0B0814), fontWeight = FontWeight.Bold) }
                    }
                }

                3 -> {
                    val memories by agentManager.memories.collectAsState()
                    val learned by agentManager.learnedItems.collectAsState()
                    var memKey by remember { mutableStateOf("") }
                    var memVal by remember { mutableStateOf("") }
                    AgentInput("Key (e.g. Khan Baba)", memKey) { memKey = it }
                    AgentInput("Value (e.g. Abbu)", memVal) { memVal = it }
                    Button(
                        onClick = {
                            if (memKey.isNotBlank() && memVal.isNotBlank()) {
                                agentManager.sendChatOrCommand("${memKey.trim()} amar ${memVal.trim()}")
                                memKey = ""
                                memVal = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                    ) { Text("Save to Devil Brain", color = Color(0xFF0B0814), fontWeight = FontWeight.Bold) }
                    Text("Saved Memories: ${memories.size} | Habits: ${learned.size}", color = Color(0xFF34D399), fontSize = 12.sp)
                    memories.take(5).forEach { m ->
                        Text("• ${m.keyLabel} -> ${m.valueText}", color = Color.White, fontSize = 12.sp)
                    }
                }

                4 -> {
                    val html by agentManager.generatedHtml.collectAsState()
                    var prompt by remember { mutableStateOf("Dark purple portfolio website for Boss Rubel") }
                    AgentInput("Website Prompt", prompt) { prompt = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { agentManager.generateWebsiteHtml(prompt) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                        ) { Text("Build HTML", color = Color.White) }
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(html))
                            agentManager.announce("HTML copy holo Boss!", speakToo = false)
                        }) { Text("Copy", color = Color(0xFFFBBF24)) }
                        OutlinedButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/html"
                                putExtra(Intent.EXTRA_TEXT, html)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(Intent.createChooser(send, "Share HTML").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }) { Text("Share", color = Color(0xFF22D3EE)) }
                    }
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .border(1.dp, Color(0xFF33265A), RoundedCornerShape(12.dp))
                    )
                }

                5 -> {
                    var sketchBitmap by remember { mutableStateOf<Bitmap?>(null) }
                    var progress by remember { mutableFloatStateOf(1f) }
                    var playing by remember { mutableStateOf(false) }
                    var speed by remember { mutableIntStateOf(2) }

                    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        uri?.let {
                            context.contentResolver.openInputStream(it)?.use { stream ->
                                val src = BitmapFactory.decodeStream(stream)
                                if (src != null) {
                                    sketchBitmap = agentManager.brainAgent.generateSobelPencilSketch(src)
                                    progress = 0.05f
                                    playing = true
                                    agentManager.announce("Sobel Pencil Sketch banano suru holo Boss!")
                                }
                            }
                        }
                    }

                    LaunchedEffect(playing, speed, sketchBitmap) {
                        while (playing && sketchBitmap != null && progress < 1f) {
                            delay((90L / speed).coerceAtLeast(12L))
                            progress = (progress + 0.02f).coerceAtMost(1f)
                            if (progress >= 1f) playing = false
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { picker.launch("image/*") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                        ) { Text("Pick Photo", color = Color(0xFF0B0814), fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { playing = !playing }) {
                            Text(if (playing) "Pause" else "Play", color = Color.White)
                        }
                        sketchBitmap?.let { bmp ->
                            OutlinedButton(onClick = {
                                agentManager.saveEditedBitmap(bmp, "RuqaiyaSketch", "sketch")
                            }) { Text("Save PNG", color = Color(0xFF34D399)) }
                        }
                    }

                    Text("Draw Speed: ${speed}x (${(progress * 100).toInt()}%)", color = Color(0xFFC4B5FD), fontSize = 12.sp)
                    Slider(value = speed.toFloat(), onValueChange = { speed = it.toInt().coerceIn(1, 8) }, valueRange = 1f..8f)

                    sketchBitmap?.let { bmp ->
                        val revealH = (bmp.height * progress).toInt().coerceIn(1, bmp.height)
                        val cropped = Bitmap.createBitmap(bmp, 0, 0, bmp.width, revealH)
                        Image(
                            bitmap = cropped.asImageBitmap(),
                            contentDescription = "Sobel Sketch",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .background(Color.White, RoundedCornerShape(12.dp))
                        )
                    } ?: Text("Offline Bitmap Grayscale -> Sobel Edge -> Invert -> Pencil ready.", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }

                6 -> {
                    val writeOut by agentManager.writeOutput.collectAsState()
                    var topic by remember { mutableStateOf("") }
                    var mode by remember { mutableStateOf("Notes") }
                    AgentInput("Topic (Essay, CV, Caption, Code)", topic) { topic = it }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Notes", "Essay", "CV", "Caption", "Code")) { m ->
                            Text(
                                text = m,
                                fontSize = 12.sp,
                                color = if (mode == m) Color(0xFF0B0814) else Color.White,
                                modifier = Modifier
                                    .background(if (mode == m) Color(0xFFF59E0B) else Color(0xFF221A3D), RoundedCornerShape(8.dp))
                                    .clickable { mode = m }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Button(
                        onClick = { agentManager.generateWriteContent(topic.ifBlank { "Ruqaiya Intro" }, mode) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                    ) { Text("Generate $mode", color = Color.White) }
                    if (writeOut.isNotBlank()) {
                        Text(writeOut, color = Color.White, fontSize = 12.sp)
                    }
                }

                7 -> {
                    val todos by agentManager.todos.collectAsState()
                    var title by remember { mutableStateOf("") }
                    AgentInput("Reminder / To-Do / Note", title) { title = it }
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                agentManager.sendChatOrCommand("Kal mone koray de: $title")
                                title = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                    ) { Text("Save + Schedule WorkManager", color = Color(0xFF0B0814), fontWeight = FontWeight.Bold) }
                    todos.take(8).forEach { item ->
                        Text("• [${item.kind}] ${item.title}", color = Color.White, fontSize = 12.sp)
                    }
                }

                8 -> {
                    Text("SAFE ONLY Cyber Defense Theory Cards", color = Color(0xFF34D399), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    val cards = listOf(
                        "1. Phishing Detection: Fake URLs use typos (g00gle, http://) and urgency. Always verify HTTPS & domain.",
                        "2. Strong Passwords: Use 14+ random characters, unique per app, never share OTP or PIN.",
                        "3. Two-Factor Auth (2FA): Prefer Authenticator app / passkey over SMS when possible.",
                        "4. Defender Checklist: Keep OS updated, audit app permissions, disable unknown Accessibility services."
                    )
                    cards.forEach { line ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1F1638))) {
                            Text(line, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                        }
                    }
                }

                9 -> {
                    var songQuery by remember { mutableStateOf("Bangla Lo-Fi Mood Playlist") }
                    AgentInput("Song / Mood", songQuery) { songQuery = it }
                    Button(
                        onClick = { agentManager.openYouTubeSearch(songQuery) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                    ) { Text("Play on YouTube", color = Color.White) }
                }

                10 -> {
                    val weather by agentManager.weatherText.collectAsState()
                    val news by agentManager.newsHeadlines.collectAsState()
                    var city by remember { mutableStateOf("Delhi") }
                    AgentInput("City", city) { city = it }
                    Button(
                        onClick = { agentManager.refreshNewsAndWeather(city) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE))
                    ) { Text("Fetch Live Weather + News", color = Color(0xFF0B0814), fontWeight = FontWeight.Bold) }
                    Text("Weather: $weather", color = Color(0xFFFDE68A), fontSize = 13.sp)
                    news.forEach { n -> Text("• $n", color = Color.White, fontSize = 12.sp) }
                }

                11 -> {
                    var text by remember { mutableStateOf("") }
                    var translated by remember { mutableStateOf("") }
                    var pair by remember { mutableStateOf("en|bn") }
                    AgentInput("Text to Translate", text) { text = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("en|bn" to "EN->BN", "bn|en" to "BN->EN", "en|hi" to "EN->HI").forEach { (p, lbl) ->
                            Text(
                                lbl,
                                color = if (pair == p) Color(0xFF0B0814) else Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .background(if (pair == p) Color(0xFFF59E0B) else Color(0xFF221A3D), RoundedCornerShape(8.dp))
                                    .clickable { pair = p }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Button(onClick = {
                        scope.launch {
                            translated = agentManager.brainAgent.translateHttps(text, pair)
                            agentManager.announce(translated)
                        }
                    }) { Text("Translate (MyMemory HTTPS)") }
                    if (translated.isNotBlank()) Text(translated, color = Color(0xFF34D399), fontSize = 14.sp)
                }

                12 -> {
                    var expr by remember { mutableStateOf("250*4+120") }
                    var answer by remember { mutableStateOf("") }
                    var steps by remember { mutableStateOf<List<String>>(emptyList()) }
                    AgentInput("Math Expression", expr) { expr = it }
                    Button(onClick = {
                        val (ans, st) = agentManager.brainAgent.safeEvalCalculator(expr)
                        answer = ans
                        steps = st
                        agentManager.announce("Answer holo $ans Boss")
                    }) { Text("Calculate") }
                    if (answer.isNotBlank()) {
                        Text("Result: $answer", color = Color(0xFFFBBF24), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        steps.forEach { s -> Text(s, color = Color(0xFFC4B5FD), fontSize = 11.sp) }
                    }
                }

                13 -> {
                    var topic by remember { mutableStateOf("Networking Basics") }
                    var quizOut by remember { mutableStateOf("") }
                    var timerSec by remember { mutableIntStateOf(60) }
                    var timerRunning by remember { mutableStateOf(false) }
                    LaunchedEffect(timerRunning) {
                        while (timerRunning && timerSec > 0) {
                            delay(1000)
                            timerSec--
                        }
                        timerRunning = false
                    }
                    AgentInput("Study Topic", topic) { topic = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            scope.launch {
                                val (res, _) = agentManager.brainAgent.askAiWithFailover(
                                    "Create 5 quick MCQs + 2 flashcards on $topic",
                                    snapshot.assistant,
                                    snapshot.keys
                                )
                                quizOut = res
                            }
                        }) { Text("5 MCQ + Flashcard") }
                        OutlinedButton(onClick = { timerRunning = !timerRunning }) {
                            Text("Timer: ${timerSec}s", color = Color(0xFFFBBF24))
                        }
                    }
                    if (quizOut.isNotBlank()) Text(quizOut, color = Color.White, fontSize = 12.sp)
                }

                14 -> {
                    val entries by agentManager.budgetEntries.collectAsState()
                    var title by remember { mutableStateOf("") }
                    var amt by remember { mutableStateOf("") }
                    AgentInput("Expense Title", title) { title = it }
                    AgentInput("Amount (Taka)", amt) { amt = it }
                    Button(onClick = {
                        val value = amt.toDoubleOrNull()
                        if (value != null) {
                            agentManager.addBudgetEntry(title.ifBlank { "Khoroch" }, value)
                            title = ""
                            amt = ""
                        }
                    }) { Text("Save Khoroch to Room") }
                    val total = entries.sumOf { it.amount }
                    Text("Total Expense: ₹/${total.toInt()} (${entries.size} entries)", color = Color(0xFFFBBF24), fontWeight = FontWeight.Bold)
                    Canvas(modifier = Modifier.fillMaxWidth().height(90.dp)) {
                        val maxVal = (entries.maxOfOrNull { it.amount } ?: 1.0).coerceAtLeast(1.0)
                        entries.take(7).forEachIndexed { index, e ->
                            val barH = ((e.amount / maxVal) * size.height).toFloat().coerceAtLeast(10f)
                            drawRect(
                                color = Color(0xFF8B5CF6),
                                topLeft = Offset(index * 48f, size.height - barH),
                                size = Size(32f, barH)
                            )
                        }
                    }
                }

                15 -> {
                    var weightKg by remember { mutableStateOf("65") }
                    var heightCm by remember { mutableStateOf("170") }
                    var bmiOut by remember { mutableStateOf("") }
                    AgentInput("Weight (kg)", weightKg) { weightKg = it }
                    AgentInput("Height (cm)", heightCm) { heightCm = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val w = weightKg.toFloatOrNull() ?: 65f
                            val h = (heightCm.toFloatOrNull() ?: 170f) / 100f
                            val bmi = w / (h * h)
                            bmiOut = "BMI: %.1f — Balanced Diet + 20min Walk".format(bmi)
                            agentManager.announce(bmiOut)
                        }) { Text("Check BMI") }
                        OutlinedButton(onClick = { agentManager.enableWaterReminder2Hours() }) {
                            Text("Water 2h Reminder", color = Color(0xFF22D3EE))
                        }
                    }
                    if (bmiOut.isNotBlank()) Text(bmiOut, color = Color(0xFF34D399), fontSize = 13.sp)
                }

                16 -> {
                    var currentJoke by remember { mutableStateOf(agentManager.localJokes20.first()) }
                    Text(currentJoke, color = Color(0xFFFDE68A), fontSize = 14.sp)
                    Button(onClick = {
                        currentJoke = agentManager.localJokes20.random()
                        agentManager.voiceAgent.speak(currentJoke)
                    }) { Text("Next Joke + Speak") }
                }

                17 -> {
                    var targetName by remember { mutableStateOf("Khan Baba") }
                    AgentInput("WhatsApp Search Contact", targetName) { targetName = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            agentManager.sendChatOrCommand("WhatsApp kholo $targetName ke search koro")
                        }) { Text("Run WhatsApp Search") }
                        OutlinedButton(onClick = {
                            RuqaiyaAccessibilityService.openAccessibilitySettings(context)
                        }) { Text("Accessibility Settings", color = Color(0xFF22D3EE)) }
                    }
                }

                18 -> {
                    val pcOut by agentManager.pcStatusOutput.collectAsState()
                    var hostIp by remember(snapshot.pcHostIp) { mutableStateOf(snapshot.pcHostIp) }
                    var cmd by remember { mutableStateOf("SCREENSHOT") }
                    var showRiskyConfirm by remember { mutableStateOf(false) }

                    AgentInput("PC IP Address", hostIp) { hostIp = it }
                    AgentInput("PC Command", cmd) { cmd = it }
                    Button(onClick = { showRiskyConfirm = true }) { Text("Send Socket Command") }
                    Text("PC Status: $pcOut", color = Color(0xFFC4B5FD), fontSize = 12.sp)

                    if (showRiskyConfirm) {
                        AlertDialog(
                            onDismissRequest = { showRiskyConfirm = false },
                            title = { Text("Boss eita risky, korbo?") },
                            text = { Text("Run '$cmd' on PC $hostIp:${snapshot.pcPort}?") },
                            confirmButton = {
                                TextButton(onClick = {
                                    showRiskyConfirm = false
                                    agentManager.sendPcSocketCommand(hostIp, snapshot.pcPort, cmd)
                                }) { Text("Haan Kor") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showRiskyConfirm = false }) { Text("Na") }
                            }
                        )
                    }
                }

                19 -> {
                    Text(
                        "Real Jarvis WakeWordService: Silent notification 'Ruqaiya sunche...', Screen OFF wake, Battery <20% auto OFF.",
                        color = Color(0xFFC4B5FD),
                        fontSize = 12.sp
                    )
                    Button(onClick = {
                        agentManager.setWakeWordServiceEnabled(!snapshot.wakeWordServiceOn)
                    }) {
                        Text(if (snapshot.wakeWordServiceOn) "Stop Jarvis Service" else "Start Jarvis Service")
                    }
                }

                20 -> {
                    val videoCaptureLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.StartActivityForResult()
                    ) {
                        agentManager.announce("Video record completed Boss!")
                    }
                    Text("CameraX Video / Reels Recorder -> Saves to Pictures/RuqaiyaVideo", color = Color(0xFFC4B5FD), fontSize = 12.sp)
                    Button(onClick = {
                        runCatching {
                            val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE)
                            videoCaptureLauncher.launch(intent)
                        }.onFailure { agentManager.safeFriendlyFail() }
                    }) { Text("Record Video / Reels") }
                }

                21 -> {
                    var product by remember { mutableStateOf("Wireless Earbuds") }
                    AgentInput("Product Name", product) { product = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { agentManager.openShoppingSearch("Amazon", product) }) { Text("Amazon") }
                        Button(onClick = { agentManager.openShoppingSearch("Flipkart", product) }) { Text("Flipkart") }
                    }
                }

                22 -> {
                    var to by remember { mutableStateOf("") }
                    var subject by remember { mutableStateOf("") }
                    var body by remember { mutableStateOf("") }
                    var confirmSend by remember { mutableStateOf(false) }

                    AgentInput("To Email", to) { to = it }
                    AgentInput("Subject", subject) { subject = it }
                    AgentInput("Message Body", body) { body = it }
                    Button(onClick = { confirmSend = true }) { Text("Send Email (Confirm)") }

                    if (confirmSend) {
                        AlertDialog(
                            onDismissRequest = { confirmSend = false },
                            title = { Text("Boss Email pathabo?") },
                            text = { Text("Send email to $to?") },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirmSend = false
                                    agentManager.openGmailComposeAfterConfirm(to, subject, body)
                                }) { Text("Haan Send") }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmSend = false }) { Text("Cancel") }
                            }
                        )
                    }
                }

                23 -> {
                    var dest by remember { mutableStateOf("Nearby Petrol Pump & ATM") }
                    AgentInput("Destination / Search", dest) { dest = it }
                    Button(onClick = { agentManager.openGoogleMapsRoute(dest) }) {
                        Text("Open Google Maps")
                    }
                }

                24 -> {
                    val out by agentManager.terminalOutput.collectAsState()
                    var script by remember { mutableStateOf("echo 'Boss Rubel Termux Ready' && uname -a") }
                    var confirmRun by remember { mutableStateOf(false) }

                    AgentInput("Shell / Git Command", script) { script = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { confirmRun = true }) { Text("Run Local (Confirm)") }
                        OutlinedButton(onClick = { agentManager.launchTermuxIntent(script) }) {
                            Text("Send to Termux", color = Color(0xFF22D3EE))
                        }
                    }
                    Text(out, color = Color(0xFF34D399), fontSize = 11.sp)

                    if (confirmRun) {
                        AlertDialog(
                            onDismissRequest = { confirmRun = false },
                            title = { Text("Boss eita risky, run korbo?") },
                            text = { Text(script) },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirmRun = false
                                    agentManager.runShellAfterConfirm(script)
                                }) { Text("Run") }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmRun = false }) { Text("Cancel") }
                            }
                        )
                    }
                }

                25 -> {
                    var origBmp by remember { mutableStateOf<Bitmap?>(null) }
                    var editedBmp by remember { mutableStateOf<Bitmap?>(null) }
                    var brightness by remember { mutableFloatStateOf(0f) }
                    var contrast by remember { mutableFloatStateOf(1f) }
                    var blur by remember { mutableIntStateOf(0) }

                    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                        uri?.let {
                            context.contentResolver.openInputStream(it)?.use { st ->
                                val bmp = BitmapFactory.decodeStream(st)
                                if (bmp != null) {
                                    origBmp = Bitmap.createScaledBitmap(bmp, 360, 360, true)
                                    editedBmp = origBmp
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { imgPicker.launch("image/*") }) { Text("Select Photo") }
                        editedBmp?.let { bmp ->
                            OutlinedButton(onClick = {
                                agentManager.saveEditedBitmap(bmp, "RuqaiyaEdit", "edited")
                            }) { Text("Save PNG", color = Color(0xFF34D399)) }
                        }
                    }

                    Text("Brightness: ${brightness.toInt()}", color = Color.White, fontSize = 12.sp)
                    Slider(value = brightness, onValueChange = {
                        brightness = it
                        origBmp?.let { o -> editedBmp = agentManager.brainAgent.applyOfflinePhotoEdits(o, brightness, contrast, blur) }
                    }, valueRange = -80f..80f)

                    Text("Contrast: ${"%.1f".format(contrast)}", color = Color.White, fontSize = 12.sp)
                    Slider(value = contrast, onValueChange = {
                        contrast = it
                        origBmp?.let { o -> editedBmp = agentManager.brainAgent.applyOfflinePhotoEdits(o, brightness, contrast, blur) }
                    }, valueRange = 0.5f..2.0f)

                    Text("Blur: $blur", color = Color.White, fontSize = 12.sp)
                    Slider(value = blur.toFloat(), onValueChange = {
                        blur = it.toInt()
                        origBmp?.let { o -> editedBmp = agentManager.brainAgent.applyOfflinePhotoEdits(o, brightness, contrast, blur) }
                    }, valueRange = 0f..4f)

                    editedBmp?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Edited",
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                    }
                }

                26 -> {
                    val report by agentManager.securityReport.collectAsState()
                    var urlInput by remember { mutableStateOf("https://google.com") }
                    var urlCheckMsg by remember { mutableStateOf("") }

                    AgentInput("Phishing URL Check", urlInput) { urlInput = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            urlCheckMsg = agentManager.brainAgent.checkUrlPhishingSafety(urlInput)
                            agentManager.announce(urlCheckMsg)
                        }) { Text("Check URL") }
                        OutlinedButton(onClick = { agentManager.scanInstalledAppsSecurity() }) {
                            Text("Scan Installed Apps", color = Color(0xFFFBBF24))
                        }
                    }
                    if (urlCheckMsg.isNotBlank()) Text(urlCheckMsg, color = Color(0xFF34D399), fontSize = 12.sp)
                    report.take(6).forEach { app ->
                        Text("${app.appName}: ${app.sensitivePermissions.joinToString().ifBlank { "Clean" }}", color = Color.White, fontSize = 11.sp)
                    }
                }

                27 -> {
                    val contacts by agentManager.contactsList.collectAsState()
                    var cName by remember { mutableStateOf("") }
                    var cPhone by remember { mutableStateOf("") }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { agentManager.loadDeviceContacts() }) { Text("Load Contacts") }
                        OutlinedButton(onClick = { agentManager.callContactByName(cName.ifBlank { "Khan Baba" }) }) {
                            Text("Call", color = Color(0xFF34D399))
                        }
                    }
                    AgentInput("Contact Name", cName) { cName = it }
                    AgentInput("Phone Number", cPhone) { cPhone = it }
                    Button(onClick = {
                        if (cName.isNotBlank() && cPhone.isNotBlank()) {
                            agentManager.insertNewContact(cName, cPhone)
                        }
                    }) { Text("Save New Contact") }
                    contacts.take(6).forEach { c ->
                        Text("• ${c.name}: ${c.phone}", color = Color.White, fontSize = 12.sp)
                    }
                }

                28 -> {
                    val media by agentManager.mediaFiles.collectAsState()
                    Button(onClick = { agentManager.loadMediaGalleryFiles() }) { Text("Load Gallery Photos (MediaStore)") }
                    media.take(8).forEach { f ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(f.name, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(f.uri, f.mimeType)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(viewIntent) }
                            }) { Text("Open", color = Color(0xFF22D3EE)) }
                        }
                    }
                }

                29 -> {
                    var alarmLabel by remember { mutableStateOf("Morning Wakeup") }
                    var mins by remember { mutableStateOf("5") }
                    var swSeconds by remember { mutableIntStateOf(0) }
                    var swRunning by remember { mutableStateOf(false) }

                    LaunchedEffect(swRunning) {
                        while (swRunning) {
                            delay(1000)
                            swSeconds++
                        }
                    }

                    AgentInput("Alarm Label", alarmLabel) { alarmLabel = it }
                    AgentInput("Minutes From Now", mins) { mins = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            agentManager.scheduleAlarmInMinutes(alarmLabel, mins.toIntOrNull() ?: 5)
                        }) { Text("Set Alarm") }
                        OutlinedButton(onClick = { swRunning = !swRunning }) {
                            Text("Stopwatch: ${swSeconds}s", color = Color(0xFFFBBF24))
                        }
                    }
                }

                30 -> {
                    var captionTopic by remember { mutableStateOf("Boss Rubel Night Vibe") }
                    val writeOut by agentManager.writeOutput.collectAsState()

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { agentManager.launchPackageOrFallback("com.instagram.android", "Instagram") }) { Text("Insta") }
                        Button(onClick = { agentManager.launchPackageOrFallback("com.facebook.katana", "Facebook") }) { Text("FB") }
                        Button(onClick = { agentManager.launchPackageOrFallback("com.whatsapp", "WhatsApp") }) { Text("WA") }
                    }
                    AgentInput("Caption Topic", captionTopic) { captionTopic = it }
                    Button(onClick = { agentManager.generateWriteContent("$captionTopic + Hashtags", "Social Caption") }) {
                        Text("Caption + Hashtags Banao")
                    }
                    if (writeOut.isNotBlank()) Text(writeOut, color = Color(0xFFFDE68A), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun AgentInput(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color(0xFF0B0814),
            unfocusedContainerColor = Color(0xFF0B0814),
            focusedBorderColor = Color(0xFFF59E0B),
            unfocusedBorderColor = Color(0xFF2D244C),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
