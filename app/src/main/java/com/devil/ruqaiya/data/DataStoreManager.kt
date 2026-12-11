package com.devil.ruqaiya.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.ruqaiyaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ruqaiya_pro_v23_store"
)

data class RuqaiyaUser(
    val name: String = "",
    val email: String = "",
    val photo: String = "",
    val uid: String = "",
    val isDemo: Boolean = false
)

data class FirebaseUserConfig(
    val apiKey: String = "PUT_YOUR_KEY",
    val authDomain: String = "...",
    val projectId: String = "...",
    val appId: String = "...",
    val clientId: String = "..."
) {
    fun isConfigured(): Boolean {
        fun cleanOk(v: String) =
            v.isNotBlank() && v != "..." && v != "PUT_YOUR_KEY" && !v.startsWith("PUT_YOUR_")
        return cleanOk(apiKey) && cleanOk(authDomain) && cleanOk(projectId) && cleanOk(clientId)
    }
}

data class OwnerConfig(
    val name: String = "Rubel",
    val username: String = "@rubelislam",
    val email: String = "boss@rubel.dev",
    val bio: String = "Ami Boss Rubel — Creator of Ruqaiya Pro V23",
    val photoUri: String = "",
    val pinEnabled: Boolean = false,
    val pinCode: String = "1234"
)

data class RuqaiyaAssistantConfig(
    val name: String = "Ruqaiya",
    val photoUri: String = "",
    val voiceId: Int = 1,
    val personality: String = "GF Mode",
    val customPersonalityPrompt: String = "Tumi amar GF Ruqaiya, romantic caring, Boss Rubel ke valobaso.",
    val language: String = "Auto",
    val greeting: String = "Assalamu alaikum Rubel",
    val mood: String = "GF",
    val speechSpeed: Float = 1.0f
)

data class HomeUiConfig(
    val bgPreset: String = "Dark",
    val customBgHex: String = "#0B0814",
    val orbStyle: String = "Neon",
    val headlineLeft: String = "Hi, I'm Ruqaiya",
    val headlineRight: String = "Always Here For You",
    val showCardChat: Boolean = true,
    val showCardImage: Boolean = true,
    val showCardWrite: Boolean = true,
    val quickActionsMask: Int = 0b1111111
)

data class KeySettings(
    val geminiKey: String = "",
    val groqKeysRaw: String = "",
    val preferredProvider: String = "auto"
)

data class AppDataSnapshot(
    val user: RuqaiyaUser? = null,
    val firebaseConfig: FirebaseUserConfig = FirebaseUserConfig(),
    val owner: OwnerConfig = OwnerConfig(),
    val assistant: RuqaiyaAssistantConfig = RuqaiyaAssistantConfig(),
    val homeUi: HomeUiConfig = HomeUiConfig(),
    val keys: KeySettings = KeySettings(),
    val agentToggles: Map<Int, Boolean> = defaultAgentToggles(),
    val wakeWordServiceOn: Boolean = false,
    val accessibilityControlOn: Boolean = false,
    val devilBrainPowerPercent: Int = 63,
    val bossFeelingEnabled: Boolean = true,
    val devilFeelingEnabled: Boolean = true,
    val hackingTeacherEnabled: Boolean = false,
    val pcHostIp: String = "192.168.1.100",
    val pcPort: Int = 8765
)

fun defaultAgentToggles(): Map<Int, Boolean> {
    // 1..30 agents enabled safely on demand; sensitive monitoring/accessibility remain explicit opt-in
    val map = mutableMapOf<Int, Boolean>()
    for (id in 1..30) {
        map[id] = id in listOf(1, 2, 3)
    }
    return map
}

val ALL_30_AGENT_NAMES = listOf(
    1 to "Chat Agent",
    2 to "Voice Agent",
    3 to "Devil Brain",
    4 to "Website Builder",
    5 to "Sketch Studio",
    6 to "Write Studio",
    7 to "Reminder / To-Do / Note",
    8 to "Defense Lab (Safe)",
    9 to "Music Player",
    10 to "News & Weather",
    11 to "Translator",
    12 to "Calculator",
    13 to "Study & Exam",
    14 to "Budget Tracker",
    15 to "Health & Water",
    16 to "Funny & Story",
    17 to "Phone Control (Accessibility)",
    18 to "PC Control (Socket)",
    19 to "Real Jarvis Service",
    20 to "Video & Reels (CameraX)",
    21 to "Shopping Compare",
    22 to "Email (Gmail API)",
    23 to "Travel & Maps",
    24 to "Coding & Termux",
    25 to "Photo Edit (Offline)",
    26 to "Security Defender",
    27 to "Contact Agent",
    28 to "File Manager Agent",
    29 to "Alarm & Clock Agent",
    30 to "Social Agent"
)

