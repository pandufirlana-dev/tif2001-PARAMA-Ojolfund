package com.ojolfund.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.data.ServiceLevel
import com.ojolfund.app.data.averageKmPerL
import com.ojolfund.app.data.efficiencyBadge
import com.ojolfund.app.data.formatKmPerL
import com.ojolfund.app.data.formatNumber
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.fuelCostPerKm
import com.ojolfund.app.data.fuelEfficiencies
import com.ojolfund.app.data.fuelLabel
import com.ojolfund.app.data.fuelMonthTotal
import com.ojolfund.app.data.monthLabel
import com.ojolfund.app.data.parseIsoMillis
import com.ojolfund.app.data.remote.dto.FuelLogDto
import com.ojolfund.app.data.remote.dto.ReminderDto
import com.ojolfund.app.data.remote.dto.VehicleDto
import com.ojolfund.app.data.serviceLimitLabel
import com.ojolfund.app.data.serviceProgress
import com.ojolfund.app.data.serviceStatus
import com.ojolfund.app.data.shortDateLabel
import com.ojolfund.app.data.wibDateParam
import com.ojolfund.app.data.wibMonthKey
import com.ojolfund.app.ui.components.EmptyCard
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.IconBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolRefreshBox
import com.ojolfund.app.ui.components.PageHeader
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.ProgressLine
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.SaveResult
import com.ojolfund.app.viewmodel.VehicleViewModel

private const val SHORT_HISTORY = 2

/** Tab Kendaraan: kartu motor utama, odometer, efisiensi BBM, riwayat isi bensin, dan kesehatan servis. */
@Composable
fun VehicleScreen(
    vm: VehicleViewModel,
    onAddFuel: () -> Unit,
    onEditVehicle: (String?) -> Unit,
    onVehicleList: () -> Unit,
    onAddReminder: () -> Unit,
    onProfile: () -> Unit
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var odometerDialog by remember { mutableStateOf(false) }
    var showAllFuel by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.load() }

    val report: (SaveResult) -> Unit = { result ->
        if (result is SaveResult.Failure) context.toast(result.message)
    }
    val vehicle = state.vehicle

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        PageHeader(
            title = "Kendaraan",
            onBell = { context.toast("Belum ada notifikasi baru") },
            onAvatar = onProfile
        )
        OjolRefreshBox(Modifier.weight(1f), onRefreshed = { vm.load() }) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when {
                    state.loading -> {
                        ShimmerBox(Modifier.fillMaxWidth().height(120.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(160.dp))
                    }
                    state.error != null && vehicle == null ->
                        ErrorState(message = state.error.orEmpty(), onRetry = vm::load)
                    vehicle == null -> EmptyCard(
                        icon = Icons.Filled.TwoWheeler,
                        title = "Belum Ada Motor Terdaftar",
                        subtitle = "Daftarkan motor yang kamu pakai narik untuk memantau odometer, " +
                            "keiritan BBM, dan pengingat ganti oli tepat waktu.",
                        primaryText = "Tambah Kendaraan Pertama",
                        primaryIcon = Icons.Filled.Add,
                        onPrimary = { onEditVehicle(null) }
                    )
                    else -> {
                        state.error?.let { ErrorState(message = it, onRetry = vm::load) }
                        VehicleCard(
                            vehicle = vehicle,
                            count = state.vehicles.size,
                            onEdit = { onEditVehicle(vehicle.id) },
                            onList = onVehicleList,
                            onUpdateOdometer = { odometerDialog = true }
                        )
                        EfficiencyCard(vehicle, state.fuelLogs)
                        FuelCta(onAddFuel)
                        FuelHistoryCard(
                            logs = state.fuelLogs,
                            showAll = showAllFuel,
                            onToggle = { showAllFuel = !showAllFuel }
                        )
                        ServiceCard(
                            reminders = state.reminders,
                            odometerKm = vehicle.odometerKm,
                            onAdd = onAddReminder,
                            onDelete = { vm.deleteReminder(it, report) }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    if (odometerDialog && vehicle != null) {
        OdometerDialog(
            current = vehicle.odometerKm,
            onDismiss = { odometerDialog = false },
            onConfirm = { km ->
                odometerDialog = false
                vm.updateOdometer(vehicle, km, report)
            }
        )
    }
}

@Composable
private fun VehicleCard(
    vehicle: VehicleDto,
    count: Int,
    onEdit: () -> Unit,
    onList: () -> Unit,
    onUpdateOdometer: () -> Unit
) {
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            IconBox(
                Icons.Filled.TwoWheeler,
                bg = OjolColors.Aqua,
                tint = OjolColors.PrimaryDeep,
                size = 56.dp,
                radius = 14.dp,
                iconSize = 32.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    vehicle.name,
                    style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
                vehicle.manufactureYear?.let {
                    Pill("$it", bg = OjolColors.GrayBox2, fg = OjolColors.TextVariant, textSize = 11.sp)
                }
                Text(vehicle.plate ?: "Tanpa plat", style = OjolText.BodyMd, color = OjolColors.TextVariant)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(OjolColors.GrayBox2)
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = null,
                    tint = OjolColors.PrimaryDeep,
                    modifier = Modifier.size(16.dp)
                )
                Text("Edit", style = OjolText.LabelLg, color = OjolColors.PrimaryDeep)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OjolColors.GrayBox)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Speed,
                contentDescription = null,
                tint = OjolColors.PrimaryDeep,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "ODOMETER SEKARANG",
                    style = OjolText.LabelSm.copy(fontSize = 11.sp),
                    color = OjolColors.TextPrimary
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        formatNumber(vehicle.odometerKm),
                        style = OjolText.HeadlineMd.copy(fontWeight = FontWeight.Bold),
                        color = OjolColors.TextPrimary
                    )
                    Text(" km", style = OjolText.BodyMd, color = OjolColors.TextVariant)
                }
            }
            Pill(
                "Perbarui",
                bg = OjolColors.Card,
                fg = OjolColors.PrimaryDeep,
                dot = true,
                modifier = Modifier.clickable(onClick = onUpdateOdometer)
            )
        }
        if (count > 1) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Lihat semua kendaraan ($count)",
                style = OjolText.LabelMd,
                color = OjolColors.Primary,
                modifier = Modifier.clickable(onClick = onList)
            )
        } else {
            Spacer(Modifier.height(10.dp))
            Text(
                "Kelola kendaraan",
                style = OjolText.LabelMd,
                color = OjolColors.Primary,
                modifier = Modifier.clickable(onClick = onList)
            )
        }
    }
}

