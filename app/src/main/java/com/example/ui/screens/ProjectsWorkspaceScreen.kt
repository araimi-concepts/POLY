package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ExportProgressState
import com.example.model.PolyProject
import com.example.ui.theme.LocalPolyColors

@Composable
fun ProjectsWorkspaceScreen(
    currentProject: PolyProject,
    savedProjects: List<PolyProject>,
    exportState: ExportProgressState,
    exportSampleRate: Int,
    darkTheme: Boolean,
    reducedMotion: Boolean,
    onCreateProject: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onRenameCurrent: (String) -> Unit,
    onDuplicateProject: (PolyProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onExportWav: (android.net.Uri, String?) -> Unit,
    onExportMidi: (android.net.Uri) -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    onSetSampleRate: (Int) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleReducedMotion: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    val polyColors = LocalPolyColors.current
    var showNewDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(currentProject.id) { mutableStateOf(currentProject.name) }
    var pendingStemTrackId by remember { mutableStateOf<String?>(null) }

    val wavExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav"),
        onResult = { uri -> uri?.let { onExportWav(it, pendingStemTrackId) } }
    )
    val midiExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/midi"),
        onResult = { uri -> uri?.let { onExportMidi(it) } }
    )
    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let { onExportBackup(it) } }
    )
    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { onImportBackup(it) } }
    )

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Hero Banner Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.img_tokyo_after_hours_1796997591890),
                        contentDescription = "After Hours in Tokyo studio art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    )
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ACTIVE SESSION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = renameDraft,
                                onValueChange = { renameDraft = it },
                                label = { Text("Project Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = { onRenameCurrent(renameDraft) }) {
                                Text("Save")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showNewDialog = true },
                                modifier = Modifier.testTag("new_project_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Project")
                            }
                            OutlinedButton(onClick = { backupImportLauncher.launch(arrayOf("application/json")) }) {
                                Icon(Icons.Default.UploadFile, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Import Backup")
                            }
                        }
                    }
                }
            }
        }

        // Audio & MIDI Export Center
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("EXPORT & STEMS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(44100 to "44.1kHz", 48000 to "48kHz").forEach { (sr, lbl) ->
                                FilterChip(
                                    selected = exportSampleRate == sr,
                                    onClick = { onSetSampleRate(sr) },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }

                    if (exportState.isExporting) {
                        LinearProgressIndicator(
                            progress = { exportState.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(exportState.statusText, style = MaterialTheme.typography.labelMedium)
                    } else if (exportState.completedMessage != null) {
                        Text(
                            exportState.completedMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = polyColors.meterGreen
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                pendingStemTrackId = null
                                wavExportLauncher.launch("${currentProject.name.lowercase().replace(" ", "_")}.wav")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_wav_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export WAV")
                        }
                        OutlinedButton(
                            onClick = { midiExportLauncher.launch("${currentProject.name.lowercase().replace(" ", "_")}.mid") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_midi_button")
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export MIDI")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val firstTrack = currentProject.tracks.firstOrNull()
                                if (firstTrack != null) {
                                    pendingStemTrackId = firstTrack.id
                                    wavExportLauncher.launch("${firstTrack.name.lowercase().replace(" ", "_")}_stem.wav")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Export Track Stem")
                        }
                        OutlinedButton(
                            onClick = { backupExportLauncher.launch("${currentProject.name.lowercase().replace(" ", "_")}.poly.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Backup JSON")
                        }
                    }
                }
            }
        }

        // Saved Projects List
        item {
            Text("LOCAL PROJECTS (${savedProjects.size})", style = MaterialTheme.typography.labelLarge)
        }

        items(savedProjects, key = { it.id }) { proj ->
            val isCurrent = proj.id == currentProject.id
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isCurrent) polyColors.matcha.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(proj.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${proj.bpm} BPM • ${proj.timeSignature.label} • ${proj.tracks.size} Tracks",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row {
                        if (!isCurrent) {
                            IconButton(onClick = { onOpenProject(proj.id) }) {
                                Icon(Icons.Default.FolderOpen, contentDescription = "Open ${proj.name}")
                            }
                        }
                        IconButton(onClick = { onDuplicateProject(proj) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate ${proj.name}")
                        }
                        if (savedProjects.size > 1 && !isCurrent) {
                            IconButton(onClick = { onDeleteProject(proj.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete ${proj.name}", tint = polyColors.clipRed)
                            }
                        }
                    }
                }
            }
        }

        // Studio Accessibility & Theme Settings
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("STUDIO PREFERENCES", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Charcoal Theme", style = MaterialTheme.typography.titleMedium)
                            Text("Preserves pastel instrument colors in low light", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = darkTheme, onCheckedChange = { onToggleTheme() })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduced Motion", style = MaterialTheme.typography.titleMedium)
                            Text("Minimizes pulsing animations & ambient particles", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = reducedMotion, onCheckedChange = { onToggleReducedMotion() })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Studio Walkthrough", style = MaterialTheme.typography.titleMedium)
                            Text("Replay the interactive quick-start guide", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onOpenTutorial) {
                            Text("Replay Tour")
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("Create New Project") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Session Title") },
                    placeholder = { Text("MIDNIGHT GROOVE") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = { onCreateProject(name); showNewDialog = false }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) { Text("Cancel") }
            }
        )
    }
}
