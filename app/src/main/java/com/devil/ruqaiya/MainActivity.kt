package com.devil.ruqaiya

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devil.ruqaiya.agent.AgentManager
import com.devil.ruqaiya.service.WakeWordService
import com.devil.ruqaiya.data.AppDataSnapshot
import com.devil.ruqaiya.ui.AgentsScreen
import com.devil.ruqaiya.ui.ChatScreen
import com.devil.ruqaiya.ui.HomeScreen
import com.devil.ruqaiya.ui.LoginScreen
import com.devil.ruqaiya.ui.SettingsScreen
import kotlinx.coroutines.launch

private val RuqaiyaDarkColors = darkColorScheme(
    primary = Color(0xFF8B5CF6),
    secondary = Color(0xFFF59E0B),
    background = Color(0xFF0B0814),
    surface = Color(0xFF151026),
    onPrimary = Color.White,
    onSecondary = Color(0xFF0B0814),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC)
)

class MainActivity : ComponentActivity() {
    private val agentManager: AgentManager by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleWakeIntent(intent)
        if (android.provider.Settings.canDrawOverlays(this)) {
            // Boss Settings theke ON korlei chalu hobe, jor kore na
        } else {
            runCatching {
                startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:$packageName")))
            }
        }

        setContent {
            MaterialTheme(colorScheme = RuqaiyaDarkColors) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B0814)) {
                    RuqaiyaRoot(agentManager)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWakeIntent(intent)
    }

    private fun handleWakeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("WAKE_TRIGGERED", false) == true) {
            agentManager.voiceAgent.playWakeDing()
            agentManager.voiceAgent.speak("Haan Boss bolo?")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuqaiyaRoot(agentManager: AgentManager) {
    val snapshot by agentManager.appSnapshot.collectAsState()
    val pinUnlocked by agentManager.pinUnlocked.collectAsState()
    var currentTab by remember { mutableStateOf("home") }
    var selectedAgentId by remember { mutableIntStateOf(1) }
    var showMicSheet by remember { mutableStateOf(false) }

    val permsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permsLauncher.launch(perms.toTypedArray())
    }

    if (snapshot.user == null) {
        LoginScreen(agentManager = agentManager, snapshot = snapshot)
        return
    }

    if (snapshot.owner.pinEnabled && !pinUnlocked) {
        PinLockScreen(agentManager = agentManager)
        return
    }

    Scaffold(
        containerColor = Color(0xFF0B0814),
        bottomBar = {
            BottomNavWithCenterOrb(
                currentTab = currentTab,
                onSelect = { currentTab = it },
                onOrbClick = { showMicSheet = true }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding().coerceAtMost(0.dp))
        ) {
            when (currentTab) {
                "home" -> HomeScreen(
                    agentManager = agentManager,
                    snapshot = snapshot,
                    onOpenSettings = { currentTab = "settings" },
                    onOpenChat = { currentTab = "chat" },
                    onOpenAgents = { id ->
                        selectedAgentId = id
                        currentTab = "agents"
                    },
                    onOpenMicSheet = { showMicSheet = true }
                )
                "chat" -> ChatScreen(
                    agentManager = agentManager,
                    snapshot = snapshot,
                    onOpenMicSheet = { showMicSheet = true }
                )
                "history" -> HistoryScreen(
                    agentManager = agentManager,
                    snapshot = snapshot
                )
                "settings" -> SettingsScreen(
                    agentManager = agentManager,
                    snapshot = snapshot
                )
                "agents" -> AgentsScreen(
                    agentManager = agentManager,
                    snapshot = snapshot,
                    initialAgentId = selectedAgentId,
                    onNavigateChat = { currentTab = "chat" }
                )
            }
        }
    }

    if (showMicSheet) {
        val listening by agentManager.voiceAgent.isListening.collectAsState()
        val partial by agentManager.voiceAgent.partialText.collectAsState()

        LaunchedEffect(showMicSheet) {
            agentManager.voiceAgent.startListening(
                continuous = false,
                onFinalResult = { spoken ->
                    showMicSheet = false
                    agentManager.sendChatOrCommand(spoken)
                    currentTab = "chat"
                }
            )
        }

        ModalBottomSheet(
            onDismissRequest = {
                agentManager.voiceAgent.stopListening()
                showMicSheet = false
            },
            containerColor = Color(0xFF141024)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (listening) "Ruqaiya is listening..." else "Tap Mic to Speak",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                // Google 4-color Mic ring
                Box(
                    modifier = Modifier
                        .size(190.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.sweepGradient(
                                listOf(
                                    Color(0xFF22D3EE),
                                    Color(0xFF2563EB),
                                    Color(0xFFA855F7),
                                    Color(0xFF22D3EE)
                                )
                            )
                        )
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0814))
                        .clickable {
                            agentManager.voiceAgent.startListening(
                                continuous = false,
                                onFinalResult = { spoken ->
                                    showMicSheet = false
                                    agentManager.sendChatOrCommand(spoken)
                                    currentTab = "chat"
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Mic", tint = Color.White, modifier = Modifier.size(72.dp))
                }
                Text(
                    text = partial.ifBlank { "Bangla / Hinglish / English e bolo Boss..." },
                    color = Color(0xFFC4B5FD),
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { agentManager.voiceAgent.stopListening() }) {
                        Text("Mute", color = Color.White)
                    }
                    Button(
                        onClick = {
                            agentManager.voiceAgent.stopListening()
                            showMicSheet = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) { Text("End", color = Color.White) }
                    OutlinedButton(onClick = { showMicSheet = false }) {
                        Text("Minimize", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavWithCenterOrb(
    currentTab: String,
    onSelect: (String) -> Unit,
    onOrbClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF130F22))
            .border(1.dp, Color(0xFF2B204A))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavTabItem("Home", Icons.Default.Home, currentTab == "home") { onSelect("home") }
        NavTabItem("Chat", Icons.Default.Chat, currentTab == "chat") { onSelect("chat") }
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFA855F7), Color(0xFFF59E0B))))
                .clickable(onClick = onOrbClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Mic, contentDescription = "Center Orb", tint = Color.White)
        }
        NavTabItem("History", Icons.Default.History, currentTab == "history") { onSelect("history") }
        NavTabItem("Settings", Icons.Default.Settings, currentTab == "settings") { onSelect("settings") }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color(0xFFFBBF24) else Color(0xFF94A3B8),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = if (selected) Color(0xFFFBBF24) else Color(0xFF94A3B8),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun HistoryScreen(
    agentManager: AgentManager,
    snapshot: AppDataSnapshot
) {
    val messages by agentManager.chatMessages.collectAsState()
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    val filtered = messages.filter {
        search.isBlank() || it.content.contains(search, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0814))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Chat History (${snapshot.owner.name})",
            color = Color(0xFFFBBF24),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search history...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered.reversed(), key = { it.id }) { m ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151026))) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (m.role == "user") "Boss" else snapshot.assistant.name,
                                color = Color(0xFFFBBF24),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(m.content, color = Color.White, fontSize = 13.sp)
                        }
                        TextButton(onClick = {
                            scope.launch {
                                agentManager.db.chatDao().deleteById(m.id)
                                agentManager.announce("Deleted!", speakToo = false)
                            }
                        }) { Text("Delete", color = Color(0xFFFB7185), fontSize = 11.sp) }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(64.dp))
    }
}

@Composable
private fun PinLockScreen(agentManager: AgentManager) {
    var pin by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0814))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text("Boss 4-Digit PIN Lock", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = {
                val clean = it.filter(Char::isDigit).take(4)
                pin = clean
                if (clean.length == 4) {
                    if (!agentManager.unlockWithPin(clean)) pin = ""
                }
            },
            label = { Text("Enter 4-digit PIN") },
            singleLine = true
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = { agentManager.unlockWithPin(pin) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
        ) { Text("Unlock", color = Color.White) }
    }
}