@Composable
private fun EfficiencyCard(vehicle: VehicleDto, logs: List<FuelLogDto>) {
    val average = averageKmPerL(fuelEfficiencies(logs))
    val costPerKm = fuelCostPerKm(logs.firstOrNull()?.pricePerLiter, average)
    val now = System.currentTimeMillis()
    val month = fuelMonthTotal(logs, wibMonthKey(now))
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Filled.HealthAndSafety,
                    contentDescription = null,
                    tint = OjolColors.Primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    "Efisiensi & Biaya BBM",
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
            }
            if (average != null) {
                Pill(
                    efficiencyBadge(average, vehicle.standardKmPerL),
                    bg = OjolColors.Aqua,
                    fg = OjolColors.PrimaryDeep,
                    icon = Icons.Filled.Verified,
                    textSize = 11.sp
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EffBox(
                label = "Rata-rata Konsumsi",
                value = average?.let { formatKmPerL(it) } ?: "-",
                unit = "km / L",
                caption = vehicle.standardKmPerL?.let { "Standar ${formatKmPerL(it)} km/L" }
                    ?: "Dari catatan BBM",
                withTrend = average != null,
                modifier = Modifier.weight(1f),
                valueColor = OjolColors.Primary
            )
            EffBox(
                label = "Beban Operasional",
                value = costPerKm?.let { formatRupiah(it) } ?: "-",
                unit = "/ km",
                caption = "Dasar hitung profit bersih",
                withTrend = false,
                modifier = Modifier.weight(1f),
                valueColor = OjolColors.TextPrimary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(OjolColors.GrayBox)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBox(
                Icons.Filled.LocalGasStation,
                bg = OjolColors.Card,
                tint = OjolColors.PrimaryDeep,
                size = 40.dp,
                radius = 20.dp
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Total BBM ${monthLabel(now)}",
                    style = OjolText.LabelSm.copy(fontSize = 11.sp),
                    color = OjolColors.TextPrimary
                )
                Text(
                    "${formatKmPerL(month.liters)} Liter • ${vehicle.mainFuel.fuelLabel()}",
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
            }
            Text(
                formatRupiah(month.amount),
                style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.TextPrimary
            )
        }
    }
}

