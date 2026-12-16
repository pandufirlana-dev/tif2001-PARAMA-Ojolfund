package com.ojolfund.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ojolfund.app.data.ReceiptError
import com.ojolfund.app.data.repository.ReceiptFile
import com.ojolfund.app.data.validateReceipt
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PREVIEW_MAX_PX = 720

/**
 * Pemilih foto struk lewat Photo Picker sistem (tanpa izin penyimpanan). Foto divalidasi tipe dan ukurannya
 * sebelum diterima. [uri] disimpan sementara di layar form; fotonya diunggah ke cloud storage saat transaksi
 * disimpan (lihat [readReceiptFile] dan LedgerViewModel).
 */
@Composable
fun ReceiptPicker(uri: Uri?, onPicked: (Uri?) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var error by remember { mutableStateOf<ReceiptError?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        if (picked != null) {
            val problem = validateReceipt(context.contentResolver.getType(picked), querySize(context, picked))
            error = problem
            if (problem == null) onPicked(picked)
        }
    }
    val preview by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = uri?.let { withContext(Dispatchers.IO) { decodePreview(context, it) } }
    }

    OjolCard(modifier = modifier.fillMaxWidth(), padding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    Icons.Filled.Receipt,
                    contentDescription = null,
                    tint = OjolColors.TextSecondary,
                    modifier = Modifier.size(28.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Foto struk (opsional)", style = OjolText.TitleMd, color = OjolColors.TextPrimary)
                    Text(
                        "JPG, PNG, atau WebP, maksimal 2 MB. Diunggah ke cloud saat transaksi disimpan.",
                        style = OjolText.BodyMd,
                        color = OjolColors.TextVariant
                    )
                }
            }
            preview?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = "Pratinjau foto struk",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
                )
            }
            error?.let { Text(it.message, style = OjolText.BodySm, color = OjolColors.ExpenseText) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(
                    text = if (uri == null) "Pilih foto" else "Ganti foto",
                    onClick = {
                        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    leadingIcon = Icons.Filled.AddPhotoAlternate
                )
                if (uri != null) {
                    SoftButton(
                        text = "Hapus",
                        onClick = {
                            error = null
                            onPicked(null)
                        }
                    )
                }
            }
        }
    }
}

private fun querySize(context: Context, uri: Uri): Long? =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
    }

/** Membaca foto dengan sampling agar pratinjau tidak memakan memori sebesar foto aslinya. */
private fun decodePreview(context: Context, uri: Uri): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > PREVIEW_MAX_PX) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
}.getOrNull()

/** Membaca foto terpilih ke memori untuk diunggah; null bila berkas tidak bisa dibaca. */
suspend fun readReceiptFile(context: Context, uri: Uri): ReceiptFile? = withContext(Dispatchers.IO) {
    try {
        val mime = context.contentResolver.getType(uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (mime == null || bytes == null) null else ReceiptFile(bytes, mime, "struk.${extensionOf(mime)}")
    } catch (_: IOException) {
        null
    }
}

private fun extensionOf(mime: String): String = when (mime.lowercase()) {
    "image/png" -> "png"
    "image/webp" -> "webp"
    else -> "jpg"
}
