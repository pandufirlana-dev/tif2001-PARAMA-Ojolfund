package com.ojolfund.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.IOException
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

/** Foto profil dari penyimpanan aplikasi, null bila belum ada. [version] berubah setiap foto diganti. */
@Composable
fun rememberAvatarBitmap(version: Long): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, version) {
        value = withContext(Dispatchers.IO) {
            val file = avatarFile(context)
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
