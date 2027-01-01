package com.ojolfund.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.data.PLATFORM_CHOICES
import com.ojolfund.app.data.ServiceLevel
import com.ojolfund.app.data.formatKmPerL
import com.ojolfund.app.data.formatNumber
import com.ojolfund.app.data.matches
import com.ojolfund.app.data.remote.dto.VehicleDto
import com.ojolfund.app.data.serviceStatus
import com.ojolfund.app.data.wibDateParam
import com.ojolfund.app.ui.components.ChipChoices
import com.ojolfund.app.ui.components.ChipMulti
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.FormDialog
import com.ojolfund.app.ui.components.FormField
import com.ojolfund.app.ui.components.FormScaffold
import com.ojolfund.app.ui.components.FormSection
import com.ojolfund.app.ui.components.HintBox
import com.ojolfund.app.ui.components.IconBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.ProgressLine
import com.ojolfund.app.ui.components.RupiahField
import com.ojolfund.app.ui.components.SegmentedTabs
import com.ojolfund.app.ui.components.ToggleRow
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.ReminderForm
import com.ojolfund.app.viewmodel.SaveResult
import com.ojolfund.app.viewmodel.VehicleForm
import com.ojolfund.app.viewmodel.VehicleViewModel

private val FUEL_CHOICES = listOf("Pertalite", "Pertamax", "Shell / Lain")
private const val MIN_YEAR = 1980
private const val MAX_YEAR = 2100
private const val MAX_TANK = 100.0
private const val MAX_ODOMETER_DIGITS = 8

private fun String.digitsOnly(max: Int = MAX_ODOMETER_DIGITS) = filter { it.isDigit() }.take(max)

/** Komponen servis di form pengingat. [label] disimpan di kolom `component`. */
enum class ServiceComponent(val label: String, val icon: ImageVector) {
    OIL("Oli Mesin", Icons.Filled.Opacity),
    CVT("CVT & Roller", Icons.Filled.Settings),
    BRAKE("Kampas Rem", Icons.Filled.Album),
    OTHER("Ban & Lainnya", Icons.Filled.TireRepair)
}

fun serviceVisual(component: String): ImageVector =
    ServiceComponent.entries.firstOrNull { it.label == component }?.icon ?: Icons.Filled.Build

private fun fuelCode(choice: String?, current: String?): String? = when (choice) {
    "Pertalite" -> "pertalite"
    "Pertamax" -> "pertamax"
    "Shell / Lain" -> if (current == "lainnya") "lainnya" else "shell_super"
    else -> null
}

private fun fuelChoice(code: String?): String? = when (code) {
    "pertalite" -> "Pertalite"
    "pertamax" -> "Pertamax"
    "shell_super", "lainnya" -> "Shell / Lain"
    else -> null
}

