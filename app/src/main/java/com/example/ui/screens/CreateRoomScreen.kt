package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.data.model.PublicProfile
import com.example.data.repository.VoicePartyRepository
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.roomCoverRes
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateRoomScreen(
    myProfile: PublicProfile,
    onCreateRoom: (title: String, topic: String, category: String, coverKey: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Music") }
    var coverKey by remember { mutableStateOf("music") }
    var isSubmitting by remember { mutableStateOf(false) }

    val coverOptions = listOf(
        "music" to "Neon Vinyl",
        "gaming" to "Cyber Pulse",
        "aurora" to "Club Stage",
        "neon" to "Orbit Mic"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Text(
                text = "Start a Voice Party",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Host up to 12 live speakers and unlimited listeners with real-time WebRTC audio.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 60) title = it },
                label = { Text("Room Name") },
                placeholder = { Text("e.g., Late Night Chill & Lo-Fi") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_room_title_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = topic,
                onValueChange = { if (it.length <= 120) topic = it },
                label = { Text("Room Topic / Announcement") },
                placeholder = { Text("What are we talking about tonight?") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("create_room_topic_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text("Category", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoicePartyRepository.ROOM_CATEGORIES.forEach { cat ->
                    val selected = cat == category
                    FilterChip(
                        selected = selected,
                        onClick = { category = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonPurple,
                            selectedLabelColor = Color.White,
                            containerColor = ElevatedSurface,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = GlassStroke,
                            selectedBorderColor = NeonCyan
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text("Stage Atmosphere", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(coverOptions) { (key, label) ->
                    val selected = key == coverKey
                    Surface(
                        onClick = { coverKey = key },
                        shape = RoundedCornerShape(16.dp),
                        color = ElevatedSurface,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) NeonCyan else GlassStroke
                        ),
                        modifier = Modifier.width(140.dp)
                    ) {
                        Column {
                            Image(
                                painter = painterResource(id = roomCoverRes(key)),
                                contentDescription = label,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(82.dp)
                                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) NeonCyan else Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GlassStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Host: ${myProfile.username}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text("12 Speaker Seats · Unlimited Listeners", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Text(category, style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            NeonGradientButton(
                text = if (isSubmitting) "Launching..." else "Go Live Now",
                enabled = title.trim().length >= 2 && !isSubmitting,
                onClick = {
                    isSubmitting = true
                    onCreateRoom(title, topic, category, coverKey)
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "go_live_button"
            )
        }
    }
}
