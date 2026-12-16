package com.ojolfund.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import java.io.IOException
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Penanda transaksi yang belum punya foto struk. Foto diunggah lewat form Catat atau Ubah Transaksi. */
@Composable
fun ReceiptPlaceholder(modifier: Modifier = Modifier) {
    OjolCard(modifier = modifier.fillMaxWidth(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                Icons.Filled.Receipt,
                contentDescription = null,
                tint = OjolColors.TextSecondary,
                modifier = Modifier.size(28.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Foto struk", style = OjolText.TitleMd, color = OjolColors.TextPrimary)
                Text(
                    "Belum ada foto. Tambahkan lewat tombol Ubah.",
                    style = OjolText.BodyMd,
                    color = OjolColors.TextVariant
                )
            }
        }
    }
}

private const val RECEIPT_MAX_PX = 960

/** Foto struk dari URL cloud storage (Supabase). Dimuat sekali per URL, dengan placeholder saat gagal. */
@Composable
fun ReceiptImage(url: String, modifier: Modifier = Modifier) {
    val state by produceState<ReceiptLoad>(initialValue = ReceiptLoad.Loading, url) {
        value = withContext(Dispatchers.IO) { loadReceipt(url) }
    }
    when (val s = state) {
        is ReceiptLoad.Loaded -> Image(
            bitmap = s.bitmap,
            contentDescription = "Foto struk",
            contentScale = ContentScale.Fit,
            modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        )
        ReceiptLoad.Loading -> ShimmerBox(modifier.fillMaxWidth().height(160.dp), RoundedCornerShape(12.dp))
        ReceiptLoad.Failed -> OjolCard(modifier = modifier.fillMaxWidth(), padding = 14.dp) {
            Text("Foto struk tidak dapat dimuat.", style = OjolText.BodyMd, color = OjolColors.TextVariant)
        }
    }
}

private sealed interface ReceiptLoad {
    data object Loading : ReceiptLoad

    data object Failed : ReceiptLoad

    class Loaded(val bitmap: ImageBitmap) : ReceiptLoad
}

private fun loadReceipt(url: String): ReceiptLoad = try {
    val bytes = URL(url).openStream().use { it.readBytes() }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / sample > RECEIPT_MAX_PX) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    if (bitmap == null) ReceiptLoad.Failed else ReceiptLoad.Loaded(bitmap.asImageBitmap())
} catch (_: IOException) {
    ReceiptLoad.Failed
}
