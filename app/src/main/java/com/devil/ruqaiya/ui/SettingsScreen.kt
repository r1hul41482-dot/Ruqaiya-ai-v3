package com.devil.ruqaiya.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.devil.ruqaiya.voice.VoiceModelDownloader
import com.devil.ruqaiya.voice.OfflineVoiceExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devil.ruqaiya.agent.AgentManager
import com.devil.ruqaiya.data.AppDataSnapshot
import com.devil.ruqaiya.service.RuqaiyaAccessibilityService

@Composable
fun SettingsScreen(
    agentManager: AgentManager,
    snapshot: AppDataSnapshot
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0814))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings · Ruqaiya Pro V23 (v5.0)",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        // PROFILE (tap korle Owner form khulbe)
        var showOwner by remember { mutableStateOf(false) }
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF151026)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Profile · Boss Rubel", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Owner, Ruqaiya, Keys, Data sob ekhane", color = Color(0xFFA7A3B8), fontSize = 11.sp)
                }
                OutlinedButton(onClick = { showOwner = !showOwner }) {
                    Text(if (showOwner) "Bondho Koro" else "Khulo", color = Color(0xFFFBBF24), fontSize = 12.sp)
                }
            }
        }
        if (showOwner) {
            OwnerControlScreen(agentManager = agentManager, snapshot = snapshot)
        }

        // Background Services Controls (ONLY enabled by explicit Boss permission)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF151026)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Background Services (Boss Permission Only)",
                    color = Color(0xFFFBBF24),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("WakeWordService (Hey Ruqaiya)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Silent notification · Battery <20% auto OFF", color = Color(0xFFA7A3B8), fontSize = 11.sp)
                    }
                    Switch(
                        checked = snapshot.wakeWordServiceOn,
                        onCheckedChange = { agentManager.setWakeWordServiceEnabled(it) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Phone Control Accessibility", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (RuqaiyaAccessibilityService.isEnabled(context)) "Connected ✅" else "OFF — Tap button to enable",
                            color = Color(0xFF22D3EE),
                            fontSize = 11.sp
                        )
                    }
                    OutlinedButton(onClick = {
                        RuqaiyaAccessibilityService.openAccessibilitySettings(context)
                    }) {
                        Text("Accessibility", color = Color(0xFFFBBF24), fontSize = 12.sp)
                    }
                }
            }
        }

        // Voice Model Download (Bangla + English, offline)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF151026)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Voice Model (Bangla + English)", color = Color(0xFF22D3EE), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Beep chara continuous mic er jonno. Ekbar download, tarpor net lagbe na. ~130MB", color = Color(0xFFA7A3B8), fontSize = 11.sp)
                var voiceStatus by remember { mutableStateOf(VoiceModelDownloader.status(context)) }
                var downloading by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                Text(voiceStatus, color = Color.White, fontSize = 12.sp)
                Button(
                    enabled = !downloading,
                    onClick = {
                        downloading = true
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                VoiceModelDownloader.downloadAll(context) { msg ->
                                    scope.launch(Dispatchers.Main) { voiceStatus = msg }
                                }
                            }
                            downloading = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6))
                ) { Text(if (downloading) "Download hocche..." else "Model Download Koro", color = Color.White) }
                Button(enabled = !downloading, onClick = {
                    downloading = true
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            OfflineVoiceExtractor.extractAll(context) { m ->
                                scope.launch(Dispatchers.Main) { voiceStatus = m }
                            }
                        }
                        voiceStatus = msg; downloading = false
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))) {
                    Text("Model Extract + Test", color = Color.White)
                }
            }
        }

        // Devil Brain 63% + Feeling Engine + Hacking Teacher
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF151026)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Devil Brain (${snapshot.devilBrainPowerPercent}%) · Feeling & Teacher",
                    color = Color(0xFF34D399),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Boss er Feeling Bujho", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Mood bujhe empathy diye reply korbe", color = Color(0xFFA7A3B8), fontSize = 11.sp)
                    }
                    Switch(
                        checked = snapshot.bossFeelingEnabled,
                        onCheckedChange = {
                            agentManager.toggleFeelingOrTeacher(
                                bossFeeling = it,
                                label = "Boss er Feeling ${if (it) "ON" else "OFF"} holo Boss!"
                            )
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Devil er Nijer Feeling", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Khusi / Mon Kharap / Rag / Boring / Excited", color = Color(0xFFA7A3B8), fontSize = 11.sp)
                    }
                    Switch(
                        checked = snapshot.devilFeelingEnabled,
                        onCheckedChange = {
                            agentManager.toggleFeelingOrTeacher(
                                devilFeeling = it,
                                label = "Devil er Feeling ${if (it) "ON" else "OFF"} holo Boss!"
                            )
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hacking Sikhao Mode", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Safe Ethical Hacking 30-Day Teacher", color = Color(0xFFA7A3B8), fontSize = 11.sp)
                    }
                    Switch(
                        checked = snapshot.hackingTeacherEnabled,
                        onCheckedChange = {
                            agentManager.toggleFeelingOrTeacher(
                                hackingTeacher = it,
                                label = "Hacking Teacher ${if (it) "ON" else "OFF"} holo Boss!"
                            )
                        }
                    )
                }
            }
        }

        // Account & Logout
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF151026)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Account: ${snapshot.user?.email ?: "Not logged in"}", color = Color.White, fontSize = 13.sp)
                Text("UID: ${snapshot.user?.uid ?: "-"}", color = Color(0xFF94A3B8), fontSize = 11.sp)
                Button(
                    onClick = { agentManager.logoutUser() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Log out", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(74.dp))
    }
}
