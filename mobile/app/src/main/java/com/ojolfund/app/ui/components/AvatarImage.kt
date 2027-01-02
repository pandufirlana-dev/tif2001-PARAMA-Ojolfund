package com.ojolfund.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val AVATAR_MAX_PX = 512

fun avatarFile(context: Context) = File(context.filesDir, "avatar.jpg")

/** Salin foto pilihan ke penyimpanan aplikasi agar tetap ada setelah izin Uri dicabut. False bila gagal dibaca. */
suspend fun saveAvatar(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            avatarFile(context).outputStream().use { input.copyTo(it) }
        } != null
    } catch (_: IOException) {
        false
    }
}

private const val UPLOAD_MAX_PX = 1024
private const val UPLOAD_MAX_BYTES = 1_800_000
private const val JPEG_QUALITY_START = 85
private const val JPEG_QUALITY_STEP = 15
private const val JPEG_QUALITY_MIN = 40
private const val DOWNLOAD_TIMEOUT_MS = 10_000
private const val DOWNLOAD_MAX_BYTES = 5_000_000L

/** Foto profil yang diperkecil dan dikompres jadi JPEG di bawah batas unggah server (2 MB); null bila tak terbaca. */
suspend fun avatarJpegBytes(context: Context): ByteArray? = withContext(Dispatchers.IO) {
    val file = avatarFile(context)
    if (!file.exists()) return@withContext null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (bounds.outWidth / sample > UPLOAD_MAX_PX) sample *= 2
    val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return@withContext null
    var quality = JPEG_QUALITY_START
    var bytes: ByteArray
    do {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        bytes = out.toByteArray()
        quality -= JPEG_QUALITY_STEP
    } while (bytes.size > UPLOAD_MAX_BYTES && quality >= JPEG_QUALITY_MIN)
    bytes
}

/** Unduh foto dari tautan https server ke [file] (perangkat baru atau data aplikasi dihapus). False bila gagal. */
private fun downloadAvatar(url: String, file: File): Boolean = try {
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = DOWNLOAD_TIMEOUT_MS
    conn.readTimeout = DOWNLOAD_TIMEOUT_MS
    val ok = conn.responseCode == HttpURLConnection.HTTP_OK && conn.contentLengthLong <= DOWNLOAD_MAX_BYTES
    if (ok) conn.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
    conn.disconnect()
    ok
} catch (_: IOException) {
    false
}

/**
 * Foto profil dari penyimpanan aplikasi, null bila belum ada. [version] berubah setiap foto diganti.
 * Bila berkas lokal belum ada tetapi server punya [remoteUrl], foto diunduh sekali.
 */
@Composable
fun rememberAvatarBitmap(version: Long, remoteUrl: String = ""): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, version, remoteUrl) {
        value = withContext(Dispatchers.IO) {
            val file = avatarFile(context)
            if (!file.exists() && remoteUrl.startsWith("https://")) downloadAvatar(remoteUrl, file)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > AVATAR_MAX_PX) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?.asImageBitmap()
        }
    }.value
}