class DataStoreManager(private val context: Context) {
    private val gson = Gson()

    val appSnapshotFlow: Flow<AppDataSnapshot> = context.ruqaiyaDataStore.data.map { prefs ->
        val userJson = prefs[KEY_USER_JSON]
        val user = if (!userJson.isNullOrBlank()) {
            runCatching { gson.fromJson(userJson, RuqaiyaUser::class.java) }.getOrNull()
        } else null

        val fbJson = prefs[KEY_FIREBASE_CONFIG]
        val fbCfg = if (!fbJson.isNullOrBlank()) {
            runCatching { gson.fromJson(fbJson, FirebaseUserConfig::class.java) }.getOrNull()
                ?: FirebaseUserConfig()
        } else FirebaseUserConfig()

        val togglesJson = prefs[KEY_AGENT_TOGGLES]
        val toggleMap: Map<Int, Boolean> = if (!togglesJson.isNullOrBlank()) {
            val type = object : TypeToken<Map<Int, Boolean>>() {}.type
            runCatching { gson.fromJson<Map<Int, Boolean>>(togglesJson, type) }.getOrNull()
                ?: defaultAgentToggles()
        } else defaultAgentToggles()

        AppDataSnapshot(
            user = user,
            firebaseConfig = fbCfg,
            owner = OwnerConfig(
                name = prefs[KEY_OWNER_NAME] ?: "Rubel",
                username = prefs[KEY_OWNER_USERNAME] ?: "@rubelislam",
                email = prefs[KEY_OWNER_EMAIL] ?: (user?.email ?: "boss@rubel.dev"),
                bio = prefs[KEY_OWNER_BIO] ?: "Ami Boss Rubel — Creator of Ruqaiya Pro V23",
                photoUri = prefs[KEY_OWNER_PHOTO] ?: (user?.photo ?: ""),
                pinEnabled = prefs[KEY_PIN_ENABLED] ?: false,
                pinCode = prefs[KEY_PIN_CODE] ?: "1234"
            ),
            assistant = RuqaiyaAssistantConfig(
                name = prefs[KEY_ASSISTANT_NAME] ?: "Ruqaiya",
                photoUri = prefs[KEY_ASSISTANT_PHOTO] ?: "",
                voiceId = prefs[KEY_VOICE_ID] ?: 1,
                personality = prefs[KEY_PERSONALITY] ?: "GF Mode",
                customPersonalityPrompt = prefs[KEY_CUSTOM_PERSONALITY]
                    ?: "Tumi amar GF Ruqaiya, romantic caring, Boss Rubel ke valobaso.",
                language = prefs[KEY_LANGUAGE] ?: "Auto",
                greeting = prefs[KEY_GREETING] ?: "Assalamu alaikum Rubel",
                mood = prefs[KEY_MOOD] ?: "GF",
                speechSpeed = prefs[KEY_SPEECH_SPEED] ?: 1.0f
            ),
            homeUi = HomeUiConfig(
                bgPreset = prefs[KEY_HOME_BG_PRESET] ?: "Dark",
                customBgHex = prefs[KEY_HOME_CUSTOM_BG] ?: "#0B0814",
                orbStyle = prefs[KEY_ORB_STYLE] ?: "Neon",
                headlineLeft = prefs[KEY_HEADLINE_LEFT] ?: "Hi, I'm Ruqaiya",
                headlineRight = prefs[KEY_HEADLINE_RIGHT] ?: "Always Here For You",
                showCardChat = prefs[KEY_CARD_CHAT] ?: true,
                showCardImage = prefs[KEY_CARD_IMAGE] ?: true,
                showCardWrite = prefs[KEY_CARD_WRITE] ?: true,
                quickActionsMask = prefs[KEY_QUICK_MASK] ?: 0b1111111
            ),
            keys = KeySettings(
                geminiKey = prefs[KEY_GEMINI_API] ?: "",
                groqKeysRaw = prefs[KEY_GROQ_KEYS] ?: "",
                preferredProvider = prefs[KEY_PREFERRED_PROVIDER] ?: "auto"
            ),
            agentToggles = toggleMap,
            wakeWordServiceOn = prefs[KEY_WAKE_SERVICE_ON] ?: false,
            accessibilityControlOn = prefs[KEY_ACCESSIBILITY_ON] ?: false,
            devilBrainPowerPercent = prefs[KEY_DEVIL_BRAIN_POWER] ?: 63,
            bossFeelingEnabled = prefs[KEY_BOSS_FEELING] ?: true,
            devilFeelingEnabled = prefs[KEY_DEVIL_FEELING] ?: true,
            hackingTeacherEnabled = prefs[KEY_HACKING_TEACHER] ?: false,
            pcHostIp = prefs[KEY_PC_IP] ?: "192.168.1.100",
            pcPort = prefs[KEY_PC_PORT] ?: 8765
        )
    }

