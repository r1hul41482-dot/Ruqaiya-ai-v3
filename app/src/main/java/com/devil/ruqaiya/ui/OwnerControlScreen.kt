package com.devil.ruqaiya.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devil.ruqaiya.agent.AgentManager
import com.devil.ruqaiya.agent.TEN_VOICE_PRESETS
import com.devil.ruqaiya.data.ALL_30_AGENT_NAMES
import com.devil.ruqaiya.data.AppDataSnapshot
import com.devil.ruqaiya.data.FirebaseUserConfig
import kotlinx.coroutines.launch

@Composable
fun OwnerControlScreen(
    agentManager: AgentManager,
    snapshot: AppDataSnapshot
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val memories by agentManager.memories.collectAsState()
    val learned by agentManager.learnedItems.collectAsState()
    val actionLogs by agentManager.actionLogs.collectAsState()

    val tabs = listOf(
        "Owner",
        "Ruqaiya",
        "Home",
        "30 Agents",
        "Keys",
        "Firebase Config",
        "Data"
    )
    var selectedTab by remember { mutableIntStateOf(0) }

    val ownerPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            agentManager.saveOwner(snapshot.owner.copy(photoUri = it.toString()))
        }
    }

    val ruqaiyaPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            agentManager.saveAssistant(snapshot.assistant.copy(photoUri = it.toString()))
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF151026)),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f), RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "OWNER CONTROL - Boss ${snapshot.owner.name}",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFFBBF24)
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs.indices.toList()) { idx ->
                    val active = selectedTab == idx
                    Text(
                        text = tabs[idx],
                        color = if (active) Color(0xFF0B0814) else Color(0xFFE2E8F0),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .background(
                                if (active) Color(0xFFF59E0B) else Color(0xFF221A3D),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedTab = idx }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    var name by remember(snapshot.owner.name) { mutableStateOf(snapshot.owner.name) }
                    var username by remember(snapshot.owner.username) { mutableStateOf(snapshot.owner.username) }
                    var email by remember(snapshot.owner.email) { mutableStateOf(snapshot.owner.email) }
                    var bio by remember(snapshot.owner.bio) { mutableStateOf(snapshot.owner.bio) }
                    var pinCode by remember(snapshot.owner.pinCode) { mutableStateOf(snapshot.owner.pinCode) }
                    var pinOn by remember(snapshot.owner.pinEnabled) { mutableStateOf(snapshot.owner.pinEnabled) }

                    OwnerField("Name", name) { name = it }
                    OwnerField("Username", username) { username = it }
                    OwnerField("Email", email) { email = it }
                    OwnerField("Bio", bio) { bio = it }
                    OwnerField("4-Digit PIN", pinCode) { pinCode = it.filter(Char::isDigit).take(4) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("4-Digit PIN Lock ON/OFF", color = Color.White, fontSize = 13.sp)
                        Switch(checked = pinOn, onCheckedChange = { pinOn = it })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { ownerPhotoPicker.launch("image/*") }) {
                            Text("Gallery Pic", color = Color(0xFFFBBF24))
                        }
                        Button(
                            onClick = {
                                agentManager.saveOwner(
                                    snapshot.owner.copy(
                                        name = name,
                                        username = username,
                                        email = email,
                                        bio = bio,
                                        pinCode = pinCode.ifBlank { "1234" },
                                        pinEnabled = pinOn
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                        ) {
                            Text("Save Owner", color = Color.White)
                        }
                    }
                }

                1 -> {
                    var rName by remember(snapshot.assistant.name) { mutableStateOf(snapshot.assistant.name) }
                    var rGreet by remember(snapshot.assistant.greeting) { mutableStateOf(snapshot.assistant.greeting) }
                    var rPers by remember(snapshot.assistant.personality) { mutableStateOf(snapshot.assistant.personality) }
                    var rCustom by remember(snapshot.assistant.customPersonalityPrompt) {
                        mutableStateOf(snapshot.assistant.customPersonalityPrompt)
                    }
                    var rLang by remember(snapshot.assistant.language) { mutableStateOf(snapshot.assistant.language) }
                    var rMood by remember(snapshot.assistant.mood) { mutableStateOf(snapshot.assistant.mood) }
                    var rVoiceId by remember(snapshot.assistant.voiceId) { mutableIntStateOf(snapshot.assistant.voiceId) }

                    OwnerField("Ruqaiya Name", rName) { rName = it }
                    OwnerField("Greeting", rGreet) { rGreet = it }
                    OutlinedButton(onClick = { ruqaiyaPhotoPicker.launch("image/*") }) {
                        Text("Change Ruqaiya Pic (Gallery)", color = Color(0xFFFBBF24))
                    }

                    Text("10 Voice Presets:", color = Color(0xFFD8B4FE), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TEN_VOICE_PRESETS) { v ->
                            val sel = rVoiceId == v.id
                            Text(
                                text = "${v.id}. ${v.name} (${v.pitch}/${v.rate})",
                                color = if (sel) Color(0xFF0B0814) else Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .background(if (sel) Color(0xFFF59E0B) else Color(0xFF221A3D), RoundedCornerShape(10.dp))
                                    .clickable {
                                        rVoiceId = v.id
                                        agentManager.voiceAgent.currentVoiceId = v.id
                                        agentManager.voiceAgent.speak("Assalamu alaikum Boss Rubel")
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Text("Personality (9 + Custom):", color = Color(0xFFD8B4FE), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    val personalities = listOf("Professional", "Funny", "Companion", "GF Mode", "Teacher", "Developer", "Hungry", "Nautanki", "Custom")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(personalities) { p ->
                            val sel = rPers == p
                            Text(
                                text = p,
                                color = if (sel) Color(0xFF0B0814) else Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .background(if (sel) Color(0xFF22D3EE) else Color(0xFF221A3D), RoundedCornerShape(10.dp))
                                    .clickable { rPers = p }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (rPers == "Custom") {
                        OwnerField("Custom Personality Prompt", rCustom) { rCustom = it }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Auto", "Bangla", "Hinglish", "English").forEach { lang ->
                            val sel = rLang == lang
                            Text(
                                text = lang,
                                fontSize = 11.sp,
                                color = if (sel) Color(0xFF0B0814) else Color.White,
                                modifier = Modifier
                                    .background(if (sel) Color(0xFFF59E0B) else Color(0xFF221A3D), RoundedCornerShape(8.dp))
                                    .clickable { rLang = lang }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("GF", "Normal", "Friendly").forEach { mood ->
                            val sel = rMood == mood
                            Text(
                                text = "Mood: $mood",
                                fontSize = 11.sp,
                                color = if (sel) Color(0xFF0B0814) else Color.White,
                                modifier = Modifier
                                    .background(if (sel) Color(0xFF8B5CF6) else Color(0xFF221A3D), RoundedCornerShape(8.dp))
                                    .clickable { rMood = mood }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            agentManager.saveAssistant(
                                snapshot.assistant.copy(
                                    name = rName,
                                    greeting = rGreet,
                                    voiceId = rVoiceId,
                                    personality = rPers,
                                    customPersonalityPrompt = rCustom,
                                    language = rLang,
                                    mood = rMood
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                    ) {
                        Text("Save Ruqaiya Settings", color = Color.White)
                    }
                }

                2 -> {
                    var bg by remember(snapshot.homeUi.bgPreset) { mutableStateOf(snapshot.homeUi.bgPreset) }
                    var customHex by remember(snapshot.homeUi.customBgHex) { mutableStateOf(snapshot.homeUi.customBgHex) }
                    var orb by remember(snapshot.homeUi.orbStyle) { mutableStateOf(snapshot.homeUi.orbStyle) }
                    var headL by remember(snapshot.homeUi.headlineLeft) { mutableStateOf(snapshot.homeUi.headlineLeft) }
                    var headR by remember(snapshot.homeUi.headlineRight) { mutableStateOf(snapshot.homeUi.headlineRight) }
                    var cChat by remember(snapshot.homeUi.showCardChat) { mutableStateOf(snapshot.homeUi.showCardChat) }
                    var cImg by remember(snapshot.homeUi.showCardImage) { mutableStateOf(snapshot.homeUi.showCardImage) }
                    var cWrite by remember(snapshot.homeUi.showCardWrite) { mutableStateOf(snapshot.homeUi.showCardWrite) }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Dark", "Purple", "Blue", "Pink", "Custom")) { preset ->
                            val sel = bg == preset
                            Text(
                                text = preset,
                                color = if (sel) Color(0xFF0B0814) else Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .background(if (sel) Color(0xFFF59E0B) else Color(0xFF221A3D), RoundedCornerShape(8.dp))
                                    .clickable { bg = preset }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (bg == "Custom") OwnerField("Custom Hex (#RRGGBB)", customHex) { customHex = it }

                    Text("12 Orb Styles:", color = Color(0xFFD8B4FE), fontSize = 12.sp)
                    val orbs12 = listOf("Neon", "Classic", "Galaxy", "Solar", "Crystal", "Ocean", "Lava", "Aurora", "Plasma", "Glass", "Pulse", "Minimal")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(orbs12) { style ->
                            val sel = orb == style
                            Text(
                                text = style,
                                color = if (sel) Color(0xFF0B0814) else Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .background(if (sel) Color(0xFF22D3EE) else Color(0xFF221A3D), RoundedCornerShape(8.dp))
                                    .clickable { orb = style }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    OwnerField("Headline", headL) { headL = it }
                    OwnerField("Subheadline", headR) { headR = it }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Chat Card", color = Color.White, fontSize = 12.sp)
                        Switch(checked = cChat, onCheckedChange = { cChat = it })
                        Text("Sketch", color = Color.White, fontSize = 12.sp)
                        Switch(checked = cImg, onCheckedChange = { cImg = it })
                        Text("Write", color = Color.White, fontSize = 12.sp)
                        Switch(checked = cWrite, onCheckedChange = { cWrite = it })
                    }

                    Button(
                        onClick = {
                            agentManager.saveHomeUi(
                                snapshot.homeUi.copy(
                                    bgPreset = bg,
                                    customBgHex = customHex,
                                    orbStyle = orb,
                                    headlineLeft = headL,
                                    headlineRight = headR,
                                    showCardChat = cChat,
                                    showCardImage = cImg,
                                    showCardWrite = cWrite
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                    ) {
                        Text("Save Home Design", color = Color.White)
                    }
                }

                3 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { agentManager.masterAllAgents(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                        ) { Text("Sob Chalu", color = Color.White) }
                        Button(
                            onClick = { agentManager.masterAllAgents(false) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48))
                        ) { Text("Sob Bondho", color = Color.White) }
                    }

                    ALL_30_AGENT_NAMES.forEach { (id, label) ->
                        val isOn = snapshot.agentToggles[id] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1C1633), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("$id. $label", color = Color.White, fontSize = 13.sp)
                            Switch(
                                checked = isOn,
                                onCheckedChange = { next -> agentManager.toggleAgent(id, next, label) }
                            )
                        }
                    }
                }

                4 -> {
                    var gemKey by remember(snapshot.keys.geminiKey) { mutableStateOf(snapshot.keys.geminiKey) }
                    var groqRaw by remember(snapshot.keys.groqKeysRaw) { mutableStateOf(snapshot.keys.groqKeysRaw) }
                    val detected = when {
                        gemKey.trim().startsWith("AIza") -> "Auto-Detected: Gemini Key"
                        groqRaw.trim().startsWith("gsk_") -> "Auto-Detected: Groq Multi-Keys"
                        else -> "No external key (Offline Devil Brain active)"
                    }
                    Text(detected, color = Color(0xFF34D399), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Failover: Gemini 2.0-flash -> 2.5-flash -> 2.0-flash-lite -> 1.5-flash | Groq llama-3.1-8b-instant -> gpt-oss-120b -> llama-4-scout-17b (preview/tts/audio/pro BANNED)",
                        color = Color(0xFFA7A3B8),
                        fontSize = 11.sp
                    )
                    OwnerField("Gemini API Key (AIza...)", gemKey) { gemKey = it }
                    OwnerField("Groq Keys (gsk_1, gsk_2)", groqRaw) { groqRaw = it }
                    Button(
                        onClick = {
                            agentManager.saveKeys(
                                snapshot.keys.copy(geminiKey = gemKey, groqKeysRaw = groqRaw)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                    ) { Text("Save Keys", color = Color(0xFF0B0814), fontWeight = FontWeight.Bold) }
                }

                5 -> {
                    var apiKey by remember(snapshot.firebaseConfig.apiKey) { mutableStateOf(snapshot.firebaseConfig.apiKey) }
                    var authDomain by remember(snapshot.firebaseConfig.authDomain) { mutableStateOf(snapshot.firebaseConfig.authDomain) }
                    var projectId by remember(snapshot.firebaseConfig.projectId) { mutableStateOf(snapshot.firebaseConfig.projectId) }
                    var appId by remember(snapshot.firebaseConfig.appId) { mutableStateOf(snapshot.firebaseConfig.appId) }
                    var clientId by remember(snapshot.firebaseConfig.clientId) { mutableStateOf(snapshot.firebaseConfig.clientId) }

                    OwnerField("Firebase apiKey", apiKey) { apiKey = it }
                    OwnerField("authDomain", authDomain) { authDomain = it }
                    OwnerField("projectId", projectId) { projectId = it }
                    OwnerField("appId", appId) { appId = it }
                    OwnerField("Google clientId", clientId) { clientId = it }

                    Button(
                        onClick = {
                            agentManager.saveFirebaseConfig(
                                FirebaseUserConfig(apiKey, authDomain, projectId, appId, clientId)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                    ) {
                        Text("Save Firebase Config", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                6 -> {
                    Text("Memories: ${memories.size} | Learned Habits: ${learned.size} | Actions: ${actionLogs.size}", color = Color(0xFFFDE68A), fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val json = agentManager.exportBrainAndDataJson()
                                    clipboard.setText(AnnotatedString(json))
                                    agentManager.announce("Brain & Data JSON clipboard e copy holo Boss!")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                        ) { Text("Export Brain JSON", color = Color.White) }

                        Button(
                            onClick = { agentManager.resetAllAppData() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48))
                        ) { Text("RESET All", color = Color.White) }
                    }
                    memories.take(6).forEach { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${m.keyLabel}: ${m.valueText}", color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                scope.launch {
                                    agentManager.db.memoryDao().deleteById(m.id)
                                    agentManager.announce("Memory delete holo Boss!", speakToo = false)
                                }
                            }) { Text("Delete", color = Color(0xFFFB7185), fontSize = 11.sp) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerField(label: String, value: String, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, fontSize = 11.sp, color = Color(0xFFC4B5FD))
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF0B0814),
                unfocusedContainerColor = Color(0xFF0B0814),
                focusedBorderColor = Color(0xFF8B5CF6),
                unfocusedBorderColor = Color(0xFF2D244C),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        )
    }
}
