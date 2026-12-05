package com.kairos.base.ui.gaps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kairos.base.KairosViewModel
import com.kairos.base.data.model.GapSeverity

/**
 * Layar Kekurangan: daftar gap/shortcoming kerjaan + tandai selesai.
 * Dipakai Bos untuk melihat apa yang masih bolong di tim.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GapsScreen(viewModel: KairosViewModel) {
    val gaps by viewModel.gaps.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    val open = gaps.filter { !it.isResolved }
    val resolved = gaps.filter { it.isResolved }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah kekurangan")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Kekurangan (${open.size} terbuka)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Yang masih bolong di cara kerja tim — diperbaiki, bukan sekadar dicatat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(open, key = { it.id }) { gap ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = gap.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (gap.detail.isNotBlank()) {
                            Text(
                                text = gap.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            AssistChip(
                                onClick = {},
                                label = { Text("Tingkat: ${severityLabel(gap.severity)}") },
                            )
                            Button(onClick = { viewModel.resolveGap(gap.id) }) {
                                Text("Tandai beres")
                            }
                        }
                    }
                }
            }
            if (resolved.isNotEmpty()) {
                item {
                    Text(
                        text = "Sudah beres (${resolved.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(resolved, key = { it.id }) { gap ->
                    Text(
                        text = "✓ ${gap.title}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddGapDialog(
            onDismiss = { showAdd = false },
            onConfirm = { title, detail, severity ->
                viewModel.addGap(title, detail, severity)
                showAdd = false
            },
        )
    }
}

private fun severityLabel(severity: GapSeverity): String = when (severity) {
    GapSeverity.RENDAH -> "Rendah"
    GapSeverity.SEDANG -> "Sedang"
    GapSeverity.TINGGI -> "Tinggi"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddGapDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, detail: String, severity: GapSeverity) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(GapSeverity.SEDANG) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah kekurangan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Kekurangan apa?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("Keterangan") },
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = severityLabel(severity),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tingkat") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        GapSeverity.entries.forEach { level ->
                            DropdownMenuItem(
                                text = { Text(severityLabel(level)) },
                                onClick = {
                                    severity = level
                                    expanded = false
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, detail, severity) },
                enabled = title.isNotBlank(),
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}
