package com.kairos.base.ui.accounts

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kairos.base.KairosViewModel
import com.kairos.base.data.SeedData
import com.kairos.base.data.model.AccountStatus
import com.kairos.base.data.model.AccountType
import com.kairos.base.data.model.ExternalAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Layar Akun (spesifikasi poin 15) — multi-akun tanpa logout.
 *
 * Desain mengikuti referensi Bos (aplikasi "Istana Virtual"): daftar akun
 * dengan kartu per akun (avatar, nama, peran, status Login, tombol BUKA)
 * dan penanda akun yang sedang aktif, plus kolom "Cari akun...".
 *
 * BEDA PENTING dengan Istana Virtual: di sana hanya SATU akun yang aktif
 * — ganti akun berarti akun lain harus logout (repot). Di sini SEMUA akun
 * tetap tersambung sekaligus. "Aktif" hanya penanda akun mana yang sedang
 * dipakai untuk tipenya; ganti aktif (tombol BUKA) TIDAK PERNAH
 * mengeluarkan akun lain.
 *
 * Akun eksternal aplikasi hanya tiga jenis (Bos): Gmail, Muse, YouTube.
 * Facebook dan Instagram TIDAK dibutuhkan — tidak ada di sini.
 *
 * Tombol BUKA per jenis:
 * - Muse: jadikan aktif + buka chat DM dengan agen itu.
 * - Gmail / YouTube: jadikan aktif (yang dipakai layar terkait).
 */
