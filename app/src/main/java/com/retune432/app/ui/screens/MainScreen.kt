package com.retune432.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.retune432.app.service.ConversionService
import com.retune432.app.service.ConversionState
import com.retune432.app.ui.components.ConversionLogItem
import com.retune432.app.ui.components.FileChip
import com.retune432.app.util.AudioConverter
import com.retune432.app.util.ConversionResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val conversionState by ConversionService.state.collectAsState()
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedNames by remember { mutableStateOf<List<String>>(emptyList()) }

    // File picker launcher
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            // Take persistable read permission
            uris.forEach { uri ->
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val names = uris.mapNotNull { AudioConverter.getFileName(context, it) }
            val supported = uris.zip(names).filter { AudioConverter.isSupported(it.second) }
            if (supported.isEmpty()) {
                Toast.makeText(context, "No supported audio files selected", Toast.LENGTH_SHORT).show()
            } else {
                selectedUris = supported.map { it.first }
                selectedNames = supported.map { it.second }
            }
        }
    }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            filePickerLauncher.launch(arrayOf("audio/*"))
        } else {
            Toast.makeText(context, "Permission required to access audio files", Toast.LENGTH_SHORT).show()
        }
    }

    fun openFilePicker() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            filePickerLauncher.launch(arrayOf("audio/*"))
        } else {
            permissionLauncher.launch(permission)
        }
    }

    // Request notification permission on API 33+
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Retune432", fontWeight = FontWeight.Bold)
                        Text(
                            "A440 → A432 pitch converter",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // File selection card
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Audio Files",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "mp3 flac wav ogg aac m4a",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (selectedNames.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            selectedNames.forEachIndexed { index, name ->
                                FileChip(
                                    name = name,
                                    onRemove = {
                                        selectedUris = selectedUris.toMutableList().apply { removeAt(index) }
                                        selectedNames = selectedNames.toMutableList().apply { removeAt(index) }
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { openFilePicker() },
                            enabled = !conversionState.isRunning
                        ) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Select Files")
                        }

                        if (selectedUris.isNotEmpty()) {
                            Button(
                                onClick = {
                                    ConversionService.start(context, selectedUris)
                                    selectedUris = emptyList()
                                    selectedNames = emptyList()
                                },
                                enabled = !conversionState.isRunning
                            ) {
                                Icon(Icons.Default.Transform, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Convert ${selectedUris.size} file${if (selectedUris.size > 1) "s" else ""}")
                            }
                        }
                    }
                }
            }

            // Progress section
            if (conversionState.isRunning) {
                ProgressSection(conversionState)
            }

            // Results log
            if (conversionState.results.isNotEmpty()) {
                ResultsSection(conversionState)
            }
        }
    }
}

@Composable
private fun ProgressSection(state: ConversionState) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Converting...", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${state.completedFiles}/${state.totalFiles}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                state.currentFile,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val context = LocalContext.current
            OutlinedButton(
                onClick = { ConversionService.cancel(context) },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun ResultsSection(state: ConversionState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Results", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.successCount > 0) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text("${state.successCount} converted") },
                        icon = { Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) }
                    )
                }
                if (state.skippedCount > 0) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text("${state.skippedCount} skipped") }
                    )
                }
                if (state.failedCount > 0) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text("${state.failedCount} failed") },
                        icon = { Icon(Icons.Default.Error, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }

        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(state.results) { result ->
                ConversionLogItem(result)
            }
        }
    }
}
