package com.ojolfund.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText

/** Keadaan galat untuk layar yang memuat data: pesan singkat dan tombol coba lagi. */
@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(OjolColors.ExpenseBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = OjolColors.ExpenseText,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            "Gagal memuat data",
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
            color = OjolColors.TextPrimary
        )
        Text(message, style = OjolText.BodyMd, color = OjolColors.TextVariant, textAlign = TextAlign.Center)
        SoftButton(text = "Coba lagi", onClick = onRetry, leadingIcon = Icons.Filled.Refresh)
    }
}

/**
 * Kartu kosong besar sesuai desain: ikon di kotak aqua, judul, keterangan, satu tombol utama,
 * dan satu tombol sekunder opsional.
 */
@Composable
fun EmptyCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryText: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    primaryIcon: ImageVector? = null,
    secondaryText: String? = null,
    secondaryIcon: ImageVector? = null,
    onSecondary: () -> Unit = {}
) {
    OjolCard(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 20.dp) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconBox(
                icon,
                bg = OjolColors.Aqua,
                tint = OjolColors.PrimaryDeep,
                size = 64.dp,
                radius = 16.dp,
                iconSize = 34.dp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                title,
                style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(subtitle, style = OjolText.BodyMd, color = OjolColors.TextVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            PrimaryButton(text = primaryText, onClick = onPrimary, leadingIcon = primaryIcon)
            if (secondaryText != null) {
                SoftButton(
                    text = secondaryText,
                    onClick = onSecondary,
                    leadingIcon = secondaryIcon,
                    modifier = Modifier.fillMaxWidth(),
                    fg = OjolColors.TextPrimary
                )
            }
        }
    }
}

/**
 * Pesan saat server tidak terjangkau. Server gratis di Render tidur saat sepi dan butuh sekitar semenit
 * untuk bangun, jadi tombolnya mengulang permintaan yang sama.
 */
@Composable
fun ServerWakingCard(onRetry: () -> Unit, modifier: Modifier = Modifier, busy: Boolean = false) {
    OjolCard(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 18.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Server Sedang Bangun",
                style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                "Server tidur saat lama tidak dipakai dan butuh sekitar satu menit untuk aktif lagi. " +
                    "Pastikan internet menyala, lalu coba lagi.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant,
                textAlign = TextAlign.Center
            )
            PrimaryButton(
                text = "Coba Hubungkan Ulang",
                leadingIcon = Icons.Filled.Refresh,
                loading = busy,
                onClick = onRetry
            )
        }
    }
}
