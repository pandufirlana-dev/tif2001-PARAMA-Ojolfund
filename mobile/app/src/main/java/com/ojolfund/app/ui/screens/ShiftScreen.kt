package com.ojolfund.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.data.PLATFORM_CHOICES
import com.ojolfund.app.data.Transaction
import com.ojolfund.app.data.formatClock
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.parseIsoMillis
import com.ojolfund.app.data.platformLabel
import com.ojolfund.app.data.remote.dto.ShiftBody
import com.ojolfund.app.data.remote.dto.ShiftDto
import com.ojolfund.app.data.remote.dto.VehicleDto
import com.ojolfund.app.data.repository.ShiftAction
import com.ojolfund.app.data.shortDateLabel
import com.ojolfund.app.data.timeLabel
import com.ojolfund.app.ui.components.ChipChoices
import com.ojolfund.app.ui.components.ChipMulti
import com.ojolfund.app.ui.components.EmptyCard
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.FormField
import com.ojolfund.app.ui.components.IconBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolRefreshBox
import com.ojolfund.app.ui.components.PageHeader
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.ProgressLine
import com.ojolfund.app.ui.components.RupiahField
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.components.TagIcon
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.PlanViewModel
import com.ojolfund.app.viewmodel.SaveResult
import com.ojolfund.app.viewmodel.ShiftViewModel
import com.ojolfund.app.viewmodel.VehicleViewModel
import kotlinx.coroutines.delay

private const val TICK_MS = 1000L
private const val SECONDS_PER_HOUR = 3600L
private const val PERCENT = 100

/**
 * Shift kerja: timer, untung bersih dari transaksi bertanda shift, progres target harian, jeda dan selesai.
 * Durasi dihitung server (jeda tidak ikut dihitung); total diambil dari item daftar shift yang sama.
 */
@Composable
fun ShiftScreen(
    vm: ShiftViewModel,
    vehicleVm: VehicleViewModel,
    planVm: PlanViewModel,
    onHistory: () -> Unit,
    onSetTarget: () -> Unit,
    onProfile: () -> Unit
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val vehicles by vehicleVm.state.collectAsState()
    val plan by planVm.state.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmFinish by remember { mutableStateOf(false) }
    var showStart by remember { mutableStateOf(false) }
    var endOdometer by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        vm.load()
        vehicleVm.load()
        planVm.load()
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(TICK_MS)
            now = System.currentTimeMillis()
        }
    }
    val active = state.active
    LaunchedEffect(active?.id, state.syncedAt) { active?.id?.let(vm::loadDetail) }
    val report: (SaveResult) -> Unit = { if (it is SaveResult.Failure) context.toast(it.message) }
    val totals = state.activeTotals ?: active

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        PageHeader(
            title = "Shift",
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
                        ShimmerBox(Modifier.fillMaxWidth().height(190.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(120.dp))
                    }
                    state.error != null -> ErrorState(message = state.error.orEmpty(), onRetry = vm::load)
                    active == null -> EmptyCard(
                        icon = Icons.Filled.Schedule,
                        title = "Belum Ada Shift Aktif",
                        subtitle = "Mulai shift supaya durasi narik, untung bersih, dan catatan hari ini terhitung.",
                        primaryText = "Mulai Shift Baru",
                        primaryIcon = Icons.Filled.PlayArrow,
                        onPrimary = { showStart = true },
                        secondaryText = "Riwayat Shift",
                        secondaryIcon = Icons.Filled.History,
                        onSecondary = onHistory
                    )
                    else -> ActiveShift(
                        state = ActiveShiftData(
                            shift = active,
                            totals = totals ?: active,
                            elapsed = state.elapsedSeconds(now),
                            paused = state.isPaused,
                            vehicleName = vehicles.vehicles.firstOrNull { it.id == active.vehicleId }?.name,
                            activities = state.detailTransactions,
                            dailyTarget = plan.dailyTarget,
                            now = now
                        ),
                        busy = state.busy,
                        onSetTarget = onSetTarget,
                        onHistory = onHistory,
                        onPause = { vm.act(if (state.isPaused) ShiftAction.RESUME else ShiftAction.PAUSE, report) },
                        onFinish = {
                            endOdometer = (active.startOdometerKm ?: 0L).takeIf { it > 0 }?.toString().orEmpty()
                            confirmFinish = true
                        }
                    )
                }
            }
        }
    }

    if (confirmFinish && active != null) {
        val elapsed = formatClock(state.elapsedSeconds(now))
        val net = (state.activeTotals ?: active).profit
        val startKm = active.startOdometerKm
        val endKm = endOdometer.toLongOrNull()
        val odoError = when {
            endOdometer.isNotEmpty() && endKm == null -> "Isi angka"
            endKm != null && startKm != null && endKm < startKm -> "Minimal odometer awal ($startKm km)"
            else -> null
        }
        val vehicle = vehicles.vehicles.firstOrNull { it.id == active.vehicleId }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Selesaikan shift?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Durasi narik $elapsed. Untung bersih shift ini ${formatRupiah(net)}. " +
                            "Data masuk ke riwayat shift dan laporan."
                    )
                    FormField(
                        label = "Odometer Akhir (opsional)",
                        value = endOdometer,
                        onValueChange = { endOdometer = it.filter(Char::isDigit).take(MAX_ODO_DIGITS) },
                        suffix = "km",
                        keyboardType = KeyboardType.Number,
                        error = odoError
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = odoError == null,
                    onClick = {
                        confirmFinish = false
                        vm.act(ShiftAction.FINISH, { result ->
                            report(result)
                            val bump = vehicle?.takeIf { endKm != null && endKm > it.odometerKm }
                            if (result is SaveResult.Success && bump != null && endKm != null) {
                                vehicleVm.updateOdometer(bump, endKm)
                            }
                        }, endKm)
                    }
                ) { Text("Selesaikan", color = OjolColors.ShiftRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmFinish = false }) { Text("Batal", color = OjolColors.TextVariant) }
            }
        )
    }
    if (showStart) {
        StartShiftSheet(
            vehicleVm = vehicleVm,
            busy = state.busy,
            onDismiss = { showStart = false },
            onStart = { body, bumpOdometer ->
                vm.start(body) { result ->
                    report(result)
                    if (result is SaveResult.Success) {
                        showStart = false
                        bumpOdometer?.let { (vehicle, km) -> vehicleVm.updateOdometer(vehicle, km) }
                    }
                }
            }
        )
    }
}