@Composable
fun AccountsScreen(
    viewModel: KairosViewModel,
    onOpenChat: (roomId: String) -> Unit,
) {
    val accounts by viewModel.externalAccounts.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val activeGmail by viewModel.activeGmail.collectAsStateWithLifecycle()
    val activeMuse by viewModel.activeMuse.collectAsStateWithLifecycle()
    val activeYouTube by viewModel.activeYouTube.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showGmailDialog by remember { mutableStateOf(false) }
    var showYouTubeDialog by remember { mutableStateOf(false) }
    var showMuseDialog by remember { mutableStateOf(false) }
    var pendingDisconnect by remember { mutableStateOf<ExternalAccount?>(null) }

    // Ganti foto profil (spesifikasi poin 16): ketuk foto di kartu akun,
    // pilih foto baru dari galeri — foto tersimpan DI APLIKASI.
    var photoTarget by remember { mutableStateOf<ExternalAccount?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val target = photoTarget ?: return@rememberLauncherForActivityResult
        photoTarget = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val ext = when (mime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val opened = context.contentResolver.openInputStream(uri)
            if (opened == null) {
                withContext(Dispatchers.Main) {
                    statusMessage = "Foto tidak bisa dibuka."
                }
                return@launch
            }
            opened.use { input ->
                val ok = viewModel.setAccountPhoto(
                    target.id, "foto-${target.id}.$ext", mime, input
                )
                withContext(Dispatchers.Main) {
                    statusMessage = if (ok) {
                        "Foto ${target.label} diganti."
                    } else {
                        "Gagal mengganti foto."
                    }
                }
            }
        }
    }

    fun onPhotoClick(account: ExternalAccount) {
        photoTarget = account
        photoPicker.launch("image/*")
    }

    fun matchesQuery(account: ExternalAccount): Boolean {
        if (query.isBlank()) return true
        val q = query.trim().lowercase()
        return account.label.lowercase().contains(q) ||
            account.handle.lowercase().contains(q)
    }

    fun memberRole(memberId: String): String {
        return members.firstOrNull { it.id == memberId }?.role ?: "Agen"
    }

    fun memberColor(memberId: String): Color {
        val hex = members.firstOrNull { it.id == memberId }?.colorHex ?: 0xFF5E35B1
        return Color(hex)
    }

    fun onBuka(account: ExternalAccount) {
        viewModel.setActiveAccount(account.id)
        when (account.type) {
            AccountType.MUSE -> {
                viewModel.openDmFor(account.handle) { roomId -> onOpenChat(roomId) }
            }
            AccountType.GMAIL -> {
                statusMessage = "Gmail aktif: ${account.label}"
            }
            AccountType.YOUTUBE -> {
                statusMessage = "Channel aktif: ${account.label}"
            }
        }
    }

    LazyColumn(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Akun",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Semua akunmu, satu aplikasi.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Sekali sambung, tetap tersambung. Ganti akun tinggal ketuk BUKA — " +
                    "akun lain tidak ikut keluar, tidak ada logout.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Ketuk foto di kartu akun untuk mengganti foto profilnya.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Cari akun...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Banner akun yang sedang aktif (satu per jenis).
        item {
            ActiveNowCard(
                activeGmail = activeGmail,
                activeMuse = activeMuse,
                activeYouTube = activeYouTube,
            )
        }

        statusMessage?.let { message ->
            item {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // ---- Gmail ----
        item {
            SectionHeader(
                title = "Gmail (${accounts.count { it.type == AccountType.GMAIL }})",
                actionLabel = "Sambungkan Gmail",
                onAction = { showGmailDialog = true },
            )
        }
        val gmailAccounts = accounts.filter { it.type == AccountType.GMAIL && matchesQuery(it) }
        if (gmailAccounts.isEmpty()) {
            item {
                Text(
                    text = "Belum ada akun Gmail tersambung. Sambungkan akun channel, akun pribadi, dll. — berapa pun bisa.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(gmailAccounts, key = { it.id }) { account ->
            AccountCard(
                account = account,
                roleText = "Akun Gmail",
                avatarColor = avatarColorFor(account.label),
                viewModel = viewModel,
                onBuka = { onBuka(account) },
                onDisconnect = { pendingDisconnect = account },
                onPhotoClick = { onPhotoClick(account) },
                onRefresh = {
                    viewModel.refreshAccount(account.id) { ok ->
                        statusMessage = if (ok) {
                            "Sesi ${account.label} diperbarui."
                        } else {
                            "Sesi ${account.label} tidak bisa diperbarui — sambungkan ulang."
                        }
                    }
                },
            )
        }

        // ---- Akun Muse ----
        item {
            SectionHeader(
                title = "Akun Muse (${accounts.count { it.type == AccountType.MUSE }})",
                actionLabel = "Tautkan akun Muse",
                onAction = { showMuseDialog = true },
            )
        }
        val museAccounts = accounts.filter { it.type == AccountType.MUSE && matchesQuery(it) }
        items(museAccounts, key = { it.id }) { account ->
            AccountCard(
                account = account,
                roleText = memberRole(account.handle),
                avatarColor = memberColor(account.handle),
                viewModel = viewModel,
                onBuka = { onBuka(account) },
                onDisconnect = { pendingDisconnect = account },
                onPhotoClick = { onPhotoClick(account) },
                onRefresh = {},
            )
        }

        // ---- YouTube ----
        item {
            SectionHeader(
                title = "YouTube (${accounts.count { it.type == AccountType.YOUTUBE }})",
                actionLabel = "Sambungkan channel",
                onAction = { showYouTubeDialog = true },
            )
        }
        val youtubeAccounts = accounts.filter { it.type == AccountType.YOUTUBE && matchesQuery(it) }
        if (youtubeAccounts.isEmpty()) {
            item {
                Text(
                    text = "Belum ada channel tersambung. Sambungkan Kairos Titans, Rayo Nature, HollowSky, dan The Profit Engine — semuanya sekaligus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(youtubeAccounts, key = { it.id }) { account ->
            AccountCard(
                account = account,
                roleText = "Channel YouTube • ${account.handle}",
                avatarColor = avatarColorFor(account.label),
                viewModel = viewModel,
                onBuka = { onBuka(account) },
                onDisconnect = { pendingDisconnect = account },
                onPhotoClick = { onPhotoClick(account) },
                onRefresh = {
                    viewModel.refreshAccount(account.id) { ok ->
                        statusMessage = if (ok) {
                            "Sesi ${account.label} diperbarui."
                        } else {
                            "Sesi ${account.label} tidak bisa diperbarui — sambungkan ulang."
                        }
                    }
                },
            )
        }

        item {
            Text(
                text = "Catatan: Gmail & YouTube masih mode percobaan (OAuth stub) — " +
                    "butuh persetujuan Google (OAuth) supaya benar-benar jalan. " +
                    "Lihat README bagian 'Multi-akun tanpa logout'. Akun Muse " +
                    "tersambung lewat papan pesan aplikasi sendiri, tanpa login.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }

    if (showGmailDialog) {
        ConnectGmailDialog(
            onDismiss = { showGmailDialog = false },
            onConfirm = { email ->
                showGmailDialog = false
                viewModel.connectGmail(email) { result ->
                    statusMessage = result.fold(
                        onSuccess = { "Gmail tersambung: ${it.label}" },
                        onFailure = { it.message ?: "Gagal menyambungkan Gmail." },
                    )
                }
            },
        )
    }

    if (showYouTubeDialog) {
        val connectedNames = accounts
            .filter { it.type == AccountType.YOUTUBE }
            .map { it.label }.toSet()
        val available = SeedData.youtubeChannels.filter { (name, _) -> name !in connectedNames }
        ConnectYouTubeDialog(
            availableChannels = available,
            onDismiss = { showYouTubeDialog = false },
            onConfirm = { name, handle ->
                showYouTubeDialog = false
                viewModel.connectYouTube(name, handle) { result ->
                    statusMessage = result.fold(
                        onSuccess = { "Channel tersambung: ${it.label}" },
                        onFailure = { it.message ?: "Gagal menyambungkan channel." },
                    )
                }
            },
        )
    }

    if (showMuseDialog) {
        val linkedIds = accounts
            .filter { it.type == AccountType.MUSE }
            .map { it.handle }.toSet()
        val availableMembers = members.filter { it.id != "bos" && it.id !in linkedIds }
        LinkMuseDialog(
            availableMembers = availableMembers,
            onDismiss = { showMuseDialog = false },
            onConfirm = { memberId ->
                showMuseDialog = false
                viewModel.linkMuse(memberId)
                statusMessage = "Akun Muse ditautkan."
            },
        )
    }

    pendingDisconnect?.let { account ->
        AlertDialog(
            onDismissRequest = { pendingDisconnect = null },
            title = { Text("Putuskan akun?") },
            text = {
                Text(
                    "Akun \"${account.label}\" akan diputus dari aplikasi. " +
                        "Akun lain tetap tersambung — tidak ada yang ikut keluar."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.disconnectAccount(account.id)
                    statusMessage = "Akun ${account.label} diputus."
                    pendingDisconnect = null
                }) { Text("Putuskan") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDisconnect = null }) { Text("Batal") }
            },
        )
    }
}

private val TEAL = Color(0xFF00897B)
private val ORANGE = Color(0xFFEF6C00)

private val AVATAR_COLORS = listOf(
    0xFF1565C0, 0xFF00897B, 0xFFFB8C00, 0xFFD81B60, 0xFF5E35B1, 0xFF43A047,
)

private fun avatarColorFor(label: String): Color {
    val index = (label.hashCode() and Int.MAX_VALUE) % AVATAR_COLORS.size
    return Color(AVATAR_COLORS[index])
}

@Composable
private fun ActiveNowCard(
    activeGmail: ExternalAccount?,
    activeMuse: ExternalAccount?,
    activeYouTube: ExternalAccount?,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Sedang aktif sekarang",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Muse: ${activeMuse?.label ?: "—"}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Gmail: ${activeGmail?.label ?: "—"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "YouTube: ${activeYouTube?.label ?: "—"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

/**
 * Kartu satu akun — mengikuti referensi Istana Virtual: avatar, nama,
 * peran, status Login, tombol BUKA. Kartu akun aktif diberi bingkai
 * dan lencana "Aktif".
 */
@Composable
private fun AccountCard(
    account: ExternalAccount,
    roleText: String,
    avatarColor: Color,
    viewModel: KairosViewModel,
    onBuka: () -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onPhotoClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = if (account.isActive) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        colors = CardDefaults.cardColors(
            containerColor = if (account.isActive) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccountAvatar(
                account = account,
                avatarColor = avatarColor,
                viewModel = viewModel,
                onClick = onPhotoClick,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = account.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (account.isActive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "Aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
                Text(
                    text = roleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when (account.status) {
                    AccountStatus.CONNECTED -> Text(
                        text = "Login",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TEAL,
                        fontWeight = FontWeight.SemiBold,
                    )
                    AccountStatus.EXPIRED -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Kadaluwarsa",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ORANGE,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(onClick = onRefresh) { Text("Perbarui") }
                    }
                    AccountStatus.DISCONNECTED -> Text(
                        text = "Terputus",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDisconnect) {
                Icon(Icons.Filled.Delete, contentDescription = "Putuskan akun")
            }
            Button(
                onClick = onBuka,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) { Text("BUKA") }
        }
    }
}

/**
 * Avatar akun (spesifikasi poin 16): menampilkan foto profil kalau sudah
 * diganti, kalau belum pakai ikon + warna bawaan. Ketuk untuk mengganti
 * foto — lencana kamera menandai avatar bisa diketuk. Foto-foto di mockup
 * hanya contoh; foto asli dipilih Bos dari galeri.
 */
@Composable
private fun AccountAvatar(
    account: ExternalAccount,
    avatarColor: Color,
    viewModel: KairosViewModel,
    onClick: () -> Unit,
) {
    var bitmap by remember(account.photoKey) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(account.photoKey) {
        bitmap = if (account.photoKey.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                viewModel.accountPhotoFile(account.photoKey)?.let { file ->
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                }
            }
        }
    }
    val icon = when (account.type) {
        AccountType.GMAIL -> Icons.Filled.Mail
        AccountType.YOUTUBE -> Icons.Filled.PlayArrow
        AccountType.MUSE -> Icons.Filled.AccountCircle
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(avatarColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "Foto ${account.label}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(icon, contentDescription = null, tint = Color.White)
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.PhotoCamera,
                contentDescription = "Ganti foto",
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

@Composable
private fun ConnectGmailDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sambungkan Gmail") },
        text = {
            Column {
                Text(
                    text = "Masukkan alamat Gmail. Izin OAuth diminta sekali saja; " +
                        "sesi tersimpan dan diperbarui otomatis. (Mode percobaan: " +
                        "token masih stub — lihat README.)",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Alamat Gmail") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(email) },
                enabled = email.isNotBlank(),
            ) { Text("Sambungkan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
private fun ConnectYouTubeDialog(
    availableChannels: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sambungkan channel YouTube") },
        text = {
            Column {
                if (availableChannels.isEmpty()) {
                    Text("Semua channel Kairos sudah tersambung.")
                } else {
                    availableChannels.forEach { (name, handle) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    handle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onConfirm(name, handle) }) {
                                Text("Sambungkan")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
}

@Composable
private fun LinkMuseDialog(
    availableMembers: List<com.kairos.base.data.model.Member>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tautkan akun Muse") },
        text = {
            Column {
                Text(
                    "Akun Muse tersambung lewat papan pesan aplikasi sendiri — " +
                        "tanpa login, tanpa token.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (availableMembers.isEmpty()) {
                    Text("Semua agen sudah tertaut.")
                } else {
                    availableMembers.forEach { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    member.role,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onConfirm(member.id) }) {
                                Text("Tautkan")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
}
