package com.ojolfund.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText

/**
 * Kerangka layar form: header dengan tombol kembali, isi yang bisa digulir, dan satu tombol utama di bawah.
 * Dipakai semua form dari desain (kendaraan, servis, target, amplop, tagihan).
 */
@Composable
fun FormScaffold(
    title: String,
    onBack: () -> Unit,
    buttonText: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    buttonIcon: ImageVector? = null,
    busy: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(title = title, onBack = onBack, subtitle = subtitle, trailing = trailing)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
        Surface(color = OjolColors.Card, shadowElevation = 6.dp) {
            Box(Modifier.padding(16.dp)) {
                PrimaryButton(text = buttonText, onClick = onSubmit, leadingIcon = buttonIcon, loading = busy)
            }
        }
    }
}

/** Kartu bagian form dengan judul (dan ikon) opsional. */
@Composable
fun FormSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    OjolCard(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (icon != null) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = OjolColors.PrimaryDeep,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        title,
                        style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                        color = OjolColors.TextPrimary
                    )
                }
            }
            content()
        }
    }
}

/** Kolom isian berlatar abu dengan label kecil di atas, awalan ("Rp"), dan akhiran ("km", "Liter") opsional. */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    prefix: String? = null,
    suffix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    error: String? = null,
    mono: Boolean = false,
    enabled: Boolean = true
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = OjolText.LabelMd, color = OjolColors.TextVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OjolColors.GrayBox)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (prefix != null) {
                Text(prefix, style = OjolText.LabelLg, color = OjolColors.Primary)
                Spacer(Modifier.width(8.dp))
            }
            Box(Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, style = OjolText.BodyLg, color = OjolColors.TextSecondary)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = OjolText.BodyLg.copy(
                        color = OjolColors.TextPrimary,
                        fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default
                    ),
                    cursorBrush = SolidColor(OjolColors.Primary),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (suffix != null) {
                Spacer(Modifier.width(8.dp))
                Text(suffix, style = OjolText.BodyMd, color = OjolColors.TextSecondary)
            }
        }
        if (error != null) Text(error, style = OjolText.BodySm, color = OjolColors.ExpenseText)
    }
}

/** Isian nominal rupiah untuk form: hanya digit, dikembalikan sebagai Long (0 bila kosong). */
@Composable
fun RupiahField(
    label: String,
    value: Long,
    onValueChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null
) {
    FormField(
        label = label,
        value = if (value == 0L) "" else value.toString(),
        onValueChange = { raw ->
            onValueChange(raw.filter { it.isDigit() }.take(MAX_RUPIAH_DIGITS).toLongOrNull() ?: 0L)
        },
        modifier = modifier,
        placeholder = "0",
        prefix = "Rp",
        keyboardType = KeyboardType.Number,
        error = error
    )
}

private const val MAX_RUPIAH_DIGITS = 10

/** Baris pilihan yang turun ke baris berikutnya bila tidak muat. Satu pilihan aktif. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipChoices(options: List<String>, selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            ChoiceChip(text = option, selected = option == selected, onClick = { onSelect(option) })
        }
    }
}

/** Pilihan ganda (platform aktif): tiap chip bisa dinyalakan dan dimatikan sendiri. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipMulti(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            ChoiceChip(text = option, selected = option in selected, onClick = { onToggle(option) })
        }
    }
}

/** Dua atau tiga tab pipih (Cicilan / Tagihan, Setor / Tarik, Berdasarkan KM / Tanggal). */
@Composable
fun SegmentedTabs(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(OjolColors.GrayBox)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, option ->
            val active = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) OjolColors.Card else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option,
                    style = OjolText.LabelLg,
                    color = if (active) OjolColors.Primary else OjolColors.TextVariant
                )
            }
        }
    }
}

/** Baris sakelar dengan judul dan keterangan. */
@Composable
fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = OjolText.LabelLg, color = OjolColors.TextPrimary)
            Text(subtitle, style = OjolText.BodySm, color = OjolColors.TextVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = OjolColors.Primary,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = OjolColors.GrayBox2,
                uncheckedThumbColor = Color.White,
                uncheckedBorderColor = OjolColors.Border
            )
        )
    }
}

/** Kotak keterangan berlatar aqua (tips, perkiraan). */
@Composable
fun HintBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(OjolColors.AquaSoft)
            .padding(12.dp)
    ) { content() }
}
