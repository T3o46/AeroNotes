package com.aeronotes.app.ui.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aeronotes.app.data.db.CourseFolderEntity
import com.aeronotes.app.data.db.NotebookWithCount
import com.aeronotes.app.data.model.PaperTemplate
import com.aeronotes.app.ui.settings.launchApkInstall
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CoverPalette = listOf(
    0xFF2563EBL,
    0xFF06B6D4L,
    0xFF10B981L,
    0xFF8B5CF6L,
    0xFFF59E0BL,
    0xFFEF4444L,
    0xFF0F172AL
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenNotebook: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showNewNotebookDialog by remember { mutableStateOf(false) }
    var showNewCourseDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var renamingNotebook by remember { mutableStateOf<NotebookWithCount?>(null) }
    var movingNotebook by remember { mutableStateOf<NotebookWithCount?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = queryDisplayName(context, uri) ?: "Problem Sheet"
            viewModel.importPdf(uri, fileName, state.selectedFolderId, onOpenNotebook)
        }
    }

    Scaffold { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val isTabletWide = maxWidth >= 680.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isTabletWide) {
                    CourseSidebar(
                        folders = state.folders,
                        selectedFolderId = state.selectedFolderId,
                        hasApiKey = state.hasApiKey,
                        onSelectFolder = viewModel::selectFolder,
                        onNewCourse = { showNewCourseDialog = true },
                        onDeleteFolder = viewModel::deleteFolder,
                        onOpenSettings = onOpenSettings
                    )
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    // Header Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val title = state.folders.firstOrNull { it.id == state.selectedFolderId }?.name
                                ?: "All Notebooks"
                            Text(
                                text = title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${state.notebooks.size} notebook(s) • Circle any problem with AI Lasso",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!isTabletWide) {
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings")
                            }
                        }

                        FilledTonalButton(
                            onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                            enabled = !state.isImportingPdf
                        ) {
                            if (state.isImportingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("Import PDF")
                        }

                        Button(onClick = { showNewNotebookDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Note")
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    state.availableUpdate?.let { release ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "AeroNotes ${release.tagName} is available on GitHub.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::dismissUpdateBanner) {
                                    Text("Dismiss")
                                }
                                Button(onClick = { showUpdateDialog = true }) {
                                    Text("Update")
                                }
                            }
                        }
                    }

                    if (!state.hasApiKey) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clickable(onClick = onOpenSettings)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Add your free Gemini API key in Settings to enable Circle-to-AI math & matrix solving.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenSettings) {
                                    Text("Setup")
                                }
                            }
                        }
                    }

                    if (!isTabletWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = state.selectedFolderId == null,
                                onClick = { viewModel.selectFolder(null) },
                                label = { Text("All") }
                            )
                            state.folders.forEach { folder ->
                                FilterChip(
                                    selected = state.selectedFolderId == folder.id,
                                    onClick = { viewModel.selectFolder(folder.id) },
                                    label = { Text(folder.name) }
                                )
                            }
                            AssistChip(
                                onClick = { showNewCourseDialog = true },
                                label = { Text("+ Course") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::updateSearch,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search notebooks (e.g., Matrix, Orbital, Navier-Stokes)...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(Modifier.height(16.dp))

                    if (state.notebooks.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Default.Book,
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp),
                                    tint = MaterialTheme.colorScheme.outline
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "No notebooks here yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Tap 'New Note' or 'Import PDF' to start studying.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 230.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(state.notebooks, key = { it.id }) { nb ->
                                NotebookCard(
                                    notebook = nb,
                                    folderName = state.folders.firstOrNull { it.id == nb.folderId }?.name,
                                    onClick = { onOpenNotebook(nb.id) },
                                    onRename = { renamingNotebook = nb },
                                    onMove = { movingNotebook = nb },
                                    onDelete = { viewModel.deleteNotebook(nb.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewNotebookDialog) {
        NewNotebookDialog(
            folders = state.folders,
            initialFolderId = state.selectedFolderId,
            onDismiss = { showNewNotebookDialog = false },
            onCreate = { title, folderId, template, colorHex ->
                showNewNotebookDialog = false
                viewModel.createNotebook(title, folderId, template, colorHex, onOpenNotebook)
            }
        )
    }

    if (showNewCourseDialog) {
        NewCourseDialog(
            onDismiss = { showNewCourseDialog = false },
            onCreate = { name, colorHex ->
                showNewCourseDialog = false
                viewModel.createFolder(name, colorHex)
            }
        )
    }

    renamingNotebook?.let { nb ->
        var text by remember(nb.id) { mutableStateOf(nb.title) }
        AlertDialog(
            onDismissRequest = { renamingNotebook = null },
            title = { Text("Rename Notebook") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Notebook title") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameNotebook(nb.id, text)
                    renamingNotebook = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingNotebook = null }) { Text("Cancel") }
            }
        )
    }

    movingNotebook?.let { nb ->
        AlertDialog(
            onDismissRequest = { movingNotebook = null },
            title = { Text("Move to Course") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        viewModel.moveNotebook(nb.id, null)
                        movingNotebook = null
                    }) { Text("Uncategorized") }
                    state.folders.forEach { folder ->
                        TextButton(onClick = {
                            viewModel.moveNotebook(nb.id, folder.id)
                            movingNotebook = null
                        }) { Text(folder.name) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingNotebook = null }) { Text("Close") }
            }
        )
    }

    state.errorMessage?.let { err ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("Import Error") },
            text = { Text(err) },
            confirmButton = {
                Button(onClick = viewModel::clearError) { Text("OK") }
            }
        )
    }

    if (showUpdateDialog && state.availableUpdate != null) {
        val release = state.availableUpdate!!
        AlertDialog(
            onDismissRequest = { if (!state.isDownloadingUpdate) showUpdateDialog = false },
            title = { Text("Update to ${release.tagName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (release.releaseNotes.isNotBlank()) {
                        Text(release.releaseNotes, style = MaterialTheme.typography.bodySmall)
                    }
                    if (state.isDownloadingUpdate) {
                        Text("Downloading ${release.apkFileName}...", style = MaterialTheme.typography.labelMedium)
                        val prog = state.updateDownloadProgress
                        if (prog != null) {
                            LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                    state.updateError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !state.isDownloadingUpdate,
                    onClick = {
                        viewModel.downloadAvailableUpdate { apkFile ->
                            launchApkInstall(context, viewModel.appUpdater, apkFile)
                        }
                    }
                ) {
                    Text(if (state.readyApkFile != null) "Install APK" else "Download & Install")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.isDownloadingUpdate,
                    onClick = { showUpdateDialog = false }
                ) { Text("Later") }
            }
        )
    }
}

