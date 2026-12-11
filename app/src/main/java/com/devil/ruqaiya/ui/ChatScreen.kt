package com.devil.ruqaiya.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devil.ruqaiya.agent.AgentManager
import com.devil.ruqaiya.data.AppDataSnapshot

@Composable
fun ChatScreen(
    agentManager: AgentManager,
    snapshot: AppDataSnapshot,
    onOpenMicSheet: () -> Unit
) {
    val messages by agentManager.chatMessages.collectAsState()
    val isThinking by agentManager.isThinking.collectAsState()
    var inputText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0814))
            .padding(bottom = 68.dp)
    ) {
        // Top header: Ruqaiya - Here to help
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF141024))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${snapshot.assistant.name} - Here to help",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                Text(
                    text = "${snapshot.assistant.personality} · ${snapshot.assistant.language}",
                    color = Color(0xFFFBBF24),
                    fontSize = 11.sp
                )
            }
            IconButton(
                onClick = onOpenMicSheet,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF8B5CF6))
            ) {
                Icon(Icons.Default.Mic, contentDescription = "Voice", tint = Color.White)
            }
        }

        if (isThinking) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFFF59E0B),
                trackColor = Color(0xFF1F1638)
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) Color(0xFF3A2908) else Color(0xFF211640)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .border(
                                width = 1.dp,
                                color = if (isUser) Color(0xFFF59E0B) else Color(0xFF8B5CF6),
                                shape = RoundedCornerShape(20.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (isUser) "Boss ${snapshot.owner.name}" else snapshot.assistant.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isUser) Color(0xFFFDE68A) else Color(0xFFD8B4FE)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = msg.content,
                                color = Color.White,
                                fontSize = 14.sp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(msg.content))
                                    agentManager.announce("Copy holo Boss!", speakToo = false)
                                }) {
                                    Icon(Icons.Default.ContentCopy, null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Copy", fontSize = 11.sp, color = Color(0xFFCBD5E1))
                                }
                                if (!isUser) {
                                    TextButton(onClick = { agentManager.regenerateLastChat() }) {
                                        Icon(Icons.Default.Refresh, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Regenerate", fontSize = 11.sp, color = Color(0xFFFBBF24))
                                    }
                                    TextButton(onClick = { agentManager.voiceAgent.speak(msg.content) }) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Color(0xFF22D3EE), modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Speak", fontSize = 11.sp, color = Color(0xFF22D3EE))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Message Ruqaiya + Send
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF141024))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Message ${snapshot.assistant.name}...", color = Color(0xFF94A3B8)) },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF0B0814),
                    unfocusedContainerColor = Color(0xFF0B0814),
                    focusedBorderColor = Color(0xFFF59E0B),
                    unfocusedBorderColor = Color(0xFF3A2C60),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF59E0B)),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = {
                    val clean = inputText.trim()
                    if (clean.isNotBlank()) {
                        inputText = ""
                        agentManager.sendChatOrCommand(clean)
                    }
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = Color(0xFF0B0814)
                    )
                }
            }
        }
    }
}