private data class ActiveShiftData(
    val shift: ShiftDto,
    val totals: ShiftDto,
    val elapsed: Long,
    val paused: Boolean,
    val vehicleName: String?,
    val activities: List<Transaction>,
    val dailyTarget: Long,
    val now: Long
)

@Composable
private fun ColumnScope.ActiveShift(
    state: ActiveShiftData,
    busy: Boolean,
    onSetTarget: () -> Unit,
    onHistory: () -> Unit,
    onPause: () -> Unit,
    onFinish: () -> Unit
) {
    val shift = state.shift
    val t = state.totals
    val started = parseIsoMillis(shift.startedAt)
    val timer = formatClock(state.elapsed)
    val perHour = if (state.elapsed <= 0) 0L else t.profit * SECONDS_PER_HOUR / state.elapsed
    val platforms = shift.activePlatforms.orEmpty().joinToString(" + ") { platformLabel(it) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(OjolColors.Wash, OjolColors.Card)))
            .border(1.dp, OjolColors.Border, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Pill(
                if (state.paused) "SHIFT DIJEDA" else "SHIFT AKTIF",
                bg = if (state.paused) OjolColors.WarningBg else OjolColors.Aqua,
                fg = if (state.paused) OjolColors.MaximText else OjolColors.PrimaryDeep,
                dot = true,
                pulse = !state.paused,
                textSize = 12.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = OjolColors.TextVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    started?.let { shortDateLabel(it) } ?: "-",
                    style = OjolText.BodyMd,
                    color = OjolColors.TextVariant
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(OjolColors.GrayBox2)
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("DURASI NARIK", style = OjolText.LabelLg.copy(letterSpacing = 1.sp), color = OjolColors.TextVariant)
            Text(timer, style = OjolText.Display.copy(fontSize = 38.sp), color = OjolColors.TextPrimary, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = OjolColors.Primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    "Mulai: ${started?.let { timeLabel(it) } ?: "-"} WIB",
                    style = OjolText.BodyMd,
                    color = OjolColors.TextVariant
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Filled.TwoWheeler,
                    contentDescription = null,
                    tint = OjolColors.Primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    state.vehicleName ?: "Tanpa kendaraan",
                    style = OjolText.BodyMd,
                    color = OjolColors.TextVariant,
                    maxLines = 1
                )
            }
            if (platforms.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(OjolColors.Primary))
                    Text(platforms, style = OjolText.LabelLg, color = OjolColors.TextPrimary, maxLines = 1)
                }
            }
        }
    }

    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), padding = 16.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Untung Bersih Shift Ini", style = OjolText.BodyMd, color = OjolColors.TextVariant)
                Text(
                    formatRupiah(t.profit),
                    style = OjolText.Display.copy(fontSize = 34.sp),
                    color = OjolColors.Primary,
                    maxLines = 1
                )
            }
            Text(
                "${formatRupiah(perHour)} / jam narik",
                style = OjolText.LabelMd,
                color = OjolColors.TextVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val weight = Modifier.weight(1f)
            ShiftMini("Kotor (${t.orderCount} order)", formatRupiah(t.incomeGross), OjolColors.TextPrimary, weight)
            ShiftMini("Pot. Platform", "-" + formatRupiah(t.commissionTotal), OjolColors.ExpenseText, weight)
            ShiftMini("Pengeluaran", "-" + formatRupiah(t.expenseTotal), OjolColors.ExpenseText, weight)
        }
    }

    DailyTargetCard(profit = t.profit, target = state.dailyTarget, onSetTarget = onSetTarget)

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Aktivitas Shift Ini",
            style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
            color = OjolColors.TextPrimary
        )
        Text("${state.activities.size} Catatan Masuk", style = OjolText.LabelMd, color = OjolColors.TextVariant)
    }
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), padding = 14.dp) {
        if (state.activities.isEmpty()) {
            Text(
                "Belum ada transaksi di shift ini. Catatan yang kamu tambah saat shift berjalan masuk ke sini.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant
            )
        } else {
            state.activities.forEachIndexed { index, tx ->
                ShiftActivityRow(tx)
                if (index < state.activities.lastIndex) Spacer(Modifier.height(14.dp))
            }
        }
    }

    ShiftActionButton(
        text = if (state.paused) "Lanjutkan Shift" else "Jeda Istirahat (Pause)",
        icon = if (state.paused) Icons.Filled.PlayArrow else Icons.Filled.FreeBreakfast,
        bg = OjolColors.GrayBox2,
        fg = OjolColors.TextPrimary,
        enabled = !busy,
        onClick = onPause
    )
    ShiftActionButton(
        text = "Selesaikan Shift & Rekap Cuan",
        icon = Icons.Filled.StopCircle,
        bg = OjolColors.ShiftRed,
        fg = Color.White,
        enabled = !busy,
        onClick = onFinish
    )
    Text(
        "Riwayat Shift",
        style = OjolText.LabelLg,
        color = OjolColors.Primary,
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .clickable(onClick = onHistory)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun DailyTargetCard(profit: Long, target: Long, onSetTarget: () -> Unit) {
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), padding = 16.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBox(
                Icons.Filled.EmojiEvents,
                bg = OjolColors.Aqua,
                tint = OjolColors.PrimaryDeep,
                size = 46.dp,
                radius = 23.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Target Harian",
                    style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
                Text(
                    if (target > 0) formatRupiah(target) else "Belum diatur",
                    style = OjolText.BodyMd,
                    color = OjolColors.TextVariant
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (target <= 0) {
            Text(
                "Atur target harian untuk melihat sisa yang perlu dikejar di shift ini.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Atur Target",
                style = OjolText.LabelLg,
                color = OjolColors.Primary,
                modifier = Modifier.clickable(onClick = onSetTarget).padding(vertical = 6.dp)
            )
        } else {
            val progress = profit.coerceAtLeast(0).toFloat() / target
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${formatRupiah(profit.coerceAtLeast(0))} dari ${formatRupiah(target)}",
                    style = OjolText.LabelLg,
                    color = OjolColors.TextPrimary
                )
                Text("${(progress * PERCENT).toInt()}%", style = OjolText.LabelLg, color = OjolColors.Primary)
            }
            Spacer(Modifier.height(8.dp))
            ProgressLine(progress = progress, color = OjolColors.Primary, height = 10.dp)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Filled.Flag,
                    contentDescription = null,
                    tint = OjolColors.Primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    buildAnnotatedString {
                        if (profit >= target) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Target harian tercapai.") }
                        } else {
                            append("Sisa ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(formatRupiah(target - profit)) }
                            append(" lagi untuk capai target hari ini.")
                        }
                    },
                    style = OjolText.BodyMd,
                    color = OjolColors.TextVariant
                )
            }
        }
    }
}

