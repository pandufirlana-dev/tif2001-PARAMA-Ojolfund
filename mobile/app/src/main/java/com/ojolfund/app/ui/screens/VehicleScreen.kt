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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.TwoWheeler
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.data.ServiceLevel
import com.ojolfund.app.data.formatDecimal
import com.ojolfund.app.data.formatNumber
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.parseIsoMillis
import com.ojolfund.app.data.remote.dto.FuelLogDto
import com.ojolfund.app.data.remote.dto.ReminderDto
import com.ojolfund.app.data.remote.dto.VehicleDto
import com.ojolfund.app.data.serviceStatus
import com.ojolfund.app.data.wibDateParam
import com.ojolfund.app.ui.components.AnimatedEmptyState
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.FormDialog
import com.ojolfund.app.ui.components.IconBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolRefreshBox
import com.ojolfund.app.ui.components.OjolTextField
import com.ojolfund.app.ui.components.PageHeader
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.SectionHeader
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.SaveResult
import com.ojolfund.app.viewmodel.VehicleViewModel

private val DATE_FORMAT = Regex("""\d{4}-\d{2}-\d{2}""")
private const val MAX_KM_DIGITS = 7
private const val MIN_KM_PER_L = 0.1
private const val MAX_KM_PER_L = 100.0

/** Kendaraan pengguna: data motor, pengingat servis, dan riwayat BBM, semuanya dari API. */
@Composable
fun VehicleScreen(vm: VehicleViewModel, onAddFuel: () -> Unit, onProfile: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var vehicleForm by remember { mutableStateOf(false) }
    var reminderForm by remember { mutableStateOf(false) }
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
                    vehicle == null -> {
                        AnimatedEmptyState(
                            icon = Icons.Filled.TwoWheeler,
                            title = "Belum ada kendaraan",
                            subtitle = "Daftarkan motormu untuk mencatat BBM dan jadwal servis"
                        )
                        PrimaryButton(
                            text = "Tambah Kendaraan",
                            leadingIcon = Icons.Filled.Add,
                            onClick = { vehicleForm = true }
                        )
                    }
                    else -> {
                        state.error?.let { ErrorState(message = it, onRetry = vm::load) }
                        VehicleCard(vehicle, onEdit = { vehicleForm = true }, onAddFuel = onAddFuel)
                        SectionHeader(
                            "Jadwal Servis",
                            action = "Tambah",
                            onAction = { reminderForm = true }
                        )
                        ReminderList(
                            reminders = state.reminders,
                            odometerKm = vehicle.odometerKm,
                            onDelete = { vm.deleteReminder(it, report) }
                        )
                        SectionHeader("Riwayat BBM")
                        FuelHistory(state.fuelLogs)
                    }
                }
            }
        }
    }

    if (vehicleForm) {
        VehicleFormDialog(
            current = vehicle,
            saving = state.saving,
            onDismiss = { vehicleForm = false },
            onSave = { name, plate, odo, kmPerL ->
                vm.saveVehicle(name, plate, odo, kmPerL) {
                    report(it)
                    if (it is SaveResult.Success) vehicleForm = false
                }
            }
        )
    }
    if (reminderForm) {
        ReminderFormDialog(
            saving = state.saving,
            onDismiss = { reminderForm = false },
            onSave = { name, interval, last, due ->
                vm.addReminder(name, interval, last, due) {
                    report(it)
                    if (it is SaveResult.Success) reminderForm = false
                }
            }
        )
    }
}

@Composable
private fun VehicleCard(vehicle: VehicleDto, onEdit: () -> Unit, onAddFuel: () -> Unit) {
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoBox("Odometer", "${formatNumber(vehicle.odometerKm)} km", Modifier.weight(1f))
            InfoBox(
                "Standar",
                vehicle.standardKmPerL?.let { "${formatDecimal(it, 1)} km/L" } ?: "-",
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(text = "Catat BBM", leadingIcon = Icons.Filled.LocalGasStation, onClick = onAddFuel)
    }
}

@Composable
private fun InfoBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(OjolColors.GrayBox)
            .padding(12.dp)
    ) {
        Text(label, style = OjolText.LabelMd, color = OjolColors.TextVariant)
        Text(value, style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold), color = OjolColors.TextPrimary)
    }
}

@Composable
private fun ReminderList(reminders: List<ReminderDto>, odometerKm: Long, onDelete: (String) -> Unit) {
    val today = remember { wibDateParam(System.currentTimeMillis()) }
    OjolCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
        if (reminders.isEmpty()) {
            Text(
                "Belum ada jadwal servis. Tambahkan oli, ban, atau kampas rem.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        reminders.forEach { reminder ->
            val status = serviceStatus(reminder, odometerKm, today)
            val (bg, fg, label) = when (status.level) {
                ServiceLevel.OVERDUE -> Triple(OjolColors.ExpenseBg, OjolColors.ExpenseText, "Lewat")
                ServiceLevel.SOON -> Triple(OjolColors.WarningBg, OjolColors.MaximText, "Segera")
                ServiceLevel.OK -> Triple(OjolColors.Aqua, OjolColors.PrimaryDeep, "Aman")
                ServiceLevel.UNKNOWN -> Triple(OjolColors.GrayBox2, OjolColors.TextVariant, "-")
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(reminder.name, style = OjolText.TitleMd, color = OjolColors.TextPrimary)
                    Text(status.detail, style = OjolText.BodySm, color = OjolColors.TextVariant)
                }
                Pill(label, bg = bg, fg = fg, textSize = 10.sp)
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Hapus ${reminder.name}",
                    tint = OjolColors.TextSecondary,
                    modifier = Modifier.size(22.dp).clickable { onDelete(reminder.id) }
                )
            }
        }
    }
}