/** Form tambah atau ubah kendaraan ([vehicleId] null = tambah). */
@Composable
fun VehicleFormScreen(vm: VehicleViewModel, vehicleId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val existing = state.vehicles.firstOrNull { it.id == vehicleId }
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var plate by remember(existing?.id) { mutableStateOf(existing?.plate.orEmpty()) }
    var year by remember(existing?.id) { mutableStateOf(existing?.manufactureYear?.toString().orEmpty()) }
    var odometer by remember(existing?.id) { mutableStateOf(existing?.odometerKm?.toString().orEmpty()) }
    var fuel by remember(existing?.id) { mutableStateOf(fuelChoice(existing?.mainFuel) ?: FUEL_CHOICES.first()) }
    var tank by remember(existing?.id) { mutableStateOf(existing?.tankCapacityL?.let { formatKmPerL(it) }.orEmpty()) }
    var primary by remember(existing?.id) { mutableStateOf(existing?.isPrimary ?: state.vehicles.isEmpty()) }
    var submitted by remember { mutableStateOf(false) }

    val yearValue = year.toIntOrNull()
    val tankValue = tank.replace(',', '.').toDoubleOrNull()
    val nameError = if (submitted && name.isBlank()) "Nama motor wajib diisi" else null
    val yearBad = year.isNotEmpty() && yearValue !in MIN_YEAR..MAX_YEAR
    val tankBad = tank.isNotEmpty() && (tankValue == null || tankValue <= 0 || tankValue > MAX_TANK)
    val yearError = if (submitted && yearBad) "$MIN_YEAR-$MAX_YEAR" else null
    val tankError = if (submitted && tankBad) "Isi 0,1 sampai 100 liter" else null

    FormScaffold(
        title = if (existing == null) "Tambah Kendaraan" else "Ubah Kendaraan",
        onBack = onBack,
        buttonText = "Simpan Kendaraan",
        buttonIcon = Icons.Filled.Check,
        busy = state.saving,
        trailing = { Pill("Motor", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep, textSize = 11.sp) },
        onSubmit = {
            submitted = true
            if (name.isNotBlank() && yearError == null && tankError == null) {
                val form = VehicleForm(
                    name = name,
                    plate = plate,
                    year = yearValue,
                    odometer = odometer.toLongOrNull() ?: 0L,
                    mainFuel = fuelCode(fuel, existing?.mainFuel),
                    tankCapacityL = tankValue,
                    isPrimary = primary
                )
                vm.saveVehicle(vehicleId, form) { result ->
                    if (result is SaveResult.Failure) context.toast(result.message) else onBack()
                }
            }
        }
    ) {
        FormSection(title = "Identitas Kendaraan", icon = Icons.Filled.TwoWheeler) {
            FormField(
                label = "Merek & Tipe Motor",
                value = name,
                onValueChange = { name = it.take(MAX_NAME) },
                placeholder = "Contoh: Honda Vario 160",
                error = nameError
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FormField(
                    label = "Plat Nomor",
                    value = plate,
                    onValueChange = { plate = it.uppercase().take(MAX_PLATE) },
                    placeholder = "B 4821 TGB",
                    mono = true,
                    modifier = Modifier.weight(1f)
                )
                FormField(
                    label = "Tahun",
                    value = year,
                    onValueChange = { year = it.digitsOnly(YEAR_DIGITS) },
                    placeholder = "2022",
                    keyboardType = KeyboardType.Number,
                    error = yearError,
                    modifier = Modifier.weight(0.7f)
                )
            }
        }
        FormSection(title = "Odometer & BBM", icon = Icons.Filled.Speed) {
            FormField(
                label = "Odometer Saat Ini (km)",
                value = odometer,
                onValueChange = { odometer = it.digitsOnly() },
                placeholder = "0",
                suffix = "km",
                keyboardType = KeyboardType.Number
            )
            Text("Jenis BBM Utama", style = OjolText.LabelMd, color = OjolColors.TextVariant)
            ChipChoices(FUEL_CHOICES, fuel, onSelect = { fuel = it })
            FormField(
                label = "Kapasitas Tangki (Opsional)",
                value = tank,
                onValueChange = { tank = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(MAX_TANK_CHARS) },
                placeholder = "5,5",
                suffix = "Liter",
                keyboardType = KeyboardType.Decimal,
                error = tankError
            )
        }
        OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
            ToggleRow(
                title = "Jadikan Kendaraan Utama",
                subtitle = "Otomatis dipilih setiap mulai shift",
                checked = primary,
                onChange = { primary = it }
            )
        }
    }
}

private const val MAX_NAME = 100
private const val MAX_PLATE = 20
private const val YEAR_DIGITS = 4
private const val MAX_TANK_CHARS = 6

/** Daftar semua kendaraan: motor utama, cadangan, status servis, dan tombol jadikan utama. */
@Composable
fun VehicleListScreen(vm: VehicleViewModel, onBack: () -> Unit, onEdit: (String?) -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    val today = wibDateParam(System.currentTimeMillis())
    val primaryId = state.vehicle?.id

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(
            title = "Daftar Kendaraan",
            subtitle = "${state.vehicles.size} motor terdaftar",
            onBack = onBack,
            trailing = {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(OjolColors.Primary)
                        .clickable { onEdit(null) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Tambah", style = OjolText.LabelLg, color = Color.White)
                }
            }
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HintBox {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Info, null, tint = OjolColors.PrimaryDeep, modifier = Modifier.size(20.dp))
                    Text(
                        "Motor berstatus Aktif Utama akan otomatis dipakai saat kamu memulai shift dan mencatat BBM.",
                        style = OjolText.BodySm,
                        color = OjolColors.PrimaryDeep
                    )
                }
            }
            state.vehicles.forEach { vehicle ->
                val isMain = vehicle.id == primaryId
                val reminders = state.remindersByVehicle[vehicle.id].orEmpty()
                val worst = reminders
                    .map { it to serviceStatus(it, vehicle.odometerKm, today) }
                    .firstOrNull { it.second.level == ServiceLevel.OVERDUE || it.second.level == ServiceLevel.SOON }
                VehicleListCard(
                    vehicle = vehicle,
                    isMain = isMain,
                    warning = worst?.let { "${it.first.name}: ${it.second.detail}" },
                    onEdit = { onEdit(vehicle.id) },
                    onMakeMain = {
                        vm.makePrimary(vehicle) { r ->
                            if (r is SaveResult.Failure) context.toast(r.message)
                        }
                    }
                )
            }
        }
        PrimaryButtonBar(text = "Tambah Kendaraan Baru", icon = Icons.Filled.Add, onClick = { onEdit(null) })
    }
}

