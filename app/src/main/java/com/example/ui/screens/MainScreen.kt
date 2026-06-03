package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.viewmodel.PlannerViewModel

sealed class Screen(val title: String) {
    object Queue : Screen("Queue")
    object Categories : Screen("Categories")
    object Sync : Screen("Cloud Sync")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: PlannerViewModel,
    modifier: Modifier = Modifier
) {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Queue) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Remake Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (currentScreen) {
                                Screen.Queue -> "Active Production Queue"
                                Screen.Categories -> "Content Categories"
                                Screen.Sync -> "Database Cloud Sync Settings"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.testTag("app_navigation_bar")
            ) {
                NavigationBarItem(
                    selected = currentScreen == Screen.Queue,
                    onClick = { currentScreen = Screen.Queue },
                    icon = { Icon(Icons.Default.VideoLibrary, contentDescription = "Queue") },
                    label = { Text("Queue") },
                    modifier = Modifier.testTag("nav_queue_tab")
                )
                NavigationBarItem(
                    selected = currentScreen == Screen.Categories,
                    onClick = { currentScreen = Screen.Categories },
                    icon = { Icon(Icons.Default.Folder, contentDescription = "Categories") },
                    label = { Text("Categories") },
                    modifier = Modifier.testTag("nav_categories_tab")
                )
                NavigationBarItem(
                    selected = currentScreen == Screen.Sync,
                    onClick = { currentScreen = Screen.Sync },
                    icon = { Icon(Icons.Default.CloudSync, contentDescription = "Cloud Sync") },
                    label = { Text("Sync Settings") },
                    modifier = Modifier.testTag("nav_sync_tab")
                )
            }
        }
    ) { innerPadding ->
        // Direct non-blocking view switching
        when (currentScreen) {
            Screen.Queue -> QueueScreen(viewModel = viewModel, modifier = Modifier.padding(innerPadding))
            Screen.Categories -> FoldersScreen(viewModel = viewModel, modifier = Modifier.padding(innerPadding))
            Screen.Sync -> SettingsScreen(viewModel = viewModel, modifier = Modifier.padding(innerPadding))
        }

        // Render the transparent Share Intention intercept dialog at root level
        ShareInterceptSheet(viewModel = viewModel)
    }
}
