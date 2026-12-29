package com.ojolfund.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ojolfund.app.data.FuelType
import com.ojolfund.app.data.formatDecimal
import com.ojolfund.app.data.formatNumber
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.remote.dto.VehicleDto
import com.ojolfund.app.ui.components.AmountField
import com.ojolfund.app.ui.components.AnimatedCheckBadge
import com.ojolfund.app.ui.components.ChoiceChip
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.IconBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolTextField
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.ProgressLine
import com.ojolfund.app.ui.components.SelectTile
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText

private val FUEL_METHODS = listOf("Tunai", "QRIS / GoPay", "Debit Card")
private val FUEL_METHOD_CODES = listOf("tunai", "qris", "debit")
private val QUICK_FUEL = listOf(10_000L, 20_000L, 30_000L)
private const val FULL_TANK_AMOUNT = 50_000L

/** Isian catat BBM yang sudah memakai kode API; label dipakai untuk judul transaksi pengeluaran. */
data class FuelEntry(
    val fuelLabel: String,
    val fuelCode: String,
    val pricePerLiter: Long,
    val liters: Double,
    val amount: Long,
    val methodLabel: String,
    val methodCode: String,
    val station: String,
    val odometer: Long
)

/**
 * Catat BBM: jenis bahan bakar, nominal, odometer, efisiensi, SPBU, dan metode bayar.
 * Setelah disimpan muncul dialog konfirmasi (Konfirmasi Catat BBM); [onDone] dipanggil saat ditutup.
 */
