package com.devil.ruqaiya.agent

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.MediaStore
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devil.ruqaiya.data.ActionLogEntity
import com.devil.ruqaiya.data.AppDataSnapshot
import com.devil.ruqaiya.data.AppDatabase
import com.devil.ruqaiya.data.BudgetEntity
import com.devil.ruqaiya.data.ChatMessageEntity
import com.devil.ruqaiya.data.DataStoreManager
import com.devil.ruqaiya.data.FirebaseUserConfig
import com.devil.ruqaiya.data.HomeUiConfig
import com.devil.ruqaiya.data.KeySettings
import com.devil.ruqaiya.data.LearnedHabitEntity
import com.devil.ruqaiya.data.MemoryEntity
import com.devil.ruqaiya.data.OwnerConfig
import com.devil.ruqaiya.data.RuqaiyaAssistantConfig
import com.devil.ruqaiya.data.RuqaiyaUser
import com.devil.ruqaiya.data.TodoEntity
import com.devil.ruqaiya.service.RuqaiyaAccessibilityService
import com.devil.ruqaiya.service.WakeWordService
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket

data class NativeContact(
    val id: String,
    val name: String,
    val phone: String
)

data class MediaFileEntry(
    val id: Long,
    val name: String,
    val uri: Uri,
    val mimeType: String
)

data class AppSecurityEntry(
    val appName: String,
    val packageName: String,
    val sensitivePermissions: List<String>
)

