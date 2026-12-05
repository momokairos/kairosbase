package com.kairos.base.ui.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File

/**
 * Buka berkas lampiran dengan aplikasi yang cocok di perangkat
 * (video -> pemutar video, gambar -> galeri, dokumen -> pembaca dokumen).
 * Berkas dibagikan lewat FileProvider — aplikasi lain hanya dapat membaca
 * file itu saja, bukan seluruh penyimpanan aplikasi.
 */
fun openFile(context: Context, file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(
        context,
        "com.kairos.base.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType.ifEmpty { "*/*" })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Buka berkas"))
}

/** Nama tampilan + tipe MIME dari Uri hasil pemilih berkas sistem. */
fun queryFileInfo(context: Context, uri: Uri): Pair<String, String> {
    var name = uri.lastPathSegment ?: "berkas"
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst() && nameIndex >= 0) {
            cursor.getString(nameIndex)?.takeIf { it.isNotBlank() }?.let { name = it }
        }
    }
    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
    return name to mime
}
