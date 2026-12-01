package com.aeronotes.app.ui.settings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aeronotes.app.BuildConfig
import com.aeronotes.app.ai.GeminiApiProtocol
import com.aeronotes.app.ai.GeminiModelCatalog
import com.aeronotes.app.ai.GeminiModelOption
import com.aeronotes.app.ai.TokenUsageTier
import com.aeronotes.app.data.model.AiStudyMode
import com.aeronotes.app.data.model.ModelTokenStats
import com.aeronotes.app.updater.AppUpdater
import java.io.File
import java.util.Locale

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

    val mergedModels = remember(state.liveModels) {
        val byId = linkedMapOf<String, GeminiModelOption>()
        GeminiModelCatalog.curatedModels.forEach { byId[it.id] = it }
        state.liveModels.forEach { live ->
            if (!byId.containsKey(live.id)) {
                byId[live.id] = live
            } else {
                byId[live.id] = byId.getValue(live.id).copy(isFromLiveApi = true)
            }
        }
        byId.values.toList()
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
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Select Model", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "Models marked Thinking generate extra reasoning tokens per solve.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { viewModel.fetchLiveModels(apiKeyDraft) },
                                enabled = !state.isLoadingModels
                            ) {
                                if (state.isLoadingModels) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(6.dp))
                                } else {
                                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text("Fetch Live Models")
                            }
                        }

                        state.modelsFetchMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (modelDraft.trim() in GeminiModelCatalog.legacyDeprecatedModels) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEF3C7),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Selected model ($modelDraft) is deprecated by Google. Choose one of the current Gemini 3.5 / 3.8 / 4 models below.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF92400E)
                                    )
                                }
                            }
                        }

                        val liveApiModels = mergedModels.filter { it.protocol == GeminiApiProtocol.LIVE_WEBSOCKET }
                        val restApiModels = mergedModels.filter { it.protocol == GeminiApiProtocol.REST_GENERATE_CONTENT }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (liveApiModels.isNotEmpty()) {
                                Text(
                                    text = "Live API Models (Unlimited Daily Quota • WebSocket)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0E7490)
                                )
                                liveApiModels.forEach { option ->
                                    val usedStats = state.settings.tokenUsageByModel[option.id]
                                    ModelOptionCard(
                                        option = option,
                                        selected = modelDraft.trim() == option.id,
                                        usedStats = usedStats,
                                        onSelect = {
                                            modelDraft = option.id
                                            viewModel.saveModel(option.id)
                                        }
                                    )
                                }
                            }

                            if (restApiModels.isNotEmpty()) {
                                Text(
                                    text = "Standard API Models (Strict LaTeX JSON)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                restApiModels.forEach { option ->
                                    val usedStats = state.settings.tokenUsageByModel[option.id]
                                    ModelOptionCard(
                                        option = option,
                                        selected = modelDraft.trim() == option.id,
                                        usedStats = usedStats,
                                        onSelect = {
                                            modelDraft = option.id
                                            viewModel.saveModel(option.id)
                                        }
                                    )
                                }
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

                // Per-Model Token Usage Dashboard
                TokenUsageCard(
                    usageMap = state.settings.tokenUsageByModel,
                    onResetModel = { modelId -> viewModel.resetTokenUsage(modelId) },
                    onResetAll = { viewModel.resetTokenUsage(null) }
                )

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
private fun ModelOptionCard(
    option: GeminiModelOption,
    selected: Boolean,
    usedStats: ModelTokenStats?,
    onSelect: () -> Unit
) {
    val tierColors = tierBadgeColors(option.tier)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onSelect)
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = option.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = tierColors.first
                    ) {
                        Text(
                            text = option.tier.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tierColors.second,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (option.isUnlimitedDaily) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFCFFAFE)
                        ) {
                            Text(
                                text = "Live API • Unlimited/day",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF155E75),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (option.isRecommended) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "Default",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (usedStats != null && usedStats.totalTokens > 0L) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Used: ${GeminiModelCatalog.formatTokenCount(usedStats.totalTokens)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = option.bestFor,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${option.id} — ${option.description}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TokenUsageCard(
    usageMap: Map<String, ModelTokenStats>,
    onResetModel: (String) -> Unit,
    onResetAll: () -> Unit
) {
    val sorted = remember(usageMap) {
        usageMap.values.sortedByDescending { it.totalTokens }
    }
    val grandTotal = remember(sorted) { sorted.sumOf { it.totalTokens } }
    val totalRequests = remember(sorted) { sorted.sumOf { it.requestCount } }
    val maxForBar = remember(sorted) { (sorted.maxOfOrNull { it.totalTokens } ?: 1L).coerceAtLeast(1L) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Token Usage by Model",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (sorted.isEmpty()) "No token usage recorded yet"
                        else "${GeminiModelCatalog.formatTokenCount(grandTotal)} total tokens across $totalRequests request(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (sorted.isNotEmpty()) {
                    TextButton(onClick = onResetAll) {
                        Text("Reset All")
                    }
                }
            }

            if (sorted.isEmpty()) {
                Text(
                    "Circle a problem with AI Circle or tap Test Connection to track input, output, and thinking tokens per model.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                sorted.forEachIndexed { idx, stats ->
                    if (idx > 0) HorizontalDivider()
                    val tier = GeminiModelCatalog.inferTierForModel(stats.modelId)
                    val tierColors = tierBadgeColors(tier)
                    val displayName = GeminiModelCatalog.findCurated(stats.modelId)?.displayName ?: stats.modelId

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Surface(shape = RoundedCornerShape(6.dp), color = tierColors.first) {
                                        Text(
                                            text = tier.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tierColors.second,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${stats.modelId} • ${stats.requestCount} call(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = GeminiModelCatalog.formatTokenCount(stats.totalTokens),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = { onResetModel(stats.modelId) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Reset ${stats.modelId}",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (stats.totalTokens.toFloat() / maxForBar.toFloat()).coerceIn(0.02f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = buildString {
                                append("Input: ${GeminiModelCatalog.formatTokenCount(stats.promptTokens)}")
                                append("  •  Output: ${GeminiModelCatalog.formatTokenCount(stats.outputTokens)}")
                                append("  •  Thinking: ${GeminiModelCatalog.formatTokenCount(stats.thoughtsTokens)}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun tierBadgeColors(tier: TokenUsageTier): Pair<Color, Color> = when (tier) {
    TokenUsageTier.LOW -> Color(0xFFDCFCE7) to Color(0xFF166534)
    TokenUsageTier.MEDIUM -> Color(0xFFDBEAFE) to Color(0xFF1E40AF)
    TokenUsageTier.HIGH -> Color(0xFFFEF3C7) to Color(0xFF92400E)
    TokenUsageTier.VERY_HIGH -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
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
