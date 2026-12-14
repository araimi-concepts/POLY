package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.PolyBrainSuggestion
import com.example.data.ai.PolyBrainUiState
import com.example.ui.theme.LocalPolyColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PolyBrainSheet(
    brainState: PolyBrainUiState,
    selectedTrackName: String,
    onDismiss: () -> Unit,
    onAskPattern: (String) -> Unit,
    onAskAdvice: (String) -> Unit,
    onApplySuggestion: (PolyBrainSuggestion) -> Unit
) {
    val polyColors = LocalPolyColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var promptText by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "Japanese jazz fusion Maj9 chords" to true,
        "Funky syncopated bassline" to true,
        "Omani & Arabic drum groove" to true,
        "Dreamy lo-fi synth melody" to true,
        "Transform pattern to Synthwave" to true,
        "Suggest mixing & EQ balance" to false,
        "Suggest song arrangement structure" to false
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = polyColors.lavender)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("POLY BRAIN", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Target Track: $selectedTrackName • Approval required before edits",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close POLY BRAIN")
                }
            }

            // Quick Musical Actions
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEach { (label, isPattern) ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            if (isPattern) onAskPattern(label) else onAskAdvice(label)
                        },
                        label = { Text(label) }
                    )
                }
            }

            // Custom Prompt Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = { Text("Ask for chords, bassline, theory, or mix tips...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("poly_brain_input")
                )
                Button(
                    onClick = {
                        if (promptText.isNotBlank()) {
                            onAskPattern(promptText)
                            promptText = ""
                        }
                    },
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to POLY BRAIN")
                }
            }

            // Output Area
            when (brainState) {
                is PolyBrainUiState.Idle -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tap any musical prompt above or describe what you want. Generated patterns appear here for preview before touching your track.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                is PolyBrainUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Composing musical idea...", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                is PolyBrainUiState.Streaming -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = brainState.partialText,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                is PolyBrainUiState.Ready -> {
                    val s = brainState.suggestion
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = polyColors.lavender.copy(alpha = 0.22f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(s.explanation, style = MaterialTheme.typography.bodyMedium)

                            if (s.suggestedNotes.isNotEmpty() || s.suggestedDrums.isNotEmpty()) {
                                Text(
                                    text = "Preview: ${s.suggestedNotes.size} melodic/chord notes • ${s.suggestedDrums.size} drum hits" +
                                        (s.suggestedBpm?.let { " • $it BPM" } ?: ""),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { onApplySuggestion(s) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Approve & Apply to $selectedTrackName")
                                }
                            }
                        }
                    }
                }

                is PolyBrainUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = polyColors.clipRed.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = brainState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }
}