    suspend fun getSnapshotOnce(): AppDataSnapshot = appSnapshotFlow.first()

    suspend fun saveUser(user: RuqaiyaUser) {
        context.ruqaiyaDataStore.edit {
            it[KEY_USER_JSON] = gson.toJson(user)
            if (user.name.isNotBlank()) it[KEY_OWNER_NAME] = user.name
            if (user.email.isNotBlank()) it[KEY_OWNER_EMAIL] = user.email
            if (user.photo.isNotBlank()) it[KEY_OWNER_PHOTO] = user.photo
        }
    }

    suspend fun clearUser() {
        context.ruqaiyaDataStore.edit {
            it.remove(KEY_USER_JSON)
        }
    }

    suspend fun saveFirebaseConfig(config: FirebaseUserConfig) {
        context.ruqaiyaDataStore.edit {
            it[KEY_FIREBASE_CONFIG] = gson.toJson(config)
        }
    }

    suspend fun saveOwnerConfig(owner: OwnerConfig) {
        context.ruqaiyaDataStore.edit {
            it[KEY_OWNER_NAME] = owner.name
            it[KEY_OWNER_USERNAME] = owner.username
            it[KEY_OWNER_EMAIL] = owner.email
            it[KEY_OWNER_BIO] = owner.bio
            it[KEY_OWNER_PHOTO] = owner.photoUri
            it[KEY_PIN_ENABLED] = owner.pinEnabled
            it[KEY_PIN_CODE] = owner.pinCode
        }
    }

    suspend fun saveAssistantConfig(cfg: RuqaiyaAssistantConfig) {
        context.ruqaiyaDataStore.edit {
            it[KEY_ASSISTANT_NAME] = cfg.name
            it[KEY_ASSISTANT_PHOTO] = cfg.photoUri
            it[KEY_VOICE_ID] = cfg.voiceId
            it[KEY_PERSONALITY] = cfg.personality
            it[KEY_CUSTOM_PERSONALITY] = cfg.customPersonalityPrompt
            it[KEY_LANGUAGE] = cfg.language
            it[KEY_GREETING] = cfg.greeting
            it[KEY_MOOD] = cfg.mood
            it[KEY_SPEECH_SPEED] = cfg.speechSpeed
        }
    }

    suspend fun saveHomeUiConfig(cfg: HomeUiConfig) {
        context.ruqaiyaDataStore.edit {
            it[KEY_HOME_BG_PRESET] = cfg.bgPreset
            it[KEY_HOME_CUSTOM_BG] = cfg.customBgHex
            it[KEY_ORB_STYLE] = cfg.orbStyle
            it[KEY_HEADLINE_LEFT] = cfg.headlineLeft
            it[KEY_HEADLINE_RIGHT] = cfg.headlineRight
            it[KEY_CARD_CHAT] = cfg.showCardChat
            it[KEY_CARD_IMAGE] = cfg.showCardImage
            it[KEY_CARD_WRITE] = cfg.showCardWrite
            it[KEY_QUICK_MASK] = cfg.quickActionsMask
        }
    }

    suspend fun saveKeys(keys: KeySettings) {
        context.ruqaiyaDataStore.edit {
            it[KEY_GEMINI_API] = keys.geminiKey.trim()
            it[KEY_GROQ_KEYS] = keys.groqKeysRaw.trim()
            it[KEY_PREFERRED_PROVIDER] = keys.preferredProvider
        }
    }

    suspend fun setAgentToggle(agentId: Int, enabled: Boolean) {
        context.ruqaiyaDataStore.edit { prefs ->
            val currentJson = prefs[KEY_AGENT_TOGGLES]
            val type = object : TypeToken<MutableMap<Int, Boolean>>() {}.type
            val map: MutableMap<Int, Boolean> = if (!currentJson.isNullOrBlank()) {
                runCatching { gson.fromJson<MutableMap<Int, Boolean>>(currentJson, type) }.getOrNull()
                    ?: defaultAgentToggles().toMutableMap()
            } else {
                defaultAgentToggles().toMutableMap()
            }
            map[agentId] = enabled
            prefs[KEY_AGENT_TOGGLES] = gson.toJson(map)
        }
    }