@Composable
private fun PrimaryButtonBar(text: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(color = OjolColors.Card, shadowElevation = 6.dp) {
        Column(Modifier.padding(16.dp)) { PrimaryButton(text = text, onClick = onClick, leadingIcon = icon) }
    }
}

@Composable
private fun VehicleListCard(
    vehicle: VehicleDto,
    isMain: Boolean,
    warning: String?,
    onEdit: () -> Unit,
    onMakeMain: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OjolColors.Card)
            .then(if (isMain) Modifier.border(2.dp, OjolColors.Primary, shape) else Modifier)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconBox(
                Icons.Filled.TwoWheeler,
                bg = OjolColors.Aqua,
                tint = OjolColors.PrimaryDeep,
                size = 48.dp,
                radius = 14.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    vehicle.name,
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
                Pill(
                    if (isMain) "AKTIF UTAMA" else "Cadangan",
                    bg = if (isMain) OjolColors.Primary else OjolColors.GrayBox2,
                    fg = if (isMain) Color.White else OjolColors.TextVariant,
                    textSize = 10.sp
                )
                val year = vehicle.manufactureYear?.let { " • Tahun $it" }.orEmpty()
                Text(
                    "${vehicle.plate ?: "Tanpa plat"}$year",
                    style = OjolText.BodySm,
                    color = OjolColors.TextVariant
                )
            }
            Icon(
                Icons.Filled.Edit,
                contentDescription = "Ubah ${vehicle.name}",
                tint = OjolColors.PrimaryDeep,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(OjolColors.GrayBox2)
                    .clickable(onClick = onEdit)
                    .padding(8.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("Odometer", "${formatNumber(vehicle.odometerKm)} km", OjolColors.TextPrimary, Modifier.weight(1f))
            StatBox(
                "Konsumsi BBM",
                vehicle.standardKmPerL?.let { "${formatKmPerL(it)} km/L" } ?: "-",
                OjolColors.Primary,
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        if (warning != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(OjolColors.ExpenseBg).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Warning, null, tint = OjolColors.ShiftRed, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(warning, style = OjolText.LabelMd, color = OjolColors.ShiftRed, modifier = Modifier.weight(1f))
                Text("Segera Ganti", style = OjolText.LabelMd, color = OjolColors.ShiftRed)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = OjolColors.Primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Semua servis aman",
                    style = OjolText.BodySm,
                    color = OjolColors.TextVariant,
                    modifier = Modifier.weight(1f)
                )
                if (!isMain) {
                    Text(
                        "Jadikan Utama",
                        style = OjolText.LabelMd,
                        color = OjolColors.PrimaryDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(OjolColors.Aqua)
                            .clickable(onClick = onMakeMain)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
        if (warning != null && !isMain) {
            Text(
                "Jadikan Utama",
                style = OjolText.LabelMd,
                color = OjolColors.PrimaryDeep,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(OjolColors.Aqua)
                    .clickable(onClick = onMakeMain)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(OjolColors.GrayBox).padding(12.dp)) {
        Text(label, style = OjolText.BodySm, color = OjolColors.TextVariant)
        Text(value, style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold), color = valueColor, maxLines = 1)
    }
}

private val KM_INTERVALS = listOf(2_000L, 2_500L, 4_000L)

/** Form pengingat servis untuk motor utama: komponen, jadwal per km atau tanggal, dan estimasi biaya. */
@Composable
fun ServiceFormScreen(vm: VehicleViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val vehicle = state.vehicle
    val odometer = vehicle?.odometerKm ?: 0L
    var component by remember { mutableStateOf(ServiceComponent.OIL) }
    var name by remember { mutableStateOf("") }
    var byDate by remember { mutableStateOf(false) }
    var interval by remember { mutableStateOf(KM_INTERVALS.first()) }
    var target by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf(0L) }
    var submitted by remember { mutableStateOf(false) }

    val nextTarget = target.toLongOrNull() ?: (odometer + interval)
    val effectiveName = name.ifBlank { "Ganti ${component.label}" }
    val dateError = if (submitted && byDate && !DATE_REGEX.matches(dueDate)) "Format tanggal: 2027-01-31" else null
    val targetError = if (submitted && !byDate && nextTarget <= odometer) "Harus lebih besar dari odometer" else null

    FormScaffold(
        title = "Pengingat Servis",
        subtitle = vehicle?.name ?: "Belum ada kendaraan",
        onBack = onBack,
        buttonText = "Simpan Pengingat Servis",
        buttonIcon = Icons.Filled.AddAlert,
        busy = state.saving,
        trailing = {
            IconBox(
                Icons.Filled.Build,
                bg = OjolColors.Aqua,
                tint = OjolColors.PrimaryDeep,
                size = 36.dp,
                radius = 18.dp
            )
        },
        onSubmit = {
            submitted = true
            val valid = vehicle != null && if (byDate) DATE_REGEX.matches(dueDate) else nextTarget > odometer
            if (vehicle == null) {
                context.toast("Tambahkan kendaraan dulu")
            } else if (valid) {
                val form = ReminderForm(
                    name = effectiveName,
                    component = component.label,
                    intervalKm = if (byDate) null else nextTarget - odometer,
                    lastServiceKm = if (byDate) null else odometer,
                    dueDate = if (byDate) dueDate else null,
                    estimatedCost = cost.takeIf { it > 0 }
                )
                vm.addReminder(vehicle.id, form) { result ->
                    if (result is SaveResult.Failure) context.toast(result.message) else onBack()
                }
            }
        }
    ) {
        FormSection(title = "KOMPONEN SERVIS") {
            ServiceComponent.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { item ->
                        ComponentTile(item, item == component, Modifier.weight(1f)) { component = item }
                    }
                }
            }
            FormField(
                label = "Nama Pengingat",
                value = name,
                onValueChange = { name = it.take(MAX_NAME) },
                placeholder = effectiveName
            )
        }
        FormSection {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("JADWAL PENGINGAT", style = OjolText.LabelSm, color = OjolColors.TextVariant)
                Text("Odometer: ${formatNumber(odometer)} km", style = OjolText.LabelMd, color = OjolColors.Primary)
            }
            SegmentedTabs(listOf("Berdasarkan KM", "Berdasarkan Tanggal"), if (byDate) 1 else 0, { byDate = it == 1 })
            if (byDate) {
                FormField(
                    label = "Tanggal Jatuh Tempo",
                    value = dueDate,
                    onValueChange = { dueDate = it.take(DATE_LENGTH) },
                    placeholder = "2027-01-31",
                    keyboardType = KeyboardType.Number,
                    error = dateError
                )
            } else {
                Text("Interval Jarak Tempuh", style = OjolText.LabelMd, color = OjolColors.TextVariant)
                ChipChoices(
                    options = KM_INTERVALS.map { "+${formatNumber(it)} km" },
                    selected = "+${formatNumber(interval)} km",
                    onSelect = { label ->
                        interval = KM_INTERVALS.first { "+${formatNumber(it)} km" == label }
                        target = ""
                    }
                )
                FormField(
                    label = "Target Odometer Berikutnya",
                    value = target.ifEmpty { nextTarget.toString() },
                    onValueChange = { target = it.digitsOnly() },
                    suffix = "km",
                    keyboardType = KeyboardType.Number,
                    error = targetError
                )
            }
            RupiahField("Estimasi Biaya (Opsional)", cost, { cost = it })
        }
    }
}

