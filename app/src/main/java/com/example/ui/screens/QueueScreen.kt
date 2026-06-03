package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.Folder
import com.example.data.model.YouTubeVideo
import com.example.ui.viewmodel.PlannerViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QueueScreen(
    viewModel: PlannerViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val videos by viewModel.filteredVideos.collectAsState()
    val folders by viewModel.rawFolders.collectAsState()
    val selectedFolderId by viewModel.selectedFolderId.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedStatus by viewModel.selectedStatus.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var manualUrl by remember { mutableStateOf("") }
    var manualFolderId by remember { mutableStateOf<String?>(null) }
    var manualStatus by remember { mutableStateOf("selected") }
    var isSavingManual by remember { mutableStateOf(false) }

    val statuses = listOf("selected", "planned", "recorded", "edited", "published")

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.testTag("add_video_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add YouTube Video")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search Bar & Filter Row
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_input"),
                placeholder = { Text("Search titles or channels...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            // Folders Selection Chips (Horizontal Row)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFolderId == null,
                        onClick = { viewModel.setFolderFilter(null) },
                        label = { Text("All Folders") },
                        leadingIcon = if (selectedFolderId == null) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
                items(folders, key = { it.id }) { folder ->
                    val color = runCatching { Color(android.graphics.Color.parseColor(folder.colorHex)) }.getOrDefault(MaterialTheme.colorScheme.secondary)
                    FilterChip(
                        selected = selectedFolderId == folder.id,
                        onClick = { viewModel.setFolderFilter(folder.id) },
                        label = { Text(folder.name) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                        },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFolderId == folder.id,
                            selectedBorderColor = color,
                            selectedBorderWidth = 2.dp
                        )
                    )
                }
            }

            // Status Filter Scrollable Row
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    ElevatedFilterChip(
                        selected = selectedStatus == null,
                        onClick = { viewModel.setStatusFilter(null) },
                        label = { Text("Any Status") }
                    )
                }
                items(statuses) { status ->
                    val displayStatus = status.replaceFirstChar { it.uppercase() }
                    val (bgCol, txtCol) = getSleekStatusColors(status)
                    ElevatedFilterChip(
                        selected = selectedStatus == status,
                        onClick = { viewModel.setStatusFilter(status) },
                        label = { Text(displayStatus) },
                        colors = FilterChipDefaults.elevatedFilterChipColors(
                            selectedContainerColor = bgCol,
                            selectedLabelColor = txtCol
                        )
                    )
                }
            }

            // Syncing Status Banner (Shows if Firebase Sync is active)
            val syncEnabled by viewModel.syncEnabled.collectAsState()
            val firebaseUrl by viewModel.firebaseUrl.collectAsState()
            val googleSyncEnabled by viewModel.googleSyncEnabled.collectAsState()
            if (syncEnabled && firebaseUrl.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.CloudQueue,
                            contentDescription = "Syncing with cloud",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (googleSyncEnabled) "Cloud backup active (Google Automatic Setup)" else "Cloud backup enabled (Firebase)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Video List Queue
            AnimatedContent(
                targetState = videos.isEmpty(),
                label = "video_list"
            ) { isEmpty ->
                if (isEmpty) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.OndemandVideo,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                modifier = Modifier.size(80.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Queue is empty!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Share a YouTube video directly to this app or touch the + button to add one manually.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.outline,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("video_queue_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(videos, key = { it.id }) { video ->
                            val folder = folders.find { it.id == video.folderId }
                            VideoCard(
                                video = video,
                                folder = folder,
                                statuses = statuses,
                                onStatusChange = { newStatus ->
                                    viewModel.updateVideoStatus(video, newStatus)
                                    Toast.makeText(context, "Status set to ${newStatus.uppercase()}", Toast.LENGTH_SHORT).show()
                                },
                                onNotesSave = { notes ->
                                    viewModel.saveVideoNotes(video, notes)
                                    Toast.makeText(context, "Notes saved!", Toast.LENGTH_SHORT).show()
                                },
                                onDelete = {
                                    viewModel.deleteVideo(video)
                                    Toast.makeText(context, "Video removed from queue", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Add Video Dialog
    if (showAddDialog) {
        Dialog(onDismissRequest = { if (!isSavingManual) showAddDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Add YouTube Video",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = manualUrl,
                        onValueChange = { manualUrl = it },
                        label = { Text("YouTube URL") },
                        placeholder = { Text("https://www.youtube.com/watch?v=...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_url_input"),
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) }
                    )

                    // Folder Selector
                    Column {
                        Text(
                            text = "Assign Category (Folder)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilterChip(
                                    selected = manualFolderId == null,
                                    onClick = { manualFolderId = null },
                                    label = { Text("None") }
                                )
                            }
                            items(folders) { folder ->
                                val color = runCatching { Color(android.graphics.Color.parseColor(folder.colorHex)) }.getOrDefault(Color.Gray)
                                FilterChip(
                                    selected = manualFolderId == folder.id,
                                    onClick = { manualFolderId = folder.id },
                                    label = { Text(folder.name) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Initial Status Selector
                    Column {
                        Text(
                            text = "Initial Pipeline Status",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(statuses) { status ->
                                FilterChip(
                                    selected = manualStatus == status,
                                    onClick = { manualStatus = status },
                                    label = { Text(status.replaceFirstChar { it.uppercase() }) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = getStatusColor(status).copy(alpha = 0.2f),
                                        selectedLabelColor = getStatusColor(status)
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showAddDialog = false },
                            enabled = !isSavingManual
                        ) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (manualUrl.trim().isEmpty()) {
                                    Toast.makeText(context, "Please enter a YouTube link", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isSavingManual = true
                                viewModel.addVideoManual(manualUrl, manualFolderId, manualStatus) { success, message ->
                                    isSavingManual = false
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                    if (success) {
                                        showAddDialog = false
                                        manualUrl = ""
                                        manualFolderId = null
                                        manualStatus = "selected"
                                    }
                                }
                            },
                            enabled = !isSavingManual,
                            modifier = Modifier.testTag("dialog_save_button")
                        ) {
                            if (isSavingManual) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Add Video")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoCard(
    video: YouTubeVideo,
    folder: Folder?,
    statuses: List<String>,
    onStatusChange: (String) -> Unit,
    onNotesSave: (String) -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var notesText by remember { mutableStateOf(video.notes) }

    val statusColor = getStatusColor(video.status)
    val statusColorPair = remember(video.status) { getSleekStatusColors(video.status) }
    val folderColor = remember(folder) {
        folder?.let {
            runCatching { Color(android.graphics.Color.parseColor(it.colorHex)) }.getOrDefault(Color.Gray)
        } ?: Color.Gray
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("video_card_${video.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                // Video oEmbed Thumbnail image load
                Box(
                    modifier = Modifier
                        .size(100.dp, 60.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = video.thumbnailUrl,
                        contentDescription = "Thumbnail for ${video.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    // Category folders and Status tags
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (folder != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(folderColor.copy(alpha = 0.15f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                  Text(
                                      text = folder.name,
                                      style = MaterialTheme.typography.labelSmall,
                                      color = folderColor,
                                      fontWeight = FontWeight.Bold
                                  )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Gray.copy(alpha = 0.15f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Unsorted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Status Tag using the crisp, high-contrast palette from the Sleek Theme
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(statusColorPair.first)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = video.status.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColorPair.second,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    video.channelName?.let { channel ->
                        Text(
                            text = channel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Quick Status transition indicator strip
            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            Spacer(modifier = Modifier.height(8.dp))

            // Step status tracker (Remake Pipeline progress step picker!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                statuses.forEach { step ->
                    val isCurrent = step == video.status
                    val (stepBg, stepTxt) = getSleekStatusColors(step)
                    val activeBg = if (isCurrent) stepBg else Color.Transparent
                    val activeText = if (isCurrent) stepTxt else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(activeBg)
                            .clickable { onStatusChange(step) }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = step.take(3).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = activeText,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Expanded Production Notes and URL Actions
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(8.dp))

                    // Media link
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Video url: ${video.url}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                // Simple copy url
                                // Could copy to clipboard, or simply let Coil/Intent open it
                            }
                        ) {
                            Icon(
                                Icons.Default.OpenInNew,
                                contentDescription = "Open video in browser",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Remake Production Notes (Script & Agenda)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        placeholder = { Text("Script notes, checklist, hooks, or remake details...") },
                        textStyle = MaterialTheme.typography.bodySmall,
                        shape = RoundedCornerShape(8.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onDelete,
                            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete item")
                        }

                        Button(
                            onClick = { onNotesSave(notesText) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Notes", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

// Color mapper helper for state management
fun getSleekStatusColors(status: String): Pair<Color, Color> {
    return when (status.lowercase()) {
        "selected" -> Pair(Color(0xFFF3EDF7), Color(0xFF49454F))
        "planned" -> Pair(Color(0xFFC2E7FF), Color(0xFF004A77))
        "recorded" -> Pair(Color(0xFFFFD966), Color(0xFF744E00))
        "edited" -> Pair(Color(0xFFE8DEF8), Color(0xFF21005D))
        "published" -> Pair(Color(0xFFC6FFD8), Color(0xFF003916))
        else -> Pair(Color(0xFFF3EDF7), Color(0xFF49454F))
    }
}

@Composable
fun getStatusColor(status: String): Color {
    return getSleekStatusColors(status).second
}

