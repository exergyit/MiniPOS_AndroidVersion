package com.chaijunction.app.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * Spec Phase 8 / S1-2 — first-launch Onboarding.
 *
 * Steps:
 *   0. Shop name + GST.
 *   1. Google sign-in for backup (skippable, with warning).
 *   2. "All set!" → caller navigates to Dashboard via [onFinished].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    Scaffold(
        topBar = { TopAppBar(title = { Text("Welcome to ChaiJunction") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
        ) {
            LinearProgressIndicator(
                progress = (state.step + 1) / 3f,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(24.dp))
            when (state.step) {
                0 -> StepShopDetails(state, viewModel)
                1 -> StepGoogleSignIn(state, viewModel)
                2 -> StepAllSet(onFinished = onFinished)
            }
        }
    }
}

@Composable
private fun StepShopDetails(state: OnboardingState, viewModel: OnboardingViewModel) {
    Text("Step 1 of 3 — Shop details", style = MaterialTheme.typography.titleLarge)
    Spacer(modifier = Modifier.height(16.dp))
    OutlinedTextField(
        value = state.shopName,
        onValueChange = viewModel::setShopName,
        label = { Text("Shop name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
        value = state.gstNumber,
        onValueChange = viewModel::setGstNumber,
        label = { Text("GST number (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(24.dp))
    Button(
        onClick = { viewModel.completeStep1 {} },
        enabled = state.shopName.isNotBlank(),
        modifier = Modifier.fillMaxWidth()
    ) { Text("Next") }
}

@Composable
private fun StepGoogleSignIn(state: OnboardingState, viewModel: OnboardingViewModel) {
    Text("Step 2 of 3 — Backup", style = MaterialTheme.typography.titleLarge)
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        "Sign in with Google to back up your data to Google Drive automatically. " +
            "You can skip this and configure it later from Settings.",
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(modifier = Modifier.height(16.dp))
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result -> viewModel.onSignInResult(result.data) }

    if (state.googleEmail.isNotBlank()) {
        Text("Signed in: ${state.googleEmail}", style = MaterialTheme.typography.bodyMedium)
    }
    state.signInError?.let {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(modifier = Modifier.height(16.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = viewModel::skipSignIn,
            modifier = Modifier.weight(1f)
        ) { Text("Skip") }
        Button(
            onClick = {
                if (state.googleEmail.isNotBlank()) viewModel.proceedAfterSignIn()
                else launcher.launch(viewModel.signInIntent())
            },
            modifier = Modifier.weight(1f)
        ) { Text(if (state.googleEmail.isNotBlank()) "Continue" else "Sign in") }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        "Backup will not work without sign-in.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun StepAllSet(onFinished: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("All set!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Your shop is ready. Add categories, items, and start billing.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onFinished, modifier = Modifier.fillMaxWidth()) { Text("Go to Dashboard") }
    }
}