@Composable
fun FuelScreen(
    vehicle: VehicleDto?,
    lastFill: String,
    onBack: () -> Unit,
    onSave: (FuelEntry) -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    var fuel by remember { mutableStateOf(FuelType.PERTALITE) }
    var customPrice by remember { mutableLongStateOf(11_000L) }
    var amount by remember { mutableLongStateOf(30_000L) }
    var odometerText by remember { mutableStateOf("") }
    var odometerError by remember { mutableStateOf<String?>(null) }
    var station by remember { mutableStateOf("") }
    var methodIndex by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(false) }

    val price = if (fuel == FuelType.LAINNYA) customPrice else fuel.pricePerLiter
    val liters = if (price > 0) amount.toDouble() / price else 0.0
    val lastOdometer = vehicle?.odometerKm ?: 0L
    val odometer = odometerText.toLongOrNull()
    val distance = if (odometer != null && odometer > lastOdometer) odometer - lastOdometer else null
    val kmPerLiter = if (distance != null && liters > 0) distance / liters else null
    val costPerKm = if (distance != null && distance > 0) amount / distance else null

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(title = "Catat BBM", subtitle = "Isi bensin kilat", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OjolCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBox(Icons.Filled.TwoWheeler, size = 44.dp, radius = 12.dp, bg = OjolColors.GrayBox2)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            vehicle?.name ?: "Belum ada kendaraan",
                            style = OjolText.TitleMd,
                            color = OjolColors.TextPrimary
                        )
                        Text(vehicle?.plate ?: "-", style = OjolText.BodySm, color = OjolColors.TextVariant)
                    }
                    Pill("AKTIF", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(OjolColors.GrayBox)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Odo Terakhir: ${formatNumber(lastOdometer)} km",
                        style = OjolText.BodySm,
                        color = OjolColors.TextVariant
                    )
                    Text(lastFill, style = OjolText.BodySm, color = OjolColors.TextVariant)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Jenis Bahan Bakar", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
            }
            FuelType.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { type ->
                        SelectTile(
                            title = type.label,
                            subtitle = type.ron + " • " +
                                if (type.pricePerLiter >
                                    0
                                ) {
                                    formatRupiah(type.pricePerLiter) + " /L"
                                } else {
                                    "Kustom Harga"
                                },
                            selected = fuel == type,
                            onClick = { fuel = type },
                            modifier = Modifier.weight(1f).testTag("fuel_type_${type.name}")
                        )
                    }
                }
            }
            if (fuel == FuelType.LAINNYA) {
                OjolCard {
                    Text("Harga per Liter", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    AmountField(value = customPrice, onValueChange = { customPrice = it }, testTag = "fuel_price")
                }
            }

            OjolCard {
                Text("Nominal Biaya Bensin", style = OjolText.TitleMd, color = OjolColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                AmountField(value = amount, onValueChange = { amount = it }, testTag = "fuel_amount")
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_FUEL.forEach { add ->
                        ChoiceChip(
                            text = "+Rp ${add / 1_000}rb",
                            selected = amount == add,
                            onClick = { amount += add }
                        )
                    }
                    ChoiceChip(
                        text = "Full (Rp ${FULL_TANK_AMOUNT / 1_000}rb)",
                        selected = amount == FULL_TANK_AMOUNT,
                        onClick = { amount = FULL_TANK_AMOUNT }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.AquaSoft)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBox(Icons.Filled.LocalGasStation, size = 40.dp, radius = 20.dp, bg = OjolColors.Aqua)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Volume Otomatis", style = OjolText.BodySm, color = OjolColors.TextVariant)
                        Text(
                            "${formatDecimal(liters, 2)} Liter",
                            style = OjolText.HeadlineMd.copy(fontWeight = FontWeight.Bold),
                            color = OjolColors.TextPrimary,
                            modifier = Modifier.testTag("fuel_liters")
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "${formatRupiah(amount)} ÷ ${formatRupiah(price)}",
                            style = OjolText.BodySm,
                            color = OjolColors.TextVariant
                        )
                        Text("✔ Presisi SPBU", style = OjolText.LabelMd, color = OjolColors.Primary)
                    }
                }
            }

            OjolCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Speed,
                        contentDescription = null,
                        tint = OjolColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Angka Odometer Saat Ini",
                        style = OjolText.TitleMd,
                        color = OjolColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text("Satuan KM", style = OjolText.BodySm, color = OjolColors.TextVariant)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.GrayBox)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        if (odometerText.isEmpty()) {
                            Text(
                                formatNumber(lastOdometer + 100).replace(".", ""),
                                style = OjolText.HeadlineMd,
                                color = OjolColors.TextSecondary
                            )
                        }
                        BasicTextField(
                            value = odometerText,
                            onValueChange = {
                                odometerText = it.filter { c -> c.isDigit() }.take(MAX_ODO_DIGITS)
                                odometerError = null
                            },
                            singleLine = true,
                            textStyle = OjolText.HeadlineMd.copy(color = OjolColors.TextPrimary),
                            cursorBrush = SolidColor(OjolColors.Primary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().testTag("fuel_odometer")
                        )
                    }
                    Text("KM", style = OjolText.TitleMd, color = OjolColors.TextVariant)
                }
                if (odometerError != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        odometerError.orEmpty(),
                        style = OjolText.BodySm,
                        color = OjolColors.ExpenseText,
                        modifier = Modifier.testTag("fuel_odometer_error")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Odo Lalu: ${formatNumber(lastOdometer)} km",
                        style = OjolText.BodySm,
                        color = OjolColors.TextVariant
                    )
                    if (distance != null) {
                        Pill(
                            "+${formatNumber(distance)} km sejak isi lalu",
                            bg = OjolColors.GrayBox2,
                            fg = OjolColors.PrimaryDeep
                        )
                    }
                }
                if (kmPerLiter != null && costPerKm != null) {
                    Spacer(Modifier.height(10.dp))
                    EfficiencyBox(kmPerLiter = kmPerLiter, costPerKm = costPerKm, standard = vehicle?.standardKmPerL)
                }
            }

            OjolCard {
                OjolTextField(
                    label = "Lokasi SPBU",
                    value = station,
                    onValueChange = { station = it },
                    leadingIcon = Icons.Filled.Edit,
                    testTag = "fuel_station"
                )
                Spacer(Modifier.height(12.dp))
                Text("Metode Pembayaran", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FUEL_METHODS.forEachIndexed { i, label ->
                        ChoiceChip(text = label, selected = methodIndex == i, onClick = { methodIndex = i })
                    }
                }
            }
        }

        Surface(color = OjolColors.Card, shadowElevation = 8.dp) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                PrimaryButton(
                    text = "Simpan Catatan BBM",
                    leadingIcon = Icons.Filled.CheckCircle,
                    onClick = {
                        when {
                            vehicle == null -> context.toast("Tambahkan kendaraan dulu di tab Kendaraan")
                            amount <= 0 -> context.toast("Isi nominal biaya bensin dulu")
                            price <= 0 -> context.toast("Isi harga per liter dulu")
                            odometer == null -> odometerError = "Isi angka odometer saat ini"
                            odometer <= lastOdometer ->
                                odometerError =
                                    "Odometer harus lebih besar dari ${formatNumber(lastOdometer)} km"
                            else -> {
                                onSave(
                                    FuelEntry(
                                        fuelLabel = fuel.label,
                                        fuelCode = fuel.name.lowercase(),
                                        pricePerLiter = price,
                                        liters = liters,
                                        amount = amount,
                                        methodLabel = FUEL_METHODS[methodIndex],
                                        methodCode = FUEL_METHOD_CODES[methodIndex],
                                        station = station,
                                        odometer = odometer
                                    )
                                )
                                saved = true
                            }
                        }
                    },
                    modifier = Modifier.testTag("fuel_save")
                )
            }
        }
    }

    if (saved) {
        FuelSavedDialog(onClose = onDone)
    }
}

