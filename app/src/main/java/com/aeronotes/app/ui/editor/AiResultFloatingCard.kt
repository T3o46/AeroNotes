package com.aeronotes.app.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aeronotes.app.ai.GeminiModelCatalog
import com.aeronotes.app.data.model.AiStudyMode
import com.aeronotes.app.data.model.TokenUsage
import com.aeronotes.app.math.MathFormulaView
import com.aeronotes.app.math.RichMathText

@Composable
fun AiResultFloatingCard(
    state: AiPanelState,
    onSwitchMode: (AiStudyMode) -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onAskFollowUp: (String) -> Unit,
    onInsertOntoCanvas: () -> Unit,
    onCopyLatex: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state is AiPanelState.Hidden) return

    val clipboard = LocalClipboardManager.current

    Card(
        modifier = modifier
            .widthIn(min = 340.dp, max = 450.dp)
            .heightIn(max = 580.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF06B6D4),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "AeroNotes AI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                val cropBmp: Bitmap? = when (state) {
                    is AiPanelState.Loading -> state.cropBitmap
                    is AiPanelState.Success -> state.cropBitmap
                    is AiPanelState.Error -> state.cropBitmap
                    is AiPanelState.MissingApiKey -> state.cropBitmap
                    AiPanelState.Hidden -> null
                }
                if (cropBmp != null && !cropBmp.isRecycled) {
                    Image(
                        bitmap = cropBmp.asImageBitmap(),
                        contentDescription = "Circled region",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 56.dp, height = 34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                    )
                    Spacer(Modifier.width(6.dp))
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close AI card")
                }
            }

            // Mode switcher
            val activeMode = when (state) {
                is AiPanelState.Loading -> state.mode
                is AiPanelState.Success -> state.mode
                is AiPanelState.Error -> state.mode
                else -> AiStudyMode.SOLVE
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiStudyMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == activeMode && state !is AiPanelState.MissingApiKey,
                        onClick = { onSwitchMode(mode) },
                        label = { Text(mode.shortLabel) }
                    )
                }
            }

            HorizontalDivider()

            // Body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (state) {
                    is AiPanelState.MissingApiKey -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Key, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Gemini API Key Required",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Add your free Google Gemini API key in Settings. Your circled image will be solved automatically as soon as you return.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = onOpenSettings) {
                                    Text("Open Settings")
                                }
                            }
                        }
                    }

                    is AiPanelState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "Analyzing circled work (${state.mode.shortLabel})...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    is AiPanelState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(Modifier.height(8.dp))
                                FilledTonalButton(onClick = onRetry) {
                                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    is AiPanelState.Success -> {
                        val res = state.response
                        var showRecognized by remember(res.recognizedLatex) { mutableStateOf(false) }
                        var showSteps by remember(res) { mutableStateOf(true) }

                        if (res.recognizedLatex.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showRecognized = !showRecognized }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "Recognized Expression",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            if (showRecognized) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (showRecognized) {
                                        Spacer(Modifier.height(6.dp))
                                        MathFormulaView(
                                            latex = res.recognizedLatex,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (res.answerLatex.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (state.mode == AiStudyMode.HINT_ONLY) "Next Step / Formula" else "Answer",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    MathFormulaView(
                                        latex = res.answerLatex,
                                        fontSize = 19.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (res.plainSummary.isNotBlank()) {
                            RichMathText(
                                text = res.plainSummary,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (res.steps.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showSteps = !showSteps },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Step-by-Step (${res.steps.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            if (showSteps) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null
                                        )
                                    }
                                    if (showSteps) {
                                        Spacer(Modifier.height(8.dp))
                                        res.steps.forEachIndexed { idx, step ->
                                            Column(
                                                modifier = Modifier.padding(bottom = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "${idx + 1}. ${step.title}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (step.explanation.isNotBlank()) {
                                                    RichMathText(
                                                        text = step.explanation,
                                                        fontSize = 13.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                if (step.latex.isNotBlank()) {
                                                    MathFormulaView(
                                                        latex = step.latex,
                                                        fontSize = 15.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (res.engineeringNote.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp).padding(top = 2.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    RichMathText(
                                        text = res.engineeringNote,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        if (res.usage != null || res.modelId.isNotBlank()) {
                            TokenUsagePill(modelId = res.modelId, usage = res.usage)
                        }

                        // Follow-up history
                        state.followUps.forEach { msg ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        "You: ${msg.question}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    if (msg.answer.answerLatex.isNotBlank()) {
                                        MathFormulaView(
                                            latex = msg.answer.answerLatex,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    if (msg.answer.plainSummary.isNotBlank()) {
                                        RichMathText(
                                            text = msg.answer.plainSummary,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (msg.answer.usage != null) {
                                        Spacer(Modifier.height(4.dp))
                                        TokenUsagePill(modelId = msg.answer.modelId, usage = msg.answer.usage)
                                    }
                                }
                            }
                        }

                        // Follow-up input
                        var followUpText by remember { mutableStateOf("") }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = followUpText,
                                onValueChange = { followUpText = it },
                                placeholder = { Text("Ask a follow-up...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            IconButton(
                                onClick = {
                                    val q = followUpText
                                    followUpText = ""
                                    onAskFollowUp(q)
                                },
                                enabled = followUpText.isNotBlank() && !state.isSendingFollowUp
                            ) {
                                if (state.isSendingFollowUp) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                                }
                            }
                        }
                    }

                    AiPanelState.Hidden -> Unit
                }
            }

            if (state is AiPanelState.Success) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val latex = state.response.answerLatex.ifBlank { state.response.plainSummary }
                            clipboard.setText(AnnotatedString(latex))
                            onCopyLatex(latex)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy LaTeX")
                    }
                    Button(
                        onClick = onInsertOntoCanvas,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AddBox, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Insert")
                    }
                }
            }
        }
    }
}

@Composable
private fun TokenUsagePill(
    modelId: String,
    usage: TokenUsage?
) {
    val label = buildString {
        if (modelId.isNotBlank()) append(modelId)
        if (usage != null && usage.effectiveTotal > 0L) {
            if (isNotEmpty()) append(" • ")
            append("${GeminiModelCatalog.formatTokenCount(usage.effectiveTotal)} tokens")
            append(" (In ${GeminiModelCatalog.formatTokenCount(usage.promptTokens)}")
            append(" • Out ${GeminiModelCatalog.formatTokenCount(usage.outputTokens)}")
            if (usage.thoughtsTokens > 0L) {
                append(" • Think ${GeminiModelCatalog.formatTokenCount(usage.thoughtsTokens)}")
            }
            append(")")
        }
    }
    if (label.isBlank()) return
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
