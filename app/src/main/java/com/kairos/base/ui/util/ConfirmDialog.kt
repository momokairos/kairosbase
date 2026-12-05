package com.kairos.base.ui.util

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Dialog konfirmasi sebelum menghapus berkas dari penyimpanan aplikasi. */
@Composable
fun ConfirmDeleteDialog(
    fileName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hapus berkas?") },
        text = {
            Text(
                "Berkas \"$fileName\" akan dihapus dari penyimpanan aplikasi " +
                    "dan tidak bisa dikembalikan."
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Hapus") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}