@Composable
private fun EffBox(
    label: String,
    value: String,
    unit: String,
    caption: String,
    withTrend: Boolean,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(OjolColors.GrayBox)
            .padding(12.dp)
    ) {
        Text(label, style = OjolText.BodyMd, color = OjolColors.TextVariant, maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = OjolText.Display.copy(fontSize = 28.sp), color = valueColor, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Text(
                unit,
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (withTrend) {
                Icon(
                    Icons.Filled.TrendingUp,
                    contentDescription = null,
                    tint = OjolColors.PrimaryDeep,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                caption,
                style = OjolText.LabelSm.copy(fontSize = 11.sp),
                color = if (withTrend) OjolColors.PrimaryDeep else OjolColors.TextVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FuelCta(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OjolColors.Primary)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBox(
            Icons.Filled.LocalGasStation,
            bg = Color.White.copy(alpha = 0.18f),
            tint = Color.White,
            size = 42.dp,
            radius = 12.dp,
            iconSize = 24.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Catat Pengisian BBM Baru",
                style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Text("Hitung konsumsi km/L otomatis", style = OjolText.BodyMd, color = Color.White.copy(alpha = 0.9f))
        }
        IconBox(
            Icons.Filled.Add,
            bg = Color.White.copy(alpha = 0.2f),
            tint = Color.White,
            size = 38.dp,
            radius = 19.dp,
            iconSize = 24.dp
        )
    }
}

@Composable
private fun FuelHistoryCard(logs: List<FuelLogDto>, showAll: Boolean, onToggle: () -> Unit) {
    val efficiencies = fuelEfficiencies(logs)
    val visible = if (showAll) logs.indices.toList() else logs.indices.take(SHORT_HISTORY)
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Filled.History,
                    contentDescription = null,
                    tint = OjolColors.Primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    "Riwayat Isi Bensin",
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
            }
            if (logs.size > SHORT_HISTORY) {
                Text(
                    if (showAll) "Ringkas" else "Lihat Semua",
                    style = OjolText.LabelMd,
                    color = OjolColors.Primary,
                    modifier = Modifier.clickable(onClick = onToggle)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (logs.isEmpty()) {
            Text(
                "Belum ada catatan BBM. Catat pengisian pertamamu untuk menghitung konsumsi.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant
            )
        }
        visible.forEach { i ->
            FuelRow(logs[i], efficiencies[i])
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FuelRow(log: FuelLogDto, efficiency: Double?) {
    val liters = log.liters?.let { "${formatKmPerL(it)} Liter" }.orEmpty()
    val date = log.filledAt?.let { parseIsoMillis(it) }?.let { shortDateLabel(it) }.orEmpty()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(OjolColors.Card)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            IconBox(
                Icons.Filled.LocalGasStation,
                bg = OjolColors.Aqua,
                tint = OjolColors.PrimaryDeep,
                size = 46.dp,
                radius = 12.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${log.fuelType.fuelLabel()} $liters".trim(),
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
                Text(date, style = OjolText.BodyMd, color = OjolColors.TextVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatRupiah(log.amount),
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
                log.odometerKm?.let {
                    Text(
                        "${formatNumber(it)} km",
                        style = OjolText.LabelSm.copy(fontSize = 11.sp),
                        color = OjolColors.TextVariant
                    )
                }
            }
        }
        if (efficiency != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(OjolColors.GrayBox)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Efisiensi Trip Terakhir",
                    style = OjolText.LabelSm.copy(fontSize = 11.sp),
                    color = OjolColors.TextPrimary
                )
                Text("${formatKmPerL(efficiency)} km / Liter", style = OjolText.LabelLg, color = OjolColors.Primary)
            }
        }
    }
}

@Composable
private fun ServiceCard(reminders: List<ReminderDto>, odometerKm: Long, onAdd: () -> Unit, onDelete: (String) -> Unit) {
    val today = wibDateParam(System.currentTimeMillis())
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Filled.Build,
                    contentDescription = null,
                    tint = OjolColors.Primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    "Kesehatan Motor & Servis",
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
            }
            Text("Berkala Ojol", style = OjolText.LabelMd, color = OjolColors.TextPrimary)
        }
        Spacer(Modifier.height(12.dp))
        if (reminders.isEmpty()) {
            Text(
                "Belum ada pengingat servis. Tambahkan oli, CVT, kampas rem, atau ban.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant
            )
            Spacer(Modifier.height(12.dp))
        }
        reminders.forEach { reminder ->
            val status = serviceStatus(reminder, odometerKm, today)
            val urgent = status.level == ServiceLevel.OVERDUE || status.level == ServiceLevel.SOON
            val style = serviceVisual(reminder.component ?: reminder.name)
            ServiceRow(
                icon = style,
                title = reminder.name,
                subtitle = reminder.lastServiceKm?.let { "Terakhir di ${formatNumber(it)} km" }
                    ?: reminder.component.orEmpty(),
                badgeText = when (status.level) {
                    ServiceLevel.OVERDUE -> "Lewat Jadwal"
                    ServiceLevel.SOON -> "Segera Ganti"
                    ServiceLevel.OK -> "Aman Terjadwal"
                    ServiceLevel.UNKNOWN -> "Belum Terjadwal"
                },
                urgent = urgent,
                progress = serviceProgress(reminder, odometerKm),
                left = status.detail,
                right = serviceLimitLabel(reminder),
                onDelete = { onDelete(reminder.id) }
            )
            Spacer(Modifier.height(10.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(OjolColors.GrayBox2)
                .clickable(onClick = onAdd),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.AddAlert,
                contentDescription = null,
                tint = OjolColors.PrimaryDeep,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Tambah Pengingat Servis", style = OjolText.LabelLg, color = OjolColors.PrimaryDeep)
        }
    }
}

@Composable
private fun ServiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    urgent: Boolean,
    progress: Float,
    left: String,
    right: String,
    onDelete: () -> Unit
) {
    val cardBg = if (urgent) OjolColors.ExpenseBg else OjolColors.GrayBox
    val accent = if (urgent) OjolColors.ShiftRed else OjolColors.Primary
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cardBg).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            IconBox(
                icon,
                bg = if (urgent) OjolColors.ExpenseBg else OjolColors.Aqua,
                tint = if (urgent) OjolColors.ShiftRed else OjolColors.PrimaryDeep,
                size = 46.dp,
                radius = 12.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
                Text(subtitle, style = OjolText.BodyMd, color = OjolColors.TextVariant)
            }
            Pill(
                badgeText,
                bg = if (urgent) OjolColors.ShiftRed else OjolColors.Aqua,
                fg = if (urgent) Color.White else OjolColors.PrimaryDeep,
                icon = if (urgent) Icons.Filled.Warning else null,
                textSize = 11.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine(progress = progress, color = accent, track = OjolColors.GrayBox2, height = 8.dp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                left,
                style = OjolText.LabelSm.copy(fontSize = 11.sp),
                color = if (urgent) OjolColors.ShiftRed else OjolColors.TextVariant
            )
            Text(right, style = OjolText.LabelSm.copy(fontSize = 11.sp), color = OjolColors.TextPrimary)
        }
        Text(
            "Hapus",
            style = OjolText.LabelSm.copy(fontSize = 11.sp),
            color = OjolColors.TextSecondary,
            modifier = Modifier.padding(top = 6.dp).clickable(onClick = onDelete)
        )
    }
}