private val DATE_REGEX = Regex("""\d{4}-\d{2}-\d{2}""")
private const val DATE_LENGTH = 10

@Composable
private fun ComponentTile(item: ServiceComponent, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) OjolColors.Primary else OjolColors.GrayBox)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            item.icon,
            contentDescription = null,
            tint = if (selected) Color.White else OjolColors.TextVariant,
            modifier = Modifier.size(18.dp)
        )
        Text(
            item.label,
            style = OjolText.LabelLg,
            color = if (selected) Color.White else OjolColors.TextPrimary,
            maxLines = 1
        )
    }
}

/** Dialog cepat "Perbarui" odometer. Nilai tidak boleh lebih kecil dari odometer sekarang. */
@Composable
fun OdometerDialog(current: Long, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    var value by remember { mutableStateOf(current.toString()) }
    val km = value.toLongOrNull()
    val error = if (km == null || km < current) "Tidak boleh lebih kecil dari ${formatNumber(current)} km" else null
    FormDialog(
        title = "Perbarui Odometer",
        confirmLabel = "Simpan",
        onDismiss = onDismiss,
        onConfirm = { if (km != null && error == null) onConfirm(km) }
    ) {
        FormField(
            label = "Odometer sekarang",
            value = value,
            onValueChange = { value = it.digitsOnly() },
            suffix = "km",
            keyboardType = KeyboardType.Number,
            error = error
        )
    }
}

