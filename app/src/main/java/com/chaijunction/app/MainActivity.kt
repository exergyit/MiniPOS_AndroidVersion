package com.chaijunction.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.chaijunction.app.navigation.AppNavGraph
import com.chaijunction.app.ui.AppStartViewModel
import com.chaijunction.app.ui.theme.ChaiJunctionTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChaiJunctionTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot()
                }
            }
        }
    }
}

/**
 * Picks the initial route based on whether onboarding has run (Spec S1-2). While the start
 * destination is being resolved the screen stays blank — the resolution is sub-millisecond on a
 * device because it's a single Room read on the IO dispatcher.
 */
@Composable
private fun AppRoot(viewModel: AppStartViewModel = hiltViewModel()) {
    val start by viewModel.startDestination.collectAsState()
    start?.let { AppNavGraph(startDestination = it) }
}