@Composable
private fun FuelHistory(logs: List<FuelLogDto>) {
    OjolCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
        if (logs.isEmpty()) {
            Text(
                "Belum ada catatan BBM.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        logs.forEach { log ->
            val date = log.filledAt?.let { parseIsoMillis(it) }?.let { wibDateParam(it) }.orEmpty()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        log.fuelType.replace('_', ' ').replaceFirstChar { it.uppercase() },
                        style = OjolText.TitleMd,
                        color = OjolColors.TextPrimary
                    )
                    Text(
                        listOfNotNull(
                            date.ifEmpty { null },
                            log.liters?.let { "${formatDecimal(it, 2)} L" },
                            log.odometerKm?.let { "${formatNumber(it)} km" }
                        ).joinToString(" • "),
                        style = OjolText.BodySm,
                        color = OjolColors.TextVariant
                    )
                }
                Text(
                    formatRupiah(log.amount),
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.ExpenseText
                )
            }
        }
    }
}

@Composable
private fun VehicleFormDialog(
    current: VehicleDto?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, plate: String, odometer: Long, kmPerLiter: Double?) -> Unit
) {
    var name by remember { mutableStateOf(current?.name.orEmpty()) }
    var plate by remember { mutableStateOf(current?.plate.orEmpty()) }
    var odometer by remember { mutableStateOf(current?.odometerKm?.toString().orEmpty()) }
    var kmPerL by remember { mutableStateOf(current?.standardKmPerL?.let { formatDecimal(it, 1) }.orEmpty()) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var kmError by remember { mutableStateOf<String?>(null) }

    FormDialog(
        title = if (current == null) "Tambah Kendaraan" else "Ubah Kendaraan",
        confirmLabel = "Simpan",
        saving = saving,
        onDismiss = onDismiss,
        onConfirm = {
            val standard = kmPerL.replace(',', '.').toDoubleOrNull()
            nameError = if (name.isBlank()) "Nama motor wajib diisi" else null
            kmError = if (kmPerL.isNotBlank() && (standard == null || standard !in MIN_KM_PER_L..MAX_KM_PER_L)) {
                "Isi angka 0,1 sampai 100"
            } else {
                null
            }
            if (nameError == null && kmError == null) {
                onSave(name, plate, odometer.toLongOrNull() ?: 0L, standard)
            }
        }
    ) {
        OjolTextField(
            label = "Merek dan tipe",
            value = name,
            onValueChange = { name = it.take(100) },
            placeholder = "Honda Vario 160",
            error = nameError,
            capitalization = KeyboardCapitalization.Words
        )
        OjolTextField(
            label = "Plat nomor (opsional)",
            value = plate,
            onValueChange = { plate = it.take(20).uppercase() },
            placeholder = "B 1234 ABC",
            capitalization = KeyboardCapitalization.Characters
        )
        OjolTextField(
            label = "Odometer saat ini (km)",
            value = odometer,
            onValueChange = { odometer = it.filter(Char::isDigit).take(MAX_KM_DIGITS) },
            keyboardType = KeyboardType.Number
        )
        OjolTextField(
            label = "Standar km per liter (opsional)",
            value = kmPerL,
            onValueChange = { kmPerL = it.take(5) },
            placeholder = "42",
            error = kmError,
            keyboardType = KeyboardType.Decimal
        )
    }
}

@Composable
private fun ReminderFormDialog(
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, intervalKm: Long?, lastServiceKm: Long?, dueDate: String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var interval by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var dueError by remember { mutableStateOf<String?>(null) }

    FormDialog(
        title = "Tambah Jadwal Servis",
        confirmLabel = "Simpan",
        saving = saving,
        onDismiss = onDismiss,
        onConfirm = {
            nameError = if (name.isBlank()) "Nama servis wajib diisi" else null
            dueError = if (due.isNotBlank() && !DATE_FORMAT.matches(due)) "Format tanggal: 2027-01-31" else null
            if (nameError == null && dueError == null) {
                onSave(name, interval.toLongOrNull(), last.toLongOrNull(), due.ifBlank { null })
            }
        }
    ) {
        OjolTextField(
            label = "Nama servis",
            value = name,
            onValueChange = { name = it.take(100) },
            placeholder = "Ganti oli mesin",
            error = nameError,
            capitalization = KeyboardCapitalization.Sentences
        )
        OjolTextField(
            label = "Interval (km, opsional)",
            value = interval,
            onValueChange = { interval = it.filter(Char::isDigit).take(MAX_KM_DIGITS) },
            placeholder = "2000",
            keyboardType = KeyboardType.Number
        )
        OjolTextField(
            label = "Servis terakhir di odometer (km, opsional)",
            value = last,
            onValueChange = { last = it.filter(Char::isDigit).take(MAX_KM_DIGITS) },
            keyboardType = KeyboardType.Number
        )
        OjolTextField(
            label = "Jatuh tempo (opsional)",
            value = due,
            onValueChange = { due = it.take(10) },
            placeholder = "2027-01-31",
            error = dueError,
            keyboardType = KeyboardType.Number
        )
    }
}
