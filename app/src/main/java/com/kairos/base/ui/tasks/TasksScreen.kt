package com.kairos.base.ui.tasks

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kairos.base.KairosViewModel
import com.kairos.base.data.model.TaskStatus
import com.kairos.base.data.storage.StoredFile
import com.kairos.base.ui.util.ConfirmDeleteDialog
import com.kairos.base.ui.util.openFile
import com.kairos.base.ui.util.queryFileInfo
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Layar Tugas: daftar tugas + filter status + tombol "Beri tugas".
 * Tombol Beri tugas HANYA terlihat untuk moderator (Bos).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(viewModel: KairosViewModel) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf<TaskStatus?>(null) }
    var showAssign by remember { mutableStateOf(false) }
    val settings by viewModel.deletionSettings.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<com.kairos.base.data.model.TaskItem?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val shown = filter?.let { status -> tasks.filter { it.status == status } } ?: tasks

    Scaffold(
        floatingActionButton = {
            if (viewModel.isModerator) {
                FloatingActionButton(onClick = { showAssign = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Beri tugas")
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp)) {
            Text(
                text = "Tugas",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                FilterChip(
                    selected = filter == null,
                    onClick = { filter = null },
                    label = { Text("Semua (${tasks.size})") },
                )
                TaskStatus.entries.forEach { status ->
                    FilterChip(
                        selected = filter == status,
                        onClick = { filter = status },
                        label = {
                            Text("${statusLabel(status)} (${tasks.count { it.status == status }})")
                        },
                    )
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(shown, key = { it.id }) { task ->
                    val assignee = members.firstOrNull { it.id == task.assigneeId }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (task.description.isNotBlank()) {
                                Text(
                                    text = task.description,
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
                                    label = { Text("Penanggung jawab: ${assignee?.name ?: "?"}") },
                                )
                                AssistChip(
                                    onClick = {},
                                    label = { Text(statusLabel(task.status)) },
                                )
                            }
                            task.deadlineMillis?.let { deadline ->
                                Text(
                                    text = "Deadline: " + SimpleDateFormat(
                                        "d MMM yyyy HH:mm", Locale("id", "ID")
                                    ).format(Date(deadline)),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            if (task.attachmentDeleted) {
                                Text(
                                    text = "Berkas sudah dihapus: ${task.attachmentName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            } else if (task.attachmentKey.isNotBlank()) {
                                Column(modifier = Modifier.padding(top = 4.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Filled.AttachFile, contentDescription = null)
                                        Text(
                                            text = task.attachmentName,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = {
                                            scope.launch {
                                                viewModel.attachmentFile(task.attachmentKey)?.let { file ->
                                                    openFile(context, file, task.attachmentMime)
                                                }
                                            }
                                        }) {
                                            Text("Buka")
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = if (task.attachmentDone) "Berkas: Selesai" else "Berkas: Dipakai",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (task.attachmentDone)
                                                MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (!task.attachmentDone) {
                                            TextButton(onClick = {
                                                viewModel.setTaskAttachmentDone(task.id, true)
                                            }) {
                                                Text("Tandai selesai")
                                            }
                                        } else {
                                            TextButton(onClick = {
                                                if (settings.confirmBeforeDelete) {
                                                    pendingDelete = task
                                                } else {
                                                    viewModel.deleteTaskAttachment(task)
                                                }
                                            }) {
                                                Text("Hapus")
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 8.dp),
                            ) {
                                if (task.status != TaskStatus.DIKERJAKAN) {
                                    Button(onClick = {
                                        viewModel.setTaskStatus(task.id, TaskStatus.DIKERJAKAN)
                                    }) { Text("Kerjakan") }
                                }
                                if (task.status != TaskStatus.SELESAI) {
                                    Button(onClick = {
                                        viewModel.setTaskStatus(task.id, TaskStatus.SELESAI)
                                    }) { Text("Selesai") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAssign) {
        AssignTaskDialog(
            viewModel = viewModel,
            onDismiss = { showAssign = false },
            onConfirm = { title, description, assigneeId, deadlineText, attached ->
                val deadline = parseDeadline(deadlineText)
                viewModel.assignTask(
                    title, description, assigneeId, deadline,
                    attachmentKey = attached?.key ?: "",
                    attachmentName = attached?.name ?: "",
                    attachmentMime = attached?.mimeType ?: "",
                    attachmentSize = attached?.sizeBytes ?: 0,
                )
                showAssign = false
            },
        )
    }

    pendingDelete?.let { task ->
        ConfirmDeleteDialog(
            fileName = task.attachmentName,
            onConfirm = {
                viewModel.deleteTaskAttachment(task)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

private fun statusLabel(status: TaskStatus): String = when (status) {
    TaskStatus.BARU -> "Baru"
    TaskStatus.DIKERJAKAN -> "Dikerjakan"
    TaskStatus.SELESAI -> "Selesai"
}

/** Deadline ditulis bebas, mis. "2026-12-06 20:20" atau "besok 20:20" (TODO: parser tanggal). */
private fun parseDeadline(text: String): Long? {
    val clean = text.trim()
    if (clean.isEmpty()) return null
    return try {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale("id", "ID")).parse(clean)?.time
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignTaskDialog(
    viewModel: KairosViewModel,
    onDismiss: () -> Unit,
    onConfirm: (title: String, description: String, assigneeId: String, deadlineText: String, attached: StoredFile?) -> Unit,
) {
    val members by viewModel.members.collectAsStateWithLifecycle()
    val assignable = members.filter { !it.isModerator }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var assigneeId by remember { mutableStateOf(assignable.firstOrNull()?.id ?: "") }
    var deadlineText by remember { mutableStateOf("") }
    var attached by remember { mutableStateOf<StoredFile?>(null) }
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Berkas dipilih lalu LANGSUNG disimpan di aplikasi (bukan link Drive).
    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val (name, mime) = queryFileInfo(context, uri)
            context.contentResolver.openInputStream(uri)?.use { input ->
                attached = viewModel.storeAttachment(name, mime, input)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Beri tugas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul tugas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Perintah / keterangan") },
                    modifier = Modifier.fillMaxWidth(),
                )
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = members.firstOrNull { it.id == assigneeId }?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Penanggung jawab") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        assignable.forEach { member ->
                            DropdownMenuItem(
                                text = { Text("${member.name} — ${member.role}") },
                                onClick = {
                                    assigneeId = member.id
                                    expanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = deadlineText,
                    onValueChange = { deadlineText = it },
                    label = { Text("Deadline (yyyy-MM-dd HH:mm, boleh kosong)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { pickFile.launch("*/*") }) {
                        Icon(Icons.Filled.AttachFile, contentDescription = null)
                        Text("Lampirkan berkas")
                    }
                    attached?.let { file ->
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(
                    text = "Berkas disimpan di aplikasi, bukan link Drive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, description, assigneeId, deadlineText, attached) },
                enabled = title.isNotBlank() && assigneeId.isNotBlank(),
            ) { Text("Kirim tugas") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}
