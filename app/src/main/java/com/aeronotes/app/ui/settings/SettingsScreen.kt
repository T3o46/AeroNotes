package com.aeronotes.app.ui.settings

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aeronotes.app.BuildConfig
import com.aeronotes.app.data.model.AiStudyMode
import com.aeronotes.app.updater.AppUpdater
import java.io.File
import java.util.Locale

private val PresetModels = listOf(
    "gemini-2.5-flash",
    "gemini-2.5-pro",
    "gemini-2.0-flash"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var apiKeyDraft by remember { mutableStateOf(state.settings.geminiApiKey) }
    var modelDraft by remember { mutableStateOf(state.settings.geminiModel) }
    var contextDraft by remember { mutableStateOf(state.settings.aerospaceContext) }
    var showKey by remember { mutableStateOf(false) }

    LaunchedEffect(state.settings) {
        if (apiKeyDraft.isEmpty() && state.settings.geminiApiKey.isNotEmpty()) {
            apiKeyDraft = state.settings.geminiApiKey
        }
        if (modelDraft.isEmpty()) {
            modelDraft = state.settings.geminiModel
        }
        if (contextDraft.isEmpty()) {
            contextDraft = state.settings.aerospaceContext
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AeroNotes Settings") },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.saveApiKey(apiKeyDraft)
                        viewModel.saveModel(modelDraft)
                        viewModel.saveAerospaceContext(contextDraft)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Google Gemini Vision AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Used when you circle a matrix, equation, or diagram with the AI Circle tool. Create a free API key at aistudio.google.com/apikey.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            label = { Text("Gemini API Key") },
                            placeholder = { Text("AIza...") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Model", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PresetModels.forEach { preset ->
                                FilterChip(
                                    selected = modelDraft == preset,
                                    onClick = { modelDraft = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = modelDraft,
                            onValueChange = { modelDraft = it },
                            label = { Text("Custom Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = {
                                viewModel.saveApiKey(apiKeyDraft)
                                viewModel.saveModel(modelDraft)
                            }) {
                                Text("Save AI Settings")
                            }
                            FilledTonalButton(
                                onClick = { viewModel.testConnection(apiKeyDraft, modelDraft) },
                                enabled = !state.isTestingConnection
                            ) {
                                if (state.isTestingConnection) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Test Connection")
                            }
                        }

                        state.connectionTestResult?.let { msg ->
                            val ok = state.connectionTestSuccess == true
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (ok) Icons.Default.CheckCircle else Icons.Default.Error,
                                        contentDescription = null,
                                        tint = if (ok) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (ok) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Study & Stylus Preferences",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text("Default Circle-to-AI Mode", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiStudyMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.settings.defaultStudyMode == mode,
                                    onClick = { viewModel.saveDefaultStudyMode(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Palm Rejection (Stylus Only Draw)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "When enabled, finger touches pan/zoom while your stylus writes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.palmRejectionEnabled,
                                onCheckedChange = viewModel::savePalmRejection
                            )
                        }

                        OutlinedTextField(
                            value = contextDraft,
                            onValueChange = { contextDraft = it },
                            label = { Text("Aerospace Study Context") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FilledTonalButton(onClick = { viewModel.saveAerospaceContext(contextDraft) }) {
                            Text("Save Study Context")
                        }
                    }
                }

                // App Updates Card (GitHub Releases OTA)
                AppUpdatesCard(
                    updateState = state.updateState,
                    onCheckUpdates = viewModel::checkForUpdates,
                    onDownloadAndInstall = {
                        viewModel.downloadAndInstallUpdate { apkFile ->
                            launchApkInstall(context, viewModel.appUpdater, apkFile)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AppUpdatesCard(
    updateState: UpdateUiState,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstall: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "App Updates (GitHub OTA)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Installed: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) • ${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onCheckUpdates,
                enabled = updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading
            ) {
                if (updateState is UpdateUiState.Checking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (updateState is UpdateUiState.Checking) "Checking..." else "Check for Updates")
            }

            when (updateState) {
                UpdateUiState.Idle, UpdateUiState.Checking -> Unit
                is UpdateUiState.UpToDate -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "You are on the latest version (v${updateState.latestVersion}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                UpdateUiState.NoReleases -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No published GitHub releases found yet.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                is UpdateUiState.Available -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Update available: ${updateState.release.tagName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (updateState.release.releaseNotes.isNotBlank()) {
                                Text(
                                    updateState.release.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Button(onClick = onDownloadAndInstall) {
                                Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download & Install")
                            }
                        }
                    }
                }
                is UpdateUiState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val dlStr = String.format(Locale.US, "%.1f MB", updateState.downloadedMb)
                        val totStr = updateState.totalMb?.let { String.format(Locale.US, " / %.1f MB", it) }.orEmpty()
                        Text("Downloading ${updateState.release.tagName}: $dlStr$totStr", style = MaterialTheme.typography.bodySmall)
                        if (updateState.progressFraction != null) {
                            LinearProgressIndicator(
                                progress = { updateState.progressFraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                is UpdateUiState.ReadyToInstall -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Downloaded ${updateState.release.tagName}. If Android asked to allow 'Install unknown apps', enable it and tap below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Button(onClick = onDownloadAndInstall) {
                                Text("Install Downloaded APK")
                            }
                        }
                    }
                }
                is UpdateUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = updateState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

internal fun launchApkInstall(context: Context, updater: AppUpdater, apkFile: File) {
    if (!updater.canInstallPackages()) {
        context.startActivity(updater.createUnknownSourcesSettingsIntent())
    } else {
        context.startActivity(updater.createInstallIntent(apkFile))
    }
}