class AgentManager(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    val db = AppDatabase.getInstance(appContext)
    val dataStore = DataStoreManager(appContext)
    val voiceAgent = VoiceAgent(appContext)
    val brainAgent = BrainAgent(appContext, db)
    private val gson = Gson()

    val appSnapshot: StateFlow<AppDataSnapshot> = dataStore.appSnapshotFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppDataSnapshot())

    val chatMessages = db.chatDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val memories = db.memoryDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val learnedItems = db.learnedDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val todos = db.todoDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val budgetEntries = db.budgetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val actionLogs = db.actionLogDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking

    private val _generatedHtml = MutableStateFlow(
        "<!DOCTYPE html><html><body style='background:#0b0814;color:#f8fafc;font-family:sans-serif;padding:24px;'><h2>Ruqaiya Website Agent</h2><p>Boss Rubel, prompt dao — ami HTML5 website banay dibo!</p></body></html>"
    )
    val generatedHtml: StateFlow<String> = _generatedHtml

    private val _weatherText = MutableStateFlow("Tap Weather check korar jonno")
    val weatherText: StateFlow<String> = _weatherText

    private val _newsHeadlines = MutableStateFlow<List<String>>(emptyList())
    val newsHeadlines: StateFlow<List<String>> = _newsHeadlines

    private val _writeOutput = MutableStateFlow("")
    val writeOutput: StateFlow<String> = _writeOutput

    private val _contactsList = MutableStateFlow<List<NativeContact>>(emptyList())
    val contactsList: StateFlow<List<NativeContact>> = _contactsList

    private val _mediaFiles = MutableStateFlow<List<MediaFileEntry>>(emptyList())
    val mediaFiles: StateFlow<List<MediaFileEntry>> = _mediaFiles

    private val _securityReport = MutableStateFlow<List<AppSecurityEntry>>(emptyList())
    val securityReport: StateFlow<List<AppSecurityEntry>> = _securityReport

    private val _terminalOutput = MutableStateFlow("Ready for Boss command.")
    val terminalOutput: StateFlow<String> = _terminalOutput

    private val _pcStatusOutput = MutableStateFlow("Disconnected")
    val pcStatusOutput: StateFlow<String> = _pcStatusOutput

    private val _pinUnlocked = MutableStateFlow(false)
    val pinUnlocked: StateFlow<Boolean> = _pinUnlocked

    val localJokes20 = listOf(
        "Boss: Chai peelo, code likhte likhte RAM bhori gese!",
        "Programmer er GF: Tumi amake koto valobaso? Boyfriend: while(true) { love++; }",
        "Bug ar Machar ek e rokom — rat 2 tay ashe ghum noshto korte!",
        "Teacher: WiFi ki? Student: Jeta pasher barir theke churi korle fast chole!",
        "Boss Rubel jokhon bolen 'Fix koro', ami 0.2 sec e ready!",
        "Keyboard e Coffee porle ki hoy? Java update hoye jay!",
        "Battery 1% thakle phone er speed Olympic runner er thekeo beshi hoy!",
        "404 Joke Not Found — Boss arekta sunbi?",
        "Exam er ager rat e sob student philosopher hoye jay!",
        "Android Studio Gradle build cholar somoy ekta biriyani ranna hoye jay!",
        "Dost: Taka dhar de. Ami: Amar wallet o Flight Mode e ache bhai!",
        "Boss: Ajke workout korbo. 5 min por: Kal theke pakka!",
        "Dark mode use koro Boss, light mode e chokh jole jay!",
        "Password vule gele Reset koro, GF er birthday vulle Sorry bolo!",
        "Mobile data sesh hole manush bookshelf dekhe kotha bole!",
        "AI o bole: Boss ajke rest nao, kaj sob hoye jabe!",
        "Code first try te kaj korle bujhbi kothao boro bhul ache!",
        "Charger laganor por 1% bere gele je sukh — ota kothay paba!",
        "Ruqaiya bole: Boss Rubel sobar sera!",
        "Ekta cup cha + Boss er hasi = 100% productivity!"
    )

    init {
        viewModelScope.launch {
            appSnapshot.collect { snap ->
                voiceAgent.currentVoiceId = snap.assistant.voiceId
                voiceAgent.currentSpeedMultiplier = snap.assistant.speechSpeed
                voiceAgent.currentLanguage = snap.assistant.language
            }
        }
        viewModelScope.launch {
            WakeWordService.batteryAutoOffEvents.collect {
                dataStore.setWakeWordService(false)
                announce("Battery 20% er niche — Wake Word auto OFF holo Boss!")
            }
        }
    }

    fun announce(message: String, speakToo: Boolean = true) {
        Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
        if (speakToo) {
            voiceAgent.speak(message)
        }
    }

    fun safeFriendlyFail() {
        announce("Eita hoilo na Boss, arekta try kori")
    }

    fun unlockWithPin(pin: String): Boolean {
        val expected = appSnapshot.value.owner.pinCode
        return if (pin == expected) {
            _pinUnlocked.value = true
            announce("Welcome Boss Rubel!")
            true
        } else {
            announce("PIN mileni Boss!")
            false
        }
    }

    // 1. Real Gmail Login via Firebase Auth + Google Sign-In ID token
    fun completeFirebaseGoogleSignIn(idToken: String) {
        viewModelScope.launch {
            runCatching {
                val fbCfg = appSnapshot.value.firebaseConfig
                if (!fbCfg.isConfigured()) {
                    announce("Firebase Config dao Boss, Settings e giye")
                    return@launch
                }
                val appName = "ruqaiya_${fbCfg.projectId}"
                val fbApp = FirebaseApp.getApps(appContext).find { it.name == appName }
                    ?: FirebaseApp.initializeApp(
                        appContext,
                        FirebaseOptions.Builder()
                            .setApiKey(fbCfg.apiKey)
                            .setApplicationId(fbCfg.appId.ifBlank { "1:000000000000:android:000000" })
                            .setProjectId(fbCfg.projectId)
                            .build(),
                        appName
                    )
                val auth = FirebaseAuth.getInstance(fbApp)
                val cred = GoogleAuthProvider.getCredential(idToken, null)
                val result = auth.signInWithCredential(cred).await()
                val fUser = result.user ?: throw IllegalStateException("No Firebase user")
                val saved = RuqaiyaUser(
                    name = fUser.displayName ?: "Rubel",
                    email = fUser.email ?: "boss@gmail.com",
                    photo = fUser.photoUrl?.toString().orEmpty(),
                    uid = fUser.uid,
                    isDemo = false
                )
                dataStore.saveUser(saved)
                announce("Welcome ${saved.name}!")
            }.onFailure {
                safeFriendlyFail()
            }
        }
    }

    fun demoLoginWithGmail() {
        viewModelScope.launch {
            val demo = RuqaiyaUser(
                name = appSnapshot.value.owner.name.ifBlank { "Rubel" },
                email = "boss.rubel@gmail.com",
                photo = "",
                uid = "demo-gmail-rubel",
                isDemo = true
            )
            dataStore.saveUser(demo)
            announce("Demo Gmail Login holo Boss!")
        }
    }

    fun logoutUser() {
        viewModelScope.launch {
            runCatching { FirebaseAuth.getInstance().signOut() }
            dataStore.clearUser()
            _pinUnlocked.value = false
            announce("Logout holo Boss!")
        }
    }

    // Master Chat + 30 Agent Voice/Text Command Router
    fun sendChatOrCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isBlank()) return
        val lower = text.lowercase()

        viewModelScope.launch {
            db.chatDao().insert(ChatMessageEntity(role = "user", content = text))

            // Agent 3: Devil Brain instant memory/mood patterns
            val brainDirect = brainAgent.extractAndSaveDevilBrainMemory(text)
            if (brainDirect != null) {
                replyAndSpeak(brainDirect, "devil-brain")
                return@launch
            }

            
            // SCREEN-CONTROL: lekha dekhe click/type/scroll
            val svc2 = RuqaiyaAccessibilityService.instance
            val clickMatch = Regex("(.+?)\\s*(?:te|e|a)?\\s*(?:click|tap|chap)\\s*(?:koro|dao|de)?$").find(lower)
                ?: Regex("(?:click|tap)\\s*(?:koro)?\\s*(.+)$").find(lower)
            if (lower.contains("click") || lower.contains("chap dao")) {
                val target = (clickMatch?.groupValues?.get(1) ?: "").trim()
                if (svc2 == null) { announce("Boss Accessibility ON koro, screen dekhte parchi na"); return@launch }
                replyAndSpeak(if (target.isNotBlank() && svc2.clickByText(target)) "$target te click korlam Boss!"
                    else "Boss screen e $target lekha khuje pelam na", "screen-control")
                return@launch
            }
            val typeMatch = Regex("(?:lekho|type koro|likhe dao)\\s+(.+)$").find(text)
            if (typeMatch != null) {
                val toType = typeMatch.groupValues[1].trim()
                replyAndSpeak(if (svc2?.typeText(toType) == true) "Likhe dilam Boss: $toType"
                    else "Boss lekhar box pelam na, age box e click koro", "screen-control")
                return@launch
            }
            if (lower.contains("niche scroll") || lower.contains("scroll koro") || lower.contains("niche jao")) {
                svc2?.scrollForward(); replyAndSpeak("Scroll korlam Boss!", "screen-control"); return@launch
            }
            if (lower.contains("back jao") || lower == "back") {
                svc2?.pressBack(); replyAndSpeak("Back gelam Boss!", "screen-control"); return@launch
            }
            if (lower.contains("home jao") || lower.contains("home screen")) {
                svc2?.pressHome(); replyAndSpeak("Home gelam Boss!", "screen-control"); return@launch
            }

            // Agent 7: Reminder "Kal 8 tay mone koray de"
            if (lower.contains("mone koray") || lower.contains("remind")) {
                db.todoDao().insert(TodoEntity(title = text, kind = "reminder"))
                ReminderWorker.scheduleOneTimeReminder(appContext, text, 60L)
                replyAndSpeak("Thik ache Boss! Reminder set korlam: $text", "reminder-worker")
                return@launch
            }

            // Agent 29: Alarm "Kal 6 tay alarm de" / "Timer 5 min de"
            if (lower.contains("alarm")) {
                scheduleAlarmInMinutes(text, 60)
                return@launch
            }

            // Agent 14: Budget "Ajke 500 khoroch"
            if (lower.contains("khoroch") || lower.contains("budget") || lower.contains("taka")) {
                val amount = Regex("(\\d+(\\.\\d+)?)").find(text)?.groupValues?.get(1)?.toDoubleOrNull()
                if (amount != null) {
                    db.budgetDao().insert(BudgetEntity(title = text, amount = amount, type = "expense"))
                    replyAndSpeak("Save holo Boss! ${amount.toInt()} taka khoroch khata.db te likhlam.", "budget-room")
                    return@launch
                }
            }

            // Agent 17B: WhatsApp direct message "WhatsApp e Khan Baba ke message dao Hii"
            val waMatch = listOf(
                Regex("whatsapp e (.+?) ke (?:message |msg )?(?:dao|pathao|koro|bolo) (.+)", RegexOption.IGNORE_CASE),
                Regex("(.+?) ke whatsapp e (?:message |msg )?(?:dao|pathao|koro|bolo) (.+)", RegexOption.IGNORE_CASE),
                Regex("whatsapp (?:msg|message) (?:dao|pathao) (.+?) ke (.+)", RegexOption.IGNORE_CASE)
            ).firstNotNullOfOrNull { it.find(text) }
            if (waMatch != null) {
                val waName = brainAgent.resolveContactAlias(waMatch.groupValues[1].trim())
                val waMsg = waMatch.groupValues[2].trim()
                var waPhone = ""
                withContext(Dispatchers.IO) {
                    runCatching {
                        val cursor = appContext.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            arrayOf(
                                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                                ContactsContract.CommonDataKinds.Phone.NUMBER
                            ),
                            null, null, null
                        )
                        cursor?.use { c ->
                            while (c.moveToNext() && waPhone.isBlank()) {
                                val n = c.getString(0) ?: ""
                                if (n.contains(waName, ignoreCase = true)) {
                                    waPhone = c.getString(1) ?: ""
                                }
                            }
                        }
                    }
                }
                var digits = waPhone.filter { it.isDigit() }
                if (digits.startsWith("0")) digits = digits.drop(1)
                if (digits.length == 10) digits = "91" + digits
                if (digits.length < 10) {
                    announce("$waName er number paoa gelo na Boss!")
                    return@launch
                }
                val svc = RuqaiyaAccessibilityService.instance
                runCatching {
                    val waIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://wa.me/" + digits + "?text=" + Uri.encode(waMsg))
                    ).apply {
                        setPackage("com.whatsapp")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(waIntent)
                    svc?.tapWhatsAppSend()
                    replyAndSpeak("$waName ke WhatsApp message pathacchi Boss!", "accessibility")
                }.onFailure { safeFriendlyFail() }
                return@launch
            }

            // Agent 17: Phone Control Accessibility "WhatsApp kholo Khan Baba ke search koro"
            if (lower.contains("whatsapp") && lower.contains("search")) {
                val cleanedTarget = text
                    .replace(Regex("whatsapp kholo|ke search koro|search koro", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .ifBlank { "Khan Baba" }
                val resolvedName = brainAgent.resolveContactAlias(cleanedTarget)
                val svc = RuqaiyaAccessibilityService.instance
                if (svc != null && appSnapshot.value.accessibilityControlOn) {
                    val ok = svc.openWhatsAppAndSearchName(resolvedName)
                    replyAndSpeak(
                        if (ok) "WhatsApp khule $resolvedName search kore type korlam Boss!"
                        else "WhatsApp phone e paoa gelo na Boss!",
                        "accessibility"
                    )
                } else {
                    announce("Boss Accessibility ON koro Phone Control er jonno!")
                    RuqaiyaAccessibilityService.openAccessibilitySettings(appContext)
                }
                return@launch
            }

            // Agent 27: Contact Call "Khan Baba ke call koro"
            if (lower.contains("call") && (lower.contains("koro") || lower.contains("dao") || lower.contains("lagao") || lower.contains("number") || lower.contains("nambar") || lower.startsWith("call"))) {
                val digitsOnly = text.filter { it.isDigit() || it == '+' }
                val rawTarget = if (digitsOnly.count { it.isDigit() } >= 10) digitsOnly
                    else text.replace(Regex("ke call koro|call koro|call dao|call lagao|ai number a|ai nambar a|number a|nambar a|call", RegexOption.IGNORE_CASE), "").trim()
                val resolvedName = brainAgent.resolveContactAlias(rawTarget)
                callContactByName(resolvedName)
                return@launch
            }

            // Agent 17C: Open WhatsApp / Contact list check
            if ((lower.contains("whatsapp") && (lower.contains("kholo") || lower.contains("open"))) && !lower.contains("msg") && !lower.contains("message")) {
                launchPackageOrFallback("com.whatsapp", "WhatsApp")
                return@launch
            }
            if (lower.contains("contact list") || lower.contains("koyta contact") || lower.contains("contact check")) {
                var count = 0
                withContext(Dispatchers.IO) {
                    runCatching {
                        val cursor = appContext.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            arrayOf(ContactsContract.CommonDataKinds.Phone.CONTACT_ID),
                            null, null, null
                        )
                        cursor?.use { count = it.count }
                    }
                }
                loadDeviceContacts()
                replyAndSpeak("Boss tor contact list e $count ta number ache, ami dekhte pari!", "contacts")
                return@launch
            }

            // Agent 17D: Screen eyes "screen e ki ache"
            if (lower.contains("screen e ki") || lower.contains("screen dekho") || lower.contains("ki dekhcho") || lower.contains("screen poro")) {
                val svc = RuqaiyaAccessibilityService.instance
                val screenText = svc?.readScreenText().orEmpty()
                if (screenText.isBlank()) {
                    replyAndSpeak("Boss screen porte parchi na, Accessibility ON koro!", "screen-eyes")
                } else {
                    replyAndSpeak("Boss screen e dekhchi: " + screenText.take(500), "screen-eyes")
                }
                return@launch
            }

            // Agent 9: Music "Gan sunao"
            if (lower.contains("gan") || lower.contains("music") || lower.contains("song") || lower.contains("youtube")) {
                val songQuery = text.replace(
                    Regex("youtube a|youtube e|youtube|gan chalao|gan sunao|gan lagao|chalao|sunao|lagao|play koro|play", RegexOption.IGNORE_CASE), ""
                ).trim().ifBlank { "lofi song" }
                openYouTubeSearch(songQuery)
                RuqaiyaAccessibilityService.instance?.tapFirstYouTubeVideo()
                replyAndSpeak("YouTube e tomar jonno gan khultasi Boss!", "music-intent")
                return@launch
            }

            // Agent 30: Social "Insta kholo"
            if (lower.contains("insta")) {
                launchPackageOrFallback("com.instagram.android", "Instagram")
                return@launch
            }
            if (lower.contains("facebook")) {
                launchPackageOrFallback("com.facebook.katana", "Facebook")
                return@launch
            }

            // Agent 16: Funny / Joke
            if (lower.contains("joke") || lower.contains("hashao") || lower.contains("golpo")) {
                val joke = localJokes20.random()
                replyAndSpeak(joke, "funny-local")
                return@launch
            }

            // Default Agent 1: Gemini / Groq HTTPS Retrofit Failover
            _isThinking.value = true
            val snap = appSnapshot.value
            val result = runCatching {
                brainAgent.askAiWithFailover(
                    userMessage = text,
                    assistant = snap.assistant,
                    keys = snap.keys,
                    onModelSwitch = { msg ->
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
            _isThinking.value = false
            val (reply, modelUsed) = result.getOrElse {
                "API te somossa Boss, net check kore abar try koro!" to "api-error"
            }
            replyAndSpeak(reply, modelUsed)
        }
    }

    private suspend fun replyAndSpeak(reply: String, modelUsed: String) {
        db.chatDao().insert(
            ChatMessageEntity(role = "assistant", content = reply, modelUsed = modelUsed)
        )
        voiceAgent.speak(reply)
    }

    fun regenerateLastChat() {
        viewModelScope.launch {
            val lastUser = db.chatDao().getRecent(20).firstOrNull { it.role == "user" }
            if (lastUser != null) {
                sendChatOrCommand(lastUser.content)
            } else {
                announce("Ager kono message nai Boss!")
            }
        }
    }

    // Agent 4: Website HTML Generator
    fun generateWebsiteHtml(prompt: String) {
        viewModelScope.launch {
            _isThinking.value = true
            val snap = appSnapshot.value
            val (reply, _) = brainAgent.askAiWithFailover(
                userMessage = "Return ONLY complete HTML5 starting with <!DOCTYPE html> with inline CSS & JS for: $prompt",
                assistant = snap.assistant,
                keys = snap.keys
            )
            _isThinking.value = false
            val html = if (reply.contains("<html", ignoreCase = true)) {
                reply.removePrefix("```html").removeSuffix("```").trim()
            } else {
                "<!DOCTYPE html><html><body style='background:#0b0814;color:#f8fafc;font-family:sans-serif;padding:24px;'><h1>$prompt</h1><p>Forged cleanly by Ruqaiya Pro V23 for Boss Rubel.</p></body></html>"
            }
            _generatedHtml.value = html
            announce("Website ready holo Boss!")
        }
    }

    // Agent 6: Write Studio
    fun generateWriteContent(topic: String, mode: String) {
        viewModelScope.launch {
            _isThinking.value = true
            val snap = appSnapshot.value
            val (reply, _) = brainAgent.askAiWithFailover(
                userMessage = "Write a clean $mode in Bangla+English for Boss Rubel on: $topic",
                assistant = snap.assistant,
                keys = snap.keys
            )
            _isThinking.value = false
            _writeOutput.value = reply
            announce("$mode ready holo Boss!")
        }
    }

    // Agent 9 & 21 & 23 & 30: Native Intents
    fun openYouTubeSearch(query: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        }.onFailure { safeFriendlyFail() }
    }

    fun openShoppingSearch(store: String, query: String) {
        val url = if (store == "Flipkart") {
            "https://www.flipkart.com/search?q=${Uri.encode(query)}"
        } else {
            "https://www.amazon.in/s?k=${Uri.encode(query)}"
        }
        runCatching {
            appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            announce("$store e $query khultasi Boss!")
        }.onFailure { safeFriendlyFail() }
    }

    fun openGoogleMapsRoute(query: String) {
        runCatching {
            val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}")
            appContext.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            announce("Google Maps e $query dekhacci Boss!")
        }.onFailure { safeFriendlyFail() }
    }

    fun launchPackageOrFallback(pkg: String, label: String) {
        val launch = appContext.packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launch)
            announce("$label khullam Boss!")
        } else {
            announce("$label phone e install nai Boss!")
        }
    }

    // Agent 10: News & Weather
    fun refreshNewsAndWeather(city: String) {
        viewModelScope.launch {
            val (w, news) = brainAgent.fetchWeatherAndNews(city)
            _weatherText.value = w
            _newsHeadlines.value = news
            announce(w)
        }
    }

    // Agent 14: Budget add
    fun addBudgetEntry(title: String, amount: Double, type: String = "expense") {
        viewModelScope.launch {
            db.budgetDao().insert(BudgetEntity(title = title, amount = amount, type = type))
            announce("Budget save holo Boss: ${amount.toInt()} taka!")
        }
    }

    // Agent 15: Water Reminder
    fun enableWaterReminder2Hours() {
        ReminderWorker.scheduleWaterReminderEvery2Hours(appContext)
        announce("Water reminder every 2 hours chalu holo Boss!")
    }

    // Agent 18: PC Control Socket Client (ONLY after explicit confirm)
    fun sendPcSocketCommand(host: String, port: Int, cmd: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host.trim(), port), 3500)
                    val out = PrintWriter(socket.getOutputStream(), true)
                    val input = BufferedReader(InputStreamReader(socket.getInputStream()))
                    out.println(cmd)
                    val resp = input.readLine() ?: "Command sent to PC"
                    _pcStatusOutput.value = resp
                }
                withContext(Dispatchers.Main) { announce("PC Command pathano holo Boss!") }
            }.onFailure {
                _pcStatusOutput.value = "PC connect hoy nai ($host:$port)"
                withContext(Dispatchers.Main) { safeFriendlyFail() }
            }
        }
    }

    // Agent 19: Real Jarvis WakeWordService toggle
    fun setWakeWordServiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setWakeWordService(enabled)
            if (enabled) {
                WakeWordService.start(appContext)
                announce("Real Jarvis Wake Word chalu holo Boss!")
            } else {
                WakeWordService.stop(appContext)
                announce("Wake Word bondho holo Boss!")
            }
        }
    }

    // Agent 22: Email intent / Gmail draft with confirmation
    fun openGmailComposeAfterConfirm(to: String, subject: String, body: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:${Uri.encode(to)}")
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            announce("Email compose khullam Boss!")
        }.onFailure { safeFriendlyFail() }
    }

    // Agent 24: Coding Full - Termux / Runtime exec ONLY after confirm
    fun runShellAfterConfirm(cmd: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val output = runCatching {
                val proc = ProcessBuilder("/system/bin/sh", "-c", cmd)
                    .redirectErrorStream(true)
                    .start()
                val text = proc.inputStream.bufferedReader().readText().take(2000)
                proc.waitFor()
                text.ifBlank { "Executed with exit 0" }
            }.getOrElse { "Eita hoilo na Boss, Termux app diye try koro" }
            _terminalOutput.value = output
            withContext(Dispatchers.Main) { announce("Command run complete Boss!") }
        }
    }

    fun launchTermuxIntent(script: String) {
        runCatching {
            val intent = Intent().apply {
                setClassName("com.termux", "com.termux.app.RunCommandService")
                action = "com.termux.RUN_COMMAND"
                putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
                putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", script))
            }
            appContext.startService(intent)
            announce("Termux e command pathano holo Boss!")
        }.onFailure {
            launchPackageOrFallback("com.termux", "Termux")
        }
    }

    // Agent 26: PackageManager Security Audit
    fun scanInstalledAppsSecurity() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = appContext.packageManager
            val packages = runCatching {
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }.getOrDefault(emptyList())

            val sensitiveList = setOf(
                android.Manifest.permission.RECORD_AUDIO,
                android.Manifest.permission.CAMERA,
                android.Manifest.permission.READ_CONTACTS,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.READ_SMS
            )

            val entries = packages
                .filter { pkg -> (pkg.applicationInfo?.flags ?: 0) and android.content.pm.ApplicationInfo.FLAG_SYSTEM == 0 }
                .map { pkg ->
                    val label = pkg.applicationInfo?.loadLabel(pm)?.toString() ?: pkg.packageName
                    val perms = pkg.requestedPermissions?.filter { it in sensitiveList }?.map {
                        it.substringAfterLast('.')
                    } ?: emptyList()
                    AppSecurityEntry(label, pkg.packageName, perms)
                }
                .sortedByDescending { it.sensitivePermissions.size }
                .take(25)

            _securityReport.value = entries
            withContext(Dispatchers.Main) {
                announce("Security scan sesh Boss: ${entries.size} ta app check holo!")
            }
        }
    }

    // Agent 27: Contact Agent
    fun loadDeviceContacts(query: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val list = mutableListOf<NativeContact>()
            runCatching {
                val cursor = appContext.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null,
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )
                cursor?.use { c ->
                    while (c.moveToNext() && list.size < 60) {
                        val id = c.getString(0) ?: ""
                        val name = c.getString(1) ?: ""
                        val phone = c.getString(2) ?: ""
                        if (query.isBlank() || name.contains(query, ignoreCase = true) || phone.contains(query)) {
                            list.add(NativeContact(id, name, phone))
                        }
                    }
                }
            }
            _contactsList.value = list
        }
    }

    fun callContactByName(nameOrNumber: String) {
        viewModelScope.launch(Dispatchers.IO) {
            var phone = ""
            runCatching {
                val cursor = appContext.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null, null, null
                )
                cursor?.use { c ->
                    while (c.moveToNext() && phone.isBlank()) {
                        val name = c.getString(0) ?: ""
                        if (name.contains(nameOrNumber, ignoreCase = true)) {
                            phone = c.getString(1) ?: ""
                        }
                    }
                }
            }
            if (phone.isBlank()) {
                phone = nameOrNumber.filter { it.isDigit() || it == '+' }
            }
            withContext(Dispatchers.Main) {
                if (phone.isBlank()) {
                    announce("$nameOrNumber er number paoa gelo na Boss!")
                    return@withContext
                }
                runCatching {
                    val hasPerm = appContext.checkSelfPermission(
                        android.Manifest.permission.CALL_PHONE
                    ) == PackageManager.PERMISSION_GRANTED
                    val action = if (hasPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
                    val callIntent = Intent(action, Uri.parse("tel:$phone")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(callIntent)
                    announce("$nameOrNumber ke call lagacchi Boss!")
                }.onFailure { safeFriendlyFail() }
            }
        }
    }

    fun insertNewContact(name: String, phone: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val ops = ArrayList<ContentProviderOperation>()
                ops.add(ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI).withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null).withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null).build())
                ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI).withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE).withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name).build())
                ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI).withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE).withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone).withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE).build())
                appContext.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
                true
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                if (ok) {
                    loadDeviceContacts()
                    announce("$name contact save holo Boss!")
                } else {
                    safeFriendlyFail()
                }
            }
        }
    }

    // Agent 28: File Manager MediaStore query
    fun loadMediaGalleryFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val files = mutableListOf<MediaFileEntry>()
            runCatching {
                val cursor = appContext.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.MIME_TYPE),
                    null,
                    null,
                    "${MediaStore.Images.Media.DATE_ADDED} DESC"
                )
                cursor?.use { c ->
                    while (c.moveToNext() && files.size < 30) {
                        val id = c.getLong(0)
                        val name = c.getString(1) ?: "Photo"
                        val mime = c.getString(2) ?: "image/*"
                        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                        files.add(MediaFileEntry(id, name, uri, mime))
                    }
                }
            }
            _mediaFiles.value = files
        }
    }

    // Agent 29: AlarmManager scheduling
    fun scheduleAlarmInMinutes(label: String, minutesFromNow: Int) {
        viewModelScope.launch {
            val triggerAt = System.currentTimeMillis() + (minutesFromNow.coerceAtLeast(1) * 60_000L)
            val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val intent = Intent(appContext, AlarmReceiver::class.java).putExtra("alarm_label", label)
            val pi = PendingIntent.getBroadcast(
                appContext,
                (triggerAt % 10000).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am?.canScheduleExactAlarms() == true) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    am?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            }
            db.todoDao().insert(TodoEntity(title = "$label ($minutesFromNow min)", kind = "alarm", triggerAtMs = triggerAt))
            announce("Alarm set holo Boss: $minutesFromNow minute pore!")
        }
    }

    // Settings / Owner Control Mutators
    fun saveOwner(cfg: OwnerConfig) {
        viewModelScope.launch {
            dataStore.saveOwnerConfig(cfg)
            announce("Owner profile save holo Boss!")
        }
    }

    fun saveAssistant(cfg: RuqaiyaAssistantConfig) {
        viewModelScope.launch {
            dataStore.saveAssistantConfig(cfg)
            announce("Ruqaiya settings save holo Boss!")
        }
    }

    fun saveHomeUi(cfg: HomeUiConfig) {
        viewModelScope.launch {
            dataStore.saveHomeUiConfig(cfg)
            announce("Home design update holo Boss!")
        }
    }

    fun saveKeys(cfg: KeySettings) {
        viewModelScope.launch {
            dataStore.saveKeys(cfg)
            announce("API Key save holo Boss!")
        }
    }

    fun saveFirebaseConfig(cfg: FirebaseUserConfig) {
        viewModelScope.launch {
            dataStore.saveFirebaseConfig(cfg)
            announce("Firebase save holo Boss!")
        }
    }

    fun toggleFeelingOrTeacher(
        bossFeeling: Boolean? = null,
        devilFeeling: Boolean? = null,
        hackingTeacher: Boolean? = null,
        label: String
    ) {
        viewModelScope.launch {
            dataStore.setFeelingAndBrainToggles(bossFeeling, devilFeeling, hackingTeacher)
            announce(label, speakToo = false)
        }
    }

    fun toggleAgent(id: Int, enabled: Boolean, label: String) {
        viewModelScope.launch {
            dataStore.setAgentToggle(id, enabled)
            if (id == 19) setWakeWordServiceEnabled(enabled)
            if (id == 17) dataStore.setAccessibilityControl(enabled)
            announce("$label ${if (enabled) "ON" else "OFF"} holo Boss!", speakToo = false)
        }
    }

    fun masterAllAgents(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setAllAgentsToggle(enabled)
            announce(if (enabled) "Sob agent chalu holo Boss!" else "Sob agent bondho holo Boss!")
        }
    }

    suspend fun exportBrainAndDataJson(): String = withContext(Dispatchers.IO) {
        val payload = mapOf(
            "memories" to db.memoryDao().getAllOnce(),
            "learned" to db.learnedDao().getAllOnce(),
            "todos" to db.todoDao().getAllOnce(),
            "budget" to db.budgetDao().getAllOnce()
        )
        gson.toJson(payload)
    }

    fun resetAllAppData() {
        viewModelScope.launch {
            db.chatDao().clearAll()
            db.memoryDao().clearAll()
            db.todoDao().clearAll()
            db.budgetDao().clearAll()
            db.learnedDao().clearAll()
            db.actionLogDao().clearAll()
            dataStore.clearAllPreferences()
            announce("Sob data reset holo Boss!")
        }
    }

    fun logAction(title: String, detail: String) {
        viewModelScope.launch {
            db.actionLogDao().insert(ActionLogEntity(actionTitle = title, detail = detail))
        }
    }

    fun saveEditedBitmap(bitmap: Bitmap, folder: String, prefix: String) {
        val ok = brainAgent.saveBitmapToPictures(bitmap, folder, prefix)
        announce(if (ok) "Pictures/$folder e save holo Boss!" else "Eita hoilo na Boss, storage permission dao")
    }

    override fun onCleared() {
        voiceAgent.release()
        super.onCleared()
    }
}