@Composable
private fun ShiftActionButton(
    text: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.5f))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold), color = fg)
    }
}

@Composable
private fun ShiftMini(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(OjolColors.GrayBox)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(label, style = OjolText.LabelSm.copy(fontSize = 11.sp), color = OjolColors.TextVariant, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
            color = valueColor,
            maxLines = 1
        )
    }
}

/** Baris catatan transaksi di dalam shift (dipakai juga di layar detail shift). */
@Composable
internal fun ShiftActivityRow(tx: Transaction) {
    val income = tx.amount >= 0
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TagIcon(tx.tagKind, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                tx.title,
                style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("${tx.time} WIB", style = OjolText.BodySm, color = OjolColors.TextVariant, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatRupiah(tx.amount, withSign = true),
                style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                color = if (income) OjolColors.PrimaryDeep else OjolColors.Expense,
                maxLines = 1
            )
            Text(
                if (income) "Bersih" else "Pengeluaran",
                style = OjolText.BodySm,
                color = OjolColors.TextVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartShiftSheet(
    vehicleVm: VehicleViewModel,
    busy: Boolean,
    onDismiss: () -> Unit,
    onStart: (ShiftBody, Pair<VehicleDto, Long>?) -> Unit
) {
    val vehicles by vehicleVm.state.collectAsState()
    var vehicleId by remember { mutableStateOf<String?>(null) }
    var pickVehicle by remember { mutableStateOf(false) }
    val vehicle = vehicles.vehicles.firstOrNull { it.id == vehicleId } ?: vehicles.vehicle
    var odometer by remember(vehicle?.id) { mutableStateOf(vehicle?.odometerKm?.toString().orEmpty()) }
    var platforms by remember { mutableStateOf(setOf<String>()) }
    var capital by remember { mutableStateOf(0L) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OjolColors.Card
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Mulai Shift Baru",
                style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.TextPrimary
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Kendaraan yang Dipakai", style = OjolText.LabelLg, color = OjolColors.TextVariant)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.GrayBox2)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.TwoWheeler, null, tint = OjolColors.PrimaryDeep, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        vehicle?.name ?: "Belum ada kendaraan",
                        style = OjolText.TitleMd,
                        color = OjolColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    if (vehicles.vehicles.size > 1) {
                        Text(
                            "Ganti",
                            style = OjolText.LabelLg,
                            color = OjolColors.Primary,
                            modifier = Modifier.clickable { pickVehicle = !pickVehicle }.padding(4.dp)
                        )
                    }
                }
                if (pickVehicle) {
                    ChipChoices(
                        options = vehicles.vehicles.map { it.name },
                        selected = vehicle?.name,
                        onSelect = { name ->
                            vehicleId = vehicles.vehicles.firstOrNull { it.name == name }?.id
                            pickVehicle = false
                        }
                    )
                }
            }
            FormField(
                label = "Odometer Awal",
                value = odometer,
                onValueChange = { odometer = it.filter(Char::isDigit).take(MAX_ODO_DIGITS) },
                suffix = "km",
                keyboardType = KeyboardType.Number
            )
            vehicle?.let {
                Text("Terakhir: ${it.odometerKm} km", style = OjolText.BodySm, color = OjolColors.TextVariant)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Platform Aktif Hari Ini", style = OjolText.LabelLg, color = OjolColors.TextVariant)
                ChipMulti(
                    options = PLATFORM_CHOICES.map { it.first },
                    selected = platforms,
                    onToggle = { platforms = if (it in platforms) platforms - it else platforms + it }
                )
            }
            RupiahField(label = "Uang Kembalian / Modal Awal", value = capital, onValueChange = { capital = it })
            PrimaryButton(
                text = "Mulai Narik Sekarang",
                leadingIcon = Icons.Filled.PlayArrow,
                loading = busy,
                onClick = {
                    val km = odometer.toLongOrNull()
                    val codes = PLATFORM_CHOICES.filter { it.first in platforms }.map { it.second }.distinct()
                    val bump = if (vehicle != null && km != null && km > vehicle.odometerKm) vehicle to km else null
                    onStart(
                        ShiftBody(
                            vehicleId = vehicle?.id,
                            startOdometerKm = km,
                            activePlatforms = codes.ifEmpty { null },
                            startCapital = capital
                        ),
                        bump
                    )
                }
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

private const val MAX_ODO_DIGITS = 7