    suspend fun setAllAgentsToggle(enabled: Boolean) {
        context.ruqaiyaDataStore.edit { prefs ->
            val map = (1..30).associateWith { enabled }
            prefs[KEY_AGENT_TOGGLES] = gson.toJson(map)
        }
    }

    suspend fun setWakeWordService(enabled: Boolean) {
        context.ruqaiyaDataStore.edit { it[KEY_WAKE_SERVICE_ON] = enabled }
    }

    suspend fun setAccessibilityControl(enabled: Boolean) {
        context.ruqaiyaDataStore.edit { it[KEY_ACCESSIBILITY_ON] = enabled }
    }

    suspend fun setFeelingAndBrainToggles(
        bossFeeling: Boolean? = null,
        devilFeeling: Boolean? = null,
        hackingTeacher: Boolean? = null
    ) {
        context.ruqaiyaDataStore.edit { prefs ->
            bossFeeling?.let { prefs[KEY_BOSS_FEELING] = it }
            devilFeeling?.let { prefs[KEY_DEVIL_FEELING] = it }
            hackingTeacher?.let { prefs[KEY_HACKING_TEACHER] = it }
        }
    }

    suspend fun savePcEndpoint(ip: String, port: Int) {
        context.ruqaiyaDataStore.edit {
            it[KEY_PC_IP] = ip.trim()
            it[KEY_PC_PORT] = port
        }
    }

    suspend fun clearAllPreferences() {
        context.ruqaiyaDataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_USER_JSON = stringPreferencesKey("ruqaiya_user")
        private val KEY_FIREBASE_CONFIG = stringPreferencesKey("firebase_config")
        private val KEY_OWNER_NAME = stringPreferencesKey("owner_name")
        private val KEY_OWNER_USERNAME = stringPreferencesKey("owner_username")
        private val KEY_OWNER_EMAIL = stringPreferencesKey("owner_email")
        private val KEY_OWNER_BIO = stringPreferencesKey("owner_bio")
        private val KEY_OWNER_PHOTO = stringPreferencesKey("owner_photo")
        private val KEY_PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        private val KEY_PIN_CODE = stringPreferencesKey("pin_code")

        private val KEY_ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        private val KEY_ASSISTANT_PHOTO = stringPreferencesKey("assistant_photo")
        private val KEY_VOICE_ID = intPreferencesKey("voice_id")
        private val KEY_PERSONALITY = stringPreferencesKey("personality")
        private val KEY_CUSTOM_PERSONALITY = stringPreferencesKey("custom_personality")
        private val KEY_LANGUAGE = stringPreferencesKey("language")
        private val KEY_GREETING = stringPreferencesKey("greeting")
        private val KEY_MOOD = stringPreferencesKey("mood")
        private val KEY_SPEECH_SPEED = floatPreferencesKey("speech_speed")

        private val KEY_HOME_BG_PRESET = stringPreferencesKey("home_bg_preset")
        private val KEY_HOME_CUSTOM_BG = stringPreferencesKey("home_custom_bg")
        private val KEY_ORB_STYLE = stringPreferencesKey("orb_style")
        private val KEY_HEADLINE_LEFT = stringPreferencesKey("headline_left")
        private val KEY_HEADLINE_RIGHT = stringPreferencesKey("headline_right")
        private val KEY_CARD_CHAT = booleanPreferencesKey("card_chat")
        private val KEY_CARD_IMAGE = booleanPreferencesKey("card_image")
        private val KEY_CARD_WRITE = booleanPreferencesKey("card_write")
        private val KEY_QUICK_MASK = intPreferencesKey("quick_mask")

        private val KEY_GEMINI_API = stringPreferencesKey("gemini_api_key")
        private val KEY_GROQ_KEYS = stringPreferencesKey("groq_api_keys")
        private val KEY_PREFERRED_PROVIDER = stringPreferencesKey("preferred_provider")
        private val KEY_AGENT_TOGGLES = stringPreferencesKey("agent_toggles")
        private val KEY_WAKE_SERVICE_ON = booleanPreferencesKey("wake_service_on")
        private val KEY_ACCESSIBILITY_ON = booleanPreferencesKey("accessibility_on")
        private val KEY_DEVIL_BRAIN_POWER = intPreferencesKey("devil_brain_power")
        private val KEY_BOSS_FEELING = booleanPreferencesKey("boss_feeling_on")
        private val KEY_DEVIL_FEELING = booleanPreferencesKey("devil_feeling_on")
        private val KEY_HACKING_TEACHER = booleanPreferencesKey("hacking_teacher_on")
        private val KEY_PC_IP = stringPreferencesKey("pc_ip")
        private val KEY_PC_PORT = intPreferencesKey("pc_port")
    }
}
