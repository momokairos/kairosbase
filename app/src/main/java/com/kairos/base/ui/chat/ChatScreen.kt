package com.kairos.base.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kairos.base.KairosViewModel
import com.kairos.base.data.storage.FileStorage
import com.kairos.base.ui.util.ConfirmDeleteDialog
import com.kairos.base.ui.util.openFile
import com.kairos.base.ui.util.queryFileInfo
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Layar chat satu ruang (grup tim / DM anggota).
 * Bos menulis sebagai dirinya sendiri; balasan agen masuk ke ruang yang sama.
 *
 * Lampiran: tombol "Lampiran" membuka pemilih berkas sistem. Berkas apa pun
 * — termasuk video — disimpan DI APLIKASI (LocalFileStorage; nanti Firebase
 * Storage), bukan link Drive. Ketuk lampiran untuk membukanya.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: KairosViewModel,
    roomId: String,
    onBack: () -> Unit,
) {
    val room = viewModel.roomById(roomId)
    val messages by viewModel.messages(roomId).collectAsStateWithLifecycle()
    val settings by viewModel.deletionSettings.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<com.kairos.base.data.model.ChatMessage?>(null) }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val (name, mime) = queryFileInfo(context, uri)
            context.contentResolver.openInputStream(uri)?.use { input ->
                viewModel.sendAttachment(roomId, name, mime, input)
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(room?.let { viewModel.roomTitle(it) } ?: "Chat") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { pickFile.launch("*/*") }) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Text("Lampiran")
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Tulis pesan...") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                IconButton(
                    onClick = {
                        viewModel.sendMessage(roomId, draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim")
                }
            }
        }
    ) { innerPadding ->
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text("Belum ada pesan. Tulis pesan pertama di bawah.")
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(messages, key = { it.id }) { message ->
                    val sender = viewModel.memberById(message.senderId)
                    val isMe = message.senderId == "bos"
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
                    ) {
                        if (!isMe) {
                            Text(
                                text = sender?.name ?: "Agen",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 12.dp, topEnd = 12.dp,
                                            bottomStart = if (isMe) 12.dp else 2.dp,
                                            bottomEnd = if (isMe) 2.dp else 12.dp,
                                        )
                                    )
                                    .background(
                                        if (isMe) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(message.text)
                            }
                        }
                        if (message.attachmentDeleted) {
                            Text(
                                text = "Berkas sudah dihapus: ${message.attachmentName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (message.attachmentKey.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = message.attachmentName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = FileStorage.displaySize(message.attachmentSize),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(onClick = {
                                        scope.launch {
                                            viewModel.attachmentFile(message.attachmentKey)?.let { file ->
                                                openFile(context, file, message.attachmentMime)
                                            }
                                        }
                                    }) {
                                        Text("Buka")
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = if (message.attachmentDone) "Selesai" else "Dipakai",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (message.attachmentDone)
                                            MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!message.attachmentDone) {
                                        TextButton(onClick = {
                                            viewModel.setMessageAttachmentDone(message.id, true)
                                        }) {
                                            Text("Tandai selesai")
                                        }
                                    } else {
                                        TextButton(onClick = {
                                            if (settings.confirmBeforeDelete) {
                                                pendingDelete = message
                                            } else {
                                                viewModel.deleteMessageAttachment(message)
                                            }
                                        }) {
                                            Text("Hapus")
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = SimpleDateFormat("HH:mm", Locale("id", "ID"))
                                .format(Date(message.timestampMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { message ->
        ConfirmDeleteDialog(
            fileName = message.attachmentName,
            onConfirm = {
                viewModel.deleteMessageAttachment(message)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}
