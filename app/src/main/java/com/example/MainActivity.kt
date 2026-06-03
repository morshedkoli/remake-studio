package com.example

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.ui.screens.MainScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.PlannerViewModel
import com.example.ui.viewmodel.PlannerViewModelFactory

class MainActivity : ComponentActivity() {

    // View model state initialization backed by database and repo
    private val viewModel: PlannerViewModel by viewModels {
        PlannerViewModelFactory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Scan launch intents for shared content links (YouTube Share)
        handleIntent(intent)

        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // Main scaffold containing bottom navigation views and root sheet
                    MainScreen(
                        viewModel = viewModel,
                        modifier = Modifier
                    )
                }
            }
        }
    }

    // Capture newly received intents if app was running in background (SingleTask/Top)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val type = intent.type

        if (Intent.ACTION_SEND == action && type != null) {
            if ("text/plain" == type) {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: ""
                Log.d("MainActivityTextShare", "Intercepted plain text: $sharedText")
                if (sharedText.isNotEmpty()) {
                    viewModel.handleSharedText(sharedText)
                }
            }
        }
    }
}