@Composable
private fun CourseSidebar(
    folders: List<CourseFolderEntity>,
    selectedFolderId: String?,
    hasApiKey: Boolean,
    onSelectFolder: (String?) -> Unit,
    onNewCourse: () -> Unit,
    onDeleteFolder: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(260.dp)
            .fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF06B6D4),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "AeroNotes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Aerospace Study AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            NavigationDrawerItem(
                label = { Text("All Notebooks") },
                selected = selectedFolderId == null,
                onClick = { onSelectFolder(null) },
                icon = { Icon(Icons.Default.Book, contentDescription = null) }
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "COURSES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onNewCourse, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New Course", modifier = Modifier.size(18.dp))
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(folders, key = { it.id }) { folder ->
                    NavigationDrawerItem(
                        label = {
                            Text(
                                folder.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = selectedFolderId == folder.id,
                        onClick = { onSelectFolder(folder.id) },
                        icon = {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                tint = Color(folder.colorHex)
                            )
                        },
                        badge = {
                            if (selectedFolderId == folder.id) {
                                IconButton(
                                    onClick = { onDeleteFolder(folder.id) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete Course",
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            NavigationDrawerItem(
                label = { Text(if (hasApiKey) "AI & Pen Settings" else "Setup Gemini API Key") },
                selected = false,
                onClick = onOpenSettings,
                icon = { Icon(Icons.Default.Settings, contentDescription = null) }
            )
        }
    }
}

@Composable
private fun NotebookCard(
    notebook: NotebookWithCount,
    folderName: String?,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val dateStr = remember(notebook.updatedAt) {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(notebook.updatedAt))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(Color(notebook.coverColorHex))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (notebook.pdfFilePath != null) Icons.Default.PictureAsPdf else Icons.Default.Description,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (notebook.pdfFilePath != null) "PDF" else PaperTemplate.fromName(notebook.defaultTemplate).displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.White)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                onClick = { menuOpen = false; onRename() }
                            )
                            DropdownMenuItem(
                                text = { Text("Move to Course") },
                                leadingIcon = { Icon(Icons.Default.DriveFileMove, null) },
                                onClick = { menuOpen = false; onMove() }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete") },
                                leadingIcon = { Icon(Icons.Default.Delete, null) },
                                onClick = { menuOpen = false; onDelete() }
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = notebook.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = folderName ?: "General",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${notebook.pageCount}p • $dateStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun NewNotebookDialog(
    folders: List<CourseFolderEntity>,
    initialFolderId: String?,
    onDismiss: () -> Unit,
    onCreate: (String, String?, PaperTemplate, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf(initialFolderId) }
    var selectedTemplate by remember { mutableStateOf(PaperTemplate.ENGINEERING_GRAPH) }
    var selectedColor by remember { mutableStateOf(CoverPalette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Study Notebook") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g., Week 4 Orbital Transfer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Paper Template", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaperTemplate.entries.forEach { tpl ->
                        FilterChip(
                            selected = selectedTemplate == tpl,
                            onClick = { selectedTemplate = tpl },
                            label = { Text(tpl.displayName) }
                        )
                    }
                }

                if (folders.isNotEmpty()) {
                    Text("Course Folder", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedFolder == null,
                            onClick = { selectedFolder = null },
                            label = { Text("None") }
                        )
                        folders.forEach { f ->
                            FilterChip(
                                selected = selectedFolder == f.id,
                                onClick = { selectedFolder = f.id },
                                label = { Text(f.name) }
                            )
                        }
                    }
                }

                Text("Cover Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CoverPalette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedColor == hex) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(title, selectedFolder, selectedTemplate, selectedColor) }) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NewCourseDialog(
    onDismiss: () -> Unit,
    onCreate: (String, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf(CoverPalette.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Course Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Course name (e.g., Astrodynamics)") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CoverPalette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (colorHex == hex) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(name, colorHex) }) { Text("Add Course") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx != -1 && c.moveToFirst()) c.getString(idx) else null
        }
    }.getOrNull()
}
