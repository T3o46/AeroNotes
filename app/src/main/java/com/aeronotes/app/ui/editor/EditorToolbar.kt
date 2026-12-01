package com.aeronotes.app.ui.editor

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aeronotes.app.data.model.DrawingTool
import com.aeronotes.app.data.model.PaperTemplate
import kotlin.math.roundToInt

private val PenColors = listOf(
    0xFF0F172AL, // Slate Ink
    0xFF2563EBL, // Cobalt
    0xFFDC2626L, // Red
    0xFF059669L, // Emerald
    0xFF7C3AEDL  // Violet
)

private val HighlighterColors = listOf(
    0xFFFACC15L, // Yellow
    0xFF38BDF8L, // Cyan
    0xFF4ADE80L, // Green
    0xFFF472B6L  // Pink
)

@Composable
fun EditorToolbar(
    notebookTitle: String,
    activeTool: DrawingTool,
    penColorArgb: Long,
    penWidth: Float,
    highlighterColorArgb: Long,
    highlighterWidth: Float,
    palmRejectionEnabled: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    currentPageIndex: Int,
    pageCount: Int,
    currentTemplate: PaperTemplate,
    isPdfNotebook: Boolean,
    zoom: Float,
    onBack: () -> Unit,
    onTogglePageRail: () -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectPenColor: (Long) -> Unit,
    onChangePenWidth: (Float) -> Unit,
    onSelectHighlighterColor: (Long) -> Unit,
    onChangeHighlighterWidth: (Float) -> Unit,
    onTogglePalmRejection: () -> Unit,
    onSelectTemplate: (PaperTemplate) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onResetZoom: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showStrokeMenu by remember { mutableStateOf(false) }
    var showTemplateMenu by remember { mutableStateOf(false) }

    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 2.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Library")
            }

            IconButton(onClick = onTogglePageRail) {
                Icon(Icons.AutoMirrored.Filled.ViewSidebar, contentDescription = "Toggle Pages")
            }

            Text(
                text = notebookTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp)
            )

            // Pen tool + stroke popover
            Box {
                ToolChip(
                    selected = activeTool == DrawingTool.PEN,
                    onClick = {
                        if (activeTool == DrawingTool.PEN) showStrokeMenu = true
                        else onSelectTool(DrawingTool.PEN)
                    },
                    icon = { Icon(Icons.Default.Draw, null, modifier = Modifier.size(18.dp)) },
                    label = "Pen"
                )
                DropdownMenu(
                    expanded = showStrokeMenu,
                    onDismissRequest = { showStrokeMenu = false }
                ) {
                    Column(modifier = Modifier.padding(12.dp).width(210.dp)) {
                        Text("Pen Width: ${penWidth.roundToInt()} px", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = penWidth,
                            onValueChange = onChangePenWidth,
                            valueRange = 2f..14f
                        )
                        Text("Highlighter Width: ${highlighterWidth.roundToInt()} px", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = highlighterWidth,
                            onValueChange = onChangeHighlighterWidth,
                            valueRange = 12f..48f
                        )
                    }
                }
            }

            ToolChip(
                selected = activeTool == DrawingTool.HIGHLIGHTER,
                onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
                icon = { Icon(Icons.Default.Brush, null, modifier = Modifier.size(18.dp)) },
                label = "Highlight"
            )

            ToolChip(
                selected = activeTool == DrawingTool.ERASER,
                onClick = { onSelectTool(DrawingTool.ERASER) },
                icon = { Icon(Icons.Default.CleaningServices, null, modifier = Modifier.size(18.dp)) },
                label = "Eraser"
            )

            // Prominent AI Circle Tool
            FilterChip(
                selected = activeTool == DrawingTool.AI_LASSO,
                onClick = { onSelectTool(DrawingTool.AI_LASSO) },
                leadingIcon = {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = { Text("AI Circle", fontWeight = FontWeight.SemiBold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFF06B6D4),
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                )
            )

            Spacer(Modifier.width(4.dp))

            // Quick color dots
            val palette = if (activeTool == DrawingTool.HIGHLIGHTER) HighlighterColors else PenColors
            val selectedColor = if (activeTool == DrawingTool.HIGHLIGHTER) highlighterColorArgb else penColorArgb
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                palette.forEach { argb ->
                    val isSel = selectedColor == argb
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .then(
                                if (isSel) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                else Modifier
                            )
                            .clickable {
                                if (activeTool == DrawingTool.HIGHLIGHTER) onSelectHighlighterColor(argb)
                                else onSelectPenColor(argb)
                            }
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
            }

            FilterChip(
                selected = palmRejectionEnabled,
                onClick = onTogglePalmRejection,
                leadingIcon = {
                    Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(if (palmRejectionEnabled) "Stylus Only" else "Touch Draw") }
            )

            if (!isPdfNotebook) {
                Box {
                    IconButton(onClick = { showTemplateMenu = true }) {
                        Icon(Icons.Default.GridOn, contentDescription = "Paper Template")
                    }
                    DropdownMenu(expanded = showTemplateMenu, onDismissRequest = { showTemplateMenu = false }) {
                        PaperTemplate.entries.forEach { tpl ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (tpl == currentTemplate) "✓ ${tpl.displayName}" else tpl.displayName
                                    )
                                },
                                onClick = {
                                    showTemplateMenu = false
                                    onSelectTemplate(tpl)
                                }
                            )
                        }
                    }
                }
            }

            // Page indicator + prev/next + quick add page
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    IconButton(
                        onClick = onPreviousPage,
                        enabled = currentPageIndex > 0,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.NavigateBefore,
                            contentDescription = "Previous Page",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "${currentPageIndex + 1}/$pageCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = onNextPage,
                        enabled = currentPageIndex < pageCount - 1,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.NavigateNext,
                            contentDescription = "Next Page",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onAddPage, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "Add Page", modifier = Modifier.size(16.dp))
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.clickable(onClick = onResetZoom)
            ) {
                Text(
                    text = "${(zoom * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }
    }
}

@Composable
private fun ToolChip(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = icon,
        label = { Text(label) }
    )
}