/**
 * Onboarding 1 dari 2: daftarkan motor utama. [onPlatforms] menyimpan platform narik (lokal), [onNext] pindah
 * ke langkah target setelah motor tersimpan.
 */
@Composable
fun OnboardingVehicleScreen(
    vm: VehicleViewModel,
    onPlatforms: (Set<String>) -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var name by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var odometer by remember { mutableStateOf("") }
    var platforms by remember { mutableStateOf(setOf("GoRide")) }
    var submitted by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        OnboardingTop(step = 1, onSkip = onSkip)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Daftarkan Motor Utamamu", style = OjolText.HeadlineLg, color = OjolColors.TextPrimary)
            Text(
                "Supaya OjolFund bisa menghitung konsumsi BBM dan mengingatkan jadwal ganti oli otomatis.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant
            )
            FormSection {
                FormField(
                    label = "Merek & Tipe Motor",
                    value = name,
                    onValueChange = { name = it.take(MAX_NAME) },
                    placeholder = "Contoh: Honda Vario 160",
                    error = if (submitted && name.isBlank()) "Nama motor wajib diisi" else null
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FormField(
                        label = "Plat Nomor",
                        value = plate,
                        onValueChange = { plate = it.uppercase().take(MAX_PLATE) },
                        placeholder = "B 4821 TGB",
                        mono = true,
                        modifier = Modifier.weight(1f)
                    )
                    FormField(
                        label = "Odometer (km)",
                        value = odometer,
                        onValueChange = { odometer = it.digitsOnly() },
                        placeholder = "0",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Platform Narik Utama", style = OjolText.LabelMd, color = OjolColors.TextVariant)
                ChipMulti(
                    options = PLATFORM_CHOICES.map { it.first },
                    selected = platforms,
                    onToggle = { platforms = if (it in platforms) platforms - it else platforms + it }
                )
            }
        }
        Surface(color = OjolColors.Card, shadowElevation = 6.dp) {
            Column(Modifier.padding(16.dp)) {
                PrimaryButton(
                    text = "Lanjut: Atur Target",
                    trailingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                    loading = state.saving,
                    onClick = {
                        submitted = true
                        if (name.isNotBlank()) {
                            val form = VehicleForm(name, plate, null, odometer.toLongOrNull() ?: 0L, null, null, true)
                            vm.saveVehicle(null, form) { result ->
                                if (result is SaveResult.Failure) {
                                    context.toast(result.message)
                                } else {
                                    val codes = PLATFORM_CHOICES.filter { it.first in platforms }.map { it.second }
                                    onPlatforms(codes.toSet())
                                    onNext()
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

/** Kepala onboarding: pil "Langkah N dari 2", batang progres, dan tombol Lewati. */
@Composable
fun OnboardingTop(step: Int, onSkip: () -> Unit, onBack: (() -> Unit)? = null) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = OjolColors.TextPrimary,
                    modifier = Modifier.size(28.dp).clickable(onClick = onBack)
                )
                Spacer(Modifier.width(10.dp))
            }
            Pill("Langkah $step dari 2", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep, textSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(
                "Lewati",
                style = OjolText.LabelLg,
                color = OjolColors.TextVariant,
                modifier = Modifier.clickable(onClick = onSkip)
            )
        }
        ProgressLine(
            progress = step / 2f,
            color = OjolColors.Primary,
            track = OjolColors.GrayBox2,
            height = 6.dp
        )
    }
}