private const val MAX_ODO_DIGITS = 7

@Composable
private fun EfficiencyBox(kmPerLiter: Double, costPerKm: Long, standard: Double?) {
    val diffPct = if (standard != null) (kmPerLiter - standard) / standard * 100 else 0.0
    val good = standard == null || kmPerLiter >= standard
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OjolColors.GrayBox)
            .padding(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Efisiensi Bahan Bakar",
                style = OjolText.LabelLg,
                color = OjolColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (standard != null) {
                Pill(
                    if (good) "Sangat Irit 🌿" else "Agak Boros",
                    bg = if (good) OjolColors.Aqua else OjolColors.WarningBg,
                    fg = if (good) OjolColors.PrimaryDeep else OjolColors.MaximText
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EfficiencyCell("Konsumsi BBM", formatDecimal(kmPerLiter, 1), "km/L", Modifier.weight(1f))
            EfficiencyCell("Biaya per Kilometer", formatRupiah(costPerKm), "/km", Modifier.weight(1f))
        }
        if (standard != null) {
            Spacer(Modifier.height(8.dp))
            ProgressLine(progress = (kmPerLiter / (standard * 1.25)).toFloat(), color = OjolColors.Primary)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "Standar motor: ${formatDecimal(standard, 0)} km/L",
                    style = OjolText.BodySm,
                    color = OjolColors.TextVariant
                )
                Text(
                    (if (diffPct >= 0) "+" else "") + formatDecimal(diffPct, 1) + "% " +
                        if (good) "Lebih Efisien" else "Kurang Efisien",
                    style = OjolText.LabelMd,
                    color = if (good) OjolColors.Primary else OjolColors.ExpenseText
                )
            }
        }
    }
}

@Composable
private fun EfficiencyCell(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(OjolColors.Card)
            .padding(12.dp)
    ) {
        Text(label, style = OjolText.BodySm, color = OjolColors.TextVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = OjolText.HeadlineMd.copy(fontWeight = FontWeight.Bold), color = OjolColors.TextPrimary)
            Spacer(Modifier.width(4.dp))
            Text(unit, style = OjolText.BodySm, color = OjolColors.TextVariant)
        }
    }
}

/** Konfirmasi Catat BBM: muncul setelah data tersimpan. */
@Composable
private fun FuelSavedDialog(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(24.dp), color = OjolColors.Card) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.width(40.dp).height(4.dp).clip(CircleShape).background(OjolColors.GrayBox2)
                )
                Spacer(Modifier.height(18.dp))
                Box(contentAlignment = Alignment.BottomEnd) {
                    IconBox(
                        Icons.Filled.LocalGasStation,
                        size = 84.dp,
                        radius = 42.dp,
                        bg = OjolColors.Aqua,
                        tint = OjolColors.PrimaryDeep,
                        iconSize = 40.dp
                    )
                    AnimatedCheckBadge(size = 30.dp, background = OjolColors.Primary)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Catatan BBM Berhasil Disimpan!",
                    style = OjolText.HeadlineLg,
                    color = OjolColors.TextPrimary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.testTag("fuel_saved_title")
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Data BBM & odometer telah dicatat ke pembukuan shift berjalan.",
                    style = OjolText.BodyMd,
                    color = OjolColors.TextVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Pill(
                    "Offline Tersimpan ✓",
                    bg = OjolColors.GrayBox2,
                    fg = OjolColors.PrimaryDeep,
                    icon = Icons.Filled.Cloud
                )
                Spacer(Modifier.height(18.dp))
                PrimaryButton(text = "Selesai", onClick = onClose, modifier = Modifier.testTag("fuel_saved_done"))
            }
        }
    }
}
