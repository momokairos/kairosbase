package com.kairos.base.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kairos.base.KairosViewModel
import com.kairos.base.data.model.DeletionSettings
import com.kairos.base.data.repository.AttachmentRef
import com.kairos.base.data.storage.FileStorage
import com.kairos.base.ui.util.ConfirmDeleteDialog

/**
 * Layar Pengaturan Penghapus (spesifikasi poin 13):
 * - Hapus manual / hapus otomatis setelah klip selesai.
 * - Jangka simpan berkas yang sudah selesai (7 / 14 / 30 / 90 hari).
 * - Konfirmasi sebelum menghapus.
 * - Daftar semua berkas dengan statusnya (Dipakai / Selesai / Dihapus)
 *   + tombol hapus. Berkas yang masih dipakai TIDAK bisa dihapus.
 */
@Composable
fun CleanupSettingsScreen(viewModel: KairosViewModel) {
    val settings by viewModel.deletionSettings.collectAsStateWithLifecycle()
    val attachments by viewModel.allAttachments.collectAsStateWithLifecycle()
    var cleanupResult by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<AttachmentRef?>(null) }

    val alive = attachments.filter { !it.deleted }
    val totalBytes = alive.sumOf { it.sizeBytes }

    fun save(update: (DeletionSettings) -> DeletionSettings) {
        viewModel.updateDeletionSettings(update(settings))
    }

    LazyColumn(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Pengaturan Penghapus",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Berkas yang sudah selesai dipakai boleh dihapus supaya " +
                    "penyimpanan tidak penuh. Berkas yang masih dipakai tidak bisa dihapus.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Hapus otomatis setelah selesai",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = settings.autoDelete,
                            onCheckedChange = { checked -> save { it.copy(autoDelete = checked) } },
                        )
                    }
                    Text(
                        text = if (settings.autoDelete) {
                            "Aktif: berkas yang sudah selesai akan dihapus otomatis " +
                                "setelah ${settings.retentionDays} hari."
                        } else {
                            "Mati: berkas hanya dihapus manual dari layar ini / " +
                                "dari chat dan tugas."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Jangka simpan berkas selesai",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        DeletionSettings.RETENTION_OPTIONS.forEach { days ->
                            FilterChip(
                                selected = settings.retentionDays == days,
                                onClick = { save { it.copy(retentionDays = days) } },
                                label = { Text("$days hari") },
                            )
                        }
                    }
                    Text(
                        text = "Berlaku untuk hapus otomatis. Hitungannya sejak berkas " +
                            "ditandai selesai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Minta konfirmasi sebelum menghapus",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = settings.confirmBeforeDelete,
                            onCheckedChange = { checked -> save { it.copy(confirmBeforeDelete = checked) } },
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.runAutoCleanup { deleted ->
                                cleanupResult = if (deleted > 0) {
                                    "$deleted berkas dihapus."
                                } else {
                                    "Tidak ada berkas yang perlu dihapus sekarang."
                                }
                            }
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text("Bersihkan sekarang")
                    }
                    cleanupResult?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Penyimpanan: ${FileStorage.displaySize(totalBytes)} " +
                    "(${alive.size} berkas)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        items(attachments, key = { (it.messageId ?: it.taskId ?: it.key) + it.source }) { ref ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = ref.name.ifEmpty { "(tanpa nama)" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${ref.source} • ${FileStorage.displaySize(ref.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text(
                            text = when {
                                ref.deleted -> "Dihapus"
                                ref.done -> "Selesai"
                                else -> "Dipakai"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                ref.deleted -> MaterialTheme.colorScheme.onSurfaceVariant
                                ref.done -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        if (!ref.deleted && !ref.done) {
                            TextButton(onClick = {
                                ref.messageId?.let { viewModel.setMessageAttachmentDone(it, true) }
                                ref.taskId?.let { viewModel.setTaskAttachmentDone(it, true) }
                            }) {
                                Text("Tandai selesai")
                            }
                            Text(
                                text = "Masih dipakai — tidak bisa dihapus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!ref.deleted && ref.done) {
                            TextButton(onClick = {
                                if (settings.confirmBeforeDelete) {
                                    pendingDelete = ref
                                } else {
                                    viewModel.deleteAttachment(ref)
                                }
                            }) {
                                Text("Hapus")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { ref ->
        ConfirmDeleteDialog(
            fileName = ref.name,
            onConfirm = {
                viewModel.deleteAttachment(ref)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
