package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.Folder
import com.example.ui.viewmodel.PlannerViewModel
import com.example.ui.viewmodel.ShareIntentState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareInterceptSheet(
    viewModel: PlannerViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shareState by viewModel.shareState.collectAsState()
    val folders by viewModel.rawFolders.collectAsState()

    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var selectedStatus by remember { mutableStateOf("selected") }

    val statuses = remember { listOf("selected", "planned", "recorded", "edited", "published") }

    // If State is NOT Idle, we want to pop up a gorgeous custom Dialog to handle the share!
    if (shareState != ShareIntentState.Idle) {
        Dialog(
            onDismissRequest = { viewModel.dismissShareState() }
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .testTag("share_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Import YouTube Shared Video",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF3B30) // Bold YouTube Red Accent
                    )

                    when (val state = shareState) {
                        is ShareIntentState.Intercepted -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                            ) {
                                CircularProgressIndicator(color = Color(0xFFFF3B30))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Interpreting link and fetching oEmbed details...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is ShareIntentState.LoadingMetadata -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                            ) {
                                CircularProgressIndicator(color = Color(0xFFFF3B30))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Loading Metadata...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is ShareIntentState.MetadataFetched -> {
                            // Render parsed oembed video details card!
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Coil Image thumbnail loading
                                    Box(
                                        modifier = Modifier
                                            .size(90.dp, 54.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black)
                                    ) {
                                        AsyncImage(
                                            model = state.thumbnail,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2
                                        )
                                        state.channelName?.let {
                                            Text(
                                                text = it,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // Choose folder chip Row
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Assign Category (Folder)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    item {
                                        FilterChip(
                                            selected = selectedFolderId == null,
                                            onClick = { selectedFolderId = null },
                                            label = { Text("None") }
                                        )
                                    }
                                    items(folders) { folder ->
                                        val color = runCatching { Color(android.graphics.Color.parseColor(folder.colorHex)) }.getOrDefault(Color.Gray)
                                        FilterChip(
                                            selected = selectedFolderId == folder.id,
                                            onClick = { selectedFolderId = folder.id },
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

                            // Choose pipeline status chip Row
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Assign Pipeline status",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(statuses) { status ->
                                        FilterChip(
                                            selected = selectedStatus == status,
                                            onClick = { selectedStatus = status },
                                            label = { Text(status.replaceFirstChar { it.uppercase() }) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = getStatusColor(status).copy(alpha = 0.2f),
                                                selectedLabelColor = getStatusColor(status)
                                            )
                                        )
                                    }
                                }
                            }

                            // Save import buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { viewModel.dismissShareState() }) {
                                    Text("Dismiss", color = MaterialTheme.colorScheme.outline)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        viewModel.saveSharedVideo(
                                            url = state.url,
                                            title = state.title,
                                            thumbnail = state.thumbnail,
                                            channel = state.channelName,
                                            folderId = selectedFolderId,
                                            status = selectedStatus
                                        )
                                        Toast.makeText(context, "Saved to your remake queue!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3B30)),
                                    modifier = Modifier.testTag("dialog_import_button")
                                ) {
                                    Text("Import Video")
                                }
                            }
                        }

                        is ShareIntentState.Success -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF34C759),
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = { viewModel.dismissShareState() },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Text("Success! Done")
                                }
                            }
                        }

                        is ShareIntentState.Error -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row {
                                    TextButton(onClick = { viewModel.dismissShareState() }) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                        ShareIntentState.Idle -> {
                            // No-op
                        }
                    }
                }
            }
        }
    }
}
