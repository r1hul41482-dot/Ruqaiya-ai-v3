package com.devil.ruqaiya.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.devil.ruqaiya.agent.AgentManager
import com.devil.ruqaiya.data.AppDataSnapshot

@Composable
fun HomeScreen(
    agentManager: AgentManager,
    snapshot: AppDataSnapshot,
    onOpenSettings: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenAgents: (Int) -> Unit,
    onOpenMicSheet: () -> Unit
) {
    val isListening by agentManager.voiceAgent.isListening.collectAsState()
    val isSpeaking by agentManager.voiceAgent.isSpeaking.collectAsState()
    var queryText by remember { mutableStateOf("") }

    val homeUi = snapshot.homeUi
    val bgBrush = when (homeUi.bgPreset) {
        "Purple" -> Brush.verticalGradient(listOf(Color(0xFF190B30), Color(0xFF0E081B)))
        "Blue" -> Brush.verticalGradient(listOf(Color(0xFF0A162E), Color(0xFF070C17)))
        "Pink" -> Brush.verticalGradient(listOf(Color(0xFF280B24), Color(0xFF120814)))
        "Custom" -> {
            val parsed = runCatching { Color(android.graphics.Color.parseColor(homeUi.customBgHex)) }
                .getOrDefault(Color(0xFF0B0814))
            Brush.verticalGradient(listOf(parsed, Color(0xFF08060E)))
        }
        else -> Brush.verticalGradient(listOf(Color(0xFF0B0814), Color(0xFF160E28)))
    }

    val orbPalette = when (homeUi.orbStyle) {
        "Classic" -> listOf(Color(0xFF6366F1), Color(0xFF312E81))
        "Galaxy" -> listOf(Color(0xFF9333EA), Color(0xFF1E1B4B))
        "Solar" -> listOf(Color(0xFFF59E0B), Color(0xFFB45309))
        "Crystal" -> listOf(Color(0xFF38BDF8), Color(0xFF0369A1))
        "Ocean" -> listOf(Color(0xFF06B6D4), Color(0xFF164E63))
        "Lava" -> listOf(Color(0xFFEF4444), Color(0xFF7F1D1D))
        "Aurora" -> listOf(Color(0xFF10B981), Color(0xFF6D28D9))
        "Plasma" -> listOf(Color(0xFFEC4899), Color(0xFF6D28D9))
        "Glass" -> listOf(Color(0x99FFFFFF), Color(0x448B5CF6))
        "Pulse" -> listOf(Color(0xFFFBBF24), Color(0xFF8B5CF6))
        "Minimal" -> listOf(Color(0xFF334155), Color(0xFF0F172A))
        else -> listOf(Color(0xFFA855F7), Color(0xFF22D3EE)) // Neon
    }

    val pulseTransition = rememberInfiniteTransition(label = "orbPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening || isSpeaking) 1.12f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening || isSpeaking) 650 else 1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    val quickActions = listOf(
        Triple("Open App", 17) { onOpenAgents(17) },
        Triple("Call Boss Contact", 27) { onOpenAgents(27) },
        Triple("WhatsApp Search", 17) { onOpenAgents(17) },
        Triple("Build Website", 4) { onOpenAgents(4) },
        Triple("Sketch Photo", 5) { onOpenAgents(5) },
        Triple("Budget Khata", 14) { onOpenAgents(14) },
        Triple("30 Agents Hub", 1) { onOpenAgents(1) }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top RUQAIYA AI + Gear
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "RUQAIYA AI",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFBBF24)
                )
                Text(
                    text = "${snapshot.assistant.personality} · Boss ${snapshot.owner.name}",
                    fontSize = 11.sp,
                    color = Color(0xFFC4B5FD)
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xFF1E1733))
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = Color(0xFFFBBF24)
                )
            }
        }

        // Center big girl portrait + Greeting
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color(0xFF1F1638))
                .border(2.dp, Color(0xFFA855F7).copy(alpha = 0.9f), RoundedCornerShape(32.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (snapshot.assistant.photoUri.isNotBlank()) {
                AsyncImage(
                    model = snapshot.assistant.photoUri,
                    contentDescription = snapshot.assistant.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = snapshot.assistant.name,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(64.dp)
                )
            }
        }

        Text(
            text = homeUi.headlineLeft,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = homeUi.headlineRight,
            fontSize = 14.sp,
            color = Color(0xFFC4B5FD)
        )

        // Big 110dp Neon Glow Mic Orb pulsing when listening/speaking
        Box(
            modifier = Modifier
                .scale(pulseScale)
                .size(150.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(orbPalette))
                .border(
                    width = 3.dp,
                    color = if (isListening) Color(0xFF22D3EE) else Color(0xFFFBBF24),
                    shape = CircleShape
                )
                .clickable { onOpenMicSheet() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Tap to Talk",
                    tint = Color.White,
                    modifier = Modifier.size(52.dp)
                )
                Text(
                    text = when {
                        isListening -> "Listening..."
                        isSpeaking -> "Speaking..."
                        else -> "Tap to Talk"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        // Search "Ask me anything" + Send
        OutlinedTextField(
            value = queryText,
            onValueChange = { queryText = it },
            placeholder = { Text("Ask me anything...", color = Color(0xFF94A3B8)) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF171229),
                unfocusedContainerColor = Color(0xFF141024),
                focusedBorderColor = Color(0xFF8B5CF6),
                unfocusedBorderColor = Color(0xFF2E244D),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            trailingIcon = {
                IconButton(onClick = {
                    val q = queryText.trim()
                    if (q.isNotBlank()) {
                        queryText = ""
                        agentManager.sendChatOrCommand(q)
                        onOpenChat()
                    }
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = Color(0xFFFBBF24)
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // 3 Cards: Chat / Create Image / Write
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (homeUi.showCardChat) {
                HomeFeatureCard(
                    title = "Chat",
                    subtitle = "GF Mode AI",
                    icon = Icons.Default.Chat,
                    accent = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenChat
                )
            }
            if (homeUi.showCardImage) {
                HomeFeatureCard(
                    title = "Create Image",
                    subtitle = "Sobel Sketch",
                    icon = Icons.Default.Brush,
                    accent = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenAgents(5) }
                )
            }
            if (homeUi.showCardWrite) {
                HomeFeatureCard(
                    title = "Write",
                    subtitle = "Notes & Code",
                    icon = Icons.Default.EditNote,
                    accent = Color(0xFF22D3EE),
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenAgents(6) }
                )
            }
        }

        // Quick Actions grid (sajano)
        Text(
            text = "Quick Actions",
            fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFBBF24),
            modifier = Modifier.fillMaxWidth()
        )
        quickActions.withIndex()
            .filter { (homeUi.quickActionsMask and (1 shl it.index)) != 0 }
            .chunked(2).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    rowItems.forEach { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1430)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                                .border(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .clickable { item.value.third() }
                        ) {
                            Text(
                                text = item.value.first,
                                color = Color(0xFFFDE68A), fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }
                    if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }

        Spacer(modifier = Modifier.height(70.dp))
    }
}

@Composable
private fun HomeFeatureCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF17122B)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = accent)
            Text(text = title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(text = subtitle, color = Color(0xFFA7A3B8), fontSize = 11.sp)
        }
    }
}
