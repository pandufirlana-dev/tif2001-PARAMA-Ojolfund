package com.ojolfund.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ojolfund.app.data.daysLeftInMonth
import com.ojolfund.app.data.dueDay
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.neededPerDay
import com.ojolfund.app.data.remote.dto.BillDto
import com.ojolfund.app.data.remote.dto.EnvelopeDto
import com.ojolfund.app.ui.components.AmountDialog
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.EmptyCard
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.IconBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolRefreshBox
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.ProgressLine
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.components.SoftButton
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.PlanViewModel
import com.ojolfund.app.viewmodel.SaveResult
import kotlinx.coroutines.launch

private const val PERCENT = 100
private const val KIND_LEASING = "leasing"
private const val KIND_BILL = "bill"
private const val GRID_COLUMNS = 2

/** Aksi di layar Target; tiap tujuan punya layar form sendiri. */
class TargetActions(
    val onBack: () -> Unit,
    val onEditTarget: () -> Unit,
    val onAddEnvelope: () -> Unit,
    val onAddBill: (kind: String) -> Unit,
    val onEmergency: (withdraw: Boolean) -> Unit
)

fun envelopeIcon(code: String?): ImageVector = when (code) {
    "bbm" -> Icons.Filled.LocalGasStation
    "servis" -> Icons.Filled.Build
    "makan" -> Icons.Filled.Restaurant
    "rumah" -> Icons.Filled.Home
    "pulsa" -> Icons.Filled.Wallet
    else -> Icons.Filled.Payments
}

/** Target & Pos Keuangan: target bulanan, amplop, cicilan leasing, tagihan, dan dana darurat dari server. */
@Composable
fun TargetScreen(vm: PlanViewModel, actions: TargetActions) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var spendFor by remember { mutableStateOf<EnvelopeDto?>(null) }
    var deleteEnvelope by remember { mutableStateOf<EnvelopeDto?>(null) }
    var deleteBill by remember { mutableStateOf<BillDto?>(null) }
    LaunchedEffect(Unit) { vm.load() }
    val askNotification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(state.bills.isNotEmpty()) {
        val needed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            state.bills.isNotEmpty() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needed) askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val report: (SaveResult) -> Unit = { if (it is SaveResult.Failure) context.toast(it.message) }
    val now = System.currentTimeMillis()
    val empty = state.loaded &&
        state.monthlyTarget <= 0 &&
        state.envelopes.isEmpty() &&
        state.bills.isEmpty() &&
        state.balance <= 0

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(
            title = "Target & Pos Keuangan",
            subtitle = "Kelola target, cicilan, dan dana darurat",
            onBack = actions.onBack,
            trailing = {
                Pill("Finansial Aman", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep, icon = Icons.Filled.Shield)
            }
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
                        ShimmerBox(Modifier.fillMaxWidth().height(150.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(110.dp))
                    }
                    state.error != null && !state.loaded -> ErrorState(state.error.orEmpty(), onRetry = vm::load)
                    empty -> EmptyCard(
                        icon = Icons.Filled.Savings,
                        title = "Target & Amplop Belum Diatur",
                        subtitle = "Atur target cuan bulanan, amplop pos, dan dana darurat supaya uang narik terarah.",
                        primaryText = "Atur Target Sekarang",
                        onPrimary = actions.onEditTarget,
                        secondaryText = "Buat Amplop",
                        onSecondary = actions.onAddEnvelope
                    )
                    else -> {
                        val paid = state.bills.count { it.paid }
                        if (state.bills.isNotEmpty()) ReadinessCard(paid, state.bills.size)
                        MonthlyTargetCard(
                            profit = state.monthProfit,
                            target = state.monthlyTarget,
                            progress = state.targetProgress,
                            daysLeft = daysLeftInMonth(now),
                            perDay = state.monthProfit?.let { neededPerDay(state.monthlyTarget - it, now) },
                            onEdit = actions.onEditTarget
                        )
                        EnvelopeSection(
                            envelopes = state.envelopes,
                            onAdd = actions.onAddEnvelope,
                            onSpend = { spendFor = it },
                            onDelete = { deleteEnvelope = it }
                        )
                        BillSection(
                            title = "CICILAN LEASING",
                            addLabel = "Tambah Cicilan",
                            bills = state.bills.filter { it.kind == KIND_LEASING },
                            onAdd = { actions.onAddBill(KIND_LEASING) },
                            onToggle = { vm.togglePaid(it, report) },
                            onDelete = { deleteBill = it }
                        )
                        BillSection(
                            title = "TAGIHAN PENDUKUNG DRIVER",
                            addLabel = "Tambah Pos",
                            bills = state.bills.filter { it.kind == KIND_BILL },
                            onAdd = { actions.onAddBill(KIND_BILL) },
                            onToggle = { vm.togglePaid(it, report) },
                            onDelete = { deleteBill = it }
                        )
                        EmergencyCard(
                            fund = state.balance,
                            target = state.emergencyTarget,
                            progress = state.fundProgress,
                            percent = state.emergencyPercent,
                            onAdd = { actions.onEmergency(false) },
                            onWithdraw = { actions.onEmergency(true) }
                        )
                    }
                }
            }
        }
    }

    spendFor?.let { env ->
        AmountDialog(
            title = "Catat Pemakaian ${env.title}",
            confirmLabel = "Simpan",
            hint = "Terpakai ${formatRupiah(env.spent)} dari ${formatRupiah(env.amount)}.",
            onDismiss = { spendFor = null },
            onConfirm = {
                vm.addEnvelopeSpent(env, it, report)
                spendFor = null
            }
        )
    }
    deleteEnvelope?.let { env ->
        ConfirmDelete("Hapus amplop ${env.title}?", { deleteEnvelope = null }) {
            vm.deleteEnvelope(env.id, report)
            deleteEnvelope = null
        }
    }
    deleteBill?.let { bill ->
        ConfirmDelete("Hapus ${bill.name}?", { deleteBill = null }) {
            vm.deleteBill(bill.id, report)
            deleteBill = null
        }
    }
}

@Composable
private fun ConfirmDelete(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text("Data ini dihapus dari server dan tidak bisa dikembalikan.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Hapus", color = OjolColors.ShiftRed, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = OjolColors.TextVariant) } }
    )
}

@Composable
private fun ReadinessCard(paid: Int, total: Int) {
    OjolCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBox(Icons.Filled.HealthAndSafety, size = 44.dp, radius = 12.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Kesiapan Cicilan Bulan Ini", style = OjolText.TitleMd, color = OjolColors.TextPrimary)
                Text("$paid dari $total pos sudah dibayar", style = OjolText.BodySm, color = OjolColors.TextVariant)
            }
            Text("${paid * PERCENT / total}%", style = OjolText.TitleLg, color = OjolColors.Primary)
        }
    }
}

@Composable
private fun MonthlyTargetCard(
    profit: Long?,
    target: Long,
    progress: Float,
    daysLeft: Int,
    perDay: Long?,
    onEdit: () -> Unit
) {
    OjolCard(padding = 18.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("TARGET CUAN BULAN INI", style = OjolText.LabelMd, color = OjolColors.TextVariant)
                Text(
                    profit?.let { formatRupiah(it) } ?: "-",
                    style = OjolText.HeadlineLg.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary,
                    maxLines = 1
                )
                Text(
                    if (target > 0) "dari ${formatRupiah(target)}" else "Target belum diatur",
                    style = OjolText.BodySm,
                    color = OjolColors.TextVariant
                )
            }
            if (target > 0) {
                Pill("${(progress * PERCENT).toInt()}% Tercapai", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep)
            }
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine(progress = progress, color = OjolColors.Primary)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = OjolColors.TextVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Sisa $daysLeft hari bulan ini", style = OjolText.BodySm, color = OjolColors.TextVariant)
            }
            if (profit != null && target > profit) {
                Text("Kurang ${formatRupiah(target - profit)}", style = OjolText.LabelMd, color = OjolColors.Primary)
            }
        }
        if (perDay != null && perDay > 0) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(OjolColors.GrayBox)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.TwoWheeler,
                    contentDescription = null,
                    tint = OjolColors.Primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "Butuh ${formatRupiah(perDay)} per hari untuk tembus target bulanan.",
                    style = OjolText.BodySm,
                    color = OjolColors.TextPrimary
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SoftButton(text = "Atur Target", onClick = onEdit, fg = OjolColors.TextPrimary)
    }
}

@Composable
private fun EnvelopeSection(
    envelopes: List<EnvelopeDto>,
    onAdd: () -> Unit,
    onSpend: (EnvelopeDto) -> Unit,
    onDelete: (EnvelopeDto) -> Unit
) {
    SectionTitle("Amplop Digital", "Pisahkan cuan harian ke pos yang jelas", "Buat Amplop", onAdd)
    if (envelopes.isEmpty()) {
        Text("Belum ada amplop.", style = OjolText.BodyMd, color = OjolColors.TextVariant)
    }
    envelopes.chunked(GRID_COLUMNS).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pair.forEach { env ->
                EnvelopeCard(env, { onSpend(env) }, { onDelete(env) }, Modifier.weight(1f))
            }
            if (pair.size < GRID_COLUMNS) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold), color = OjolColors.TextPrimary)
            Text(subtitle, style = OjolText.BodySm, color = OjolColors.TextVariant)
        }
        Row(
            Modifier.clickable(onClick = onAction).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Add, null, tint = OjolColors.Primary, modifier = Modifier.size(16.dp))
            Text(action, style = OjolText.LabelMd, color = OjolColors.Primary)
        }
    }
}

@Composable
private fun EnvelopeCard(env: EnvelopeDto, onSpend: () -> Unit, onDelete: () -> Unit, modifier: Modifier) {
    val progress = if (env.amount <= 0) 0f else env.spent.toFloat() / env.amount
    OjolCard(modifier = modifier.clickable(onClick = onSpend), padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBox(
                envelopeIcon(env.icon),
                size = 32.dp,
                radius = 8.dp,
                bg = OjolColors.GrayBox2,
                tint = OjolColors.TextVariant,
                iconSize = 18.dp
            )
            Spacer(Modifier.weight(1f))
            if (env.autoSave) Pill("Otomatis", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep, textSize = 10.sp)
            Icon(
                Icons.Filled.Delete,
                contentDescription = "Hapus amplop ${env.title}",
                tint = OjolColors.TextVariant,
                modifier = Modifier.padding(start = 6.dp).size(20.dp).clickable(onClick = onDelete)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(env.title, style = OjolText.BodySm, color = OjolColors.TextVariant, maxLines = 1)
        Text(
            formatRupiah(env.amount),
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
            color = OjolColors.Primary,
            maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        ProgressLine(progress = progress, color = OjolColors.Primary, height = 6.dp)
        Text(
            "Terpakai ${formatRupiah(env.spent)}",
            style = OjolText.BodySm.copy(fontSize = 11.sp),
            color = OjolColors.TextVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun BillSection(
    title: String,
    addLabel: String,
    bills: List<BillDto>,
    onAdd: () -> Unit,
    onToggle: (BillDto) -> Unit,
    onDelete: (BillDto) -> Unit
) {
    OjolCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = OjolText.LabelMd, color = OjolColors.TextVariant, modifier = Modifier.weight(1f))
            Row(Modifier.clickable(onClick = onAdd).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Add, null, tint = OjolColors.Primary, modifier = Modifier.size(16.dp))
                Text(addLabel, style = OjolText.LabelMd, color = OjolColors.Primary)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (bills.isEmpty()) Text("Belum ada data.", style = OjolText.BodySm, color = OjolColors.TextVariant)
        bills.forEach { bill -> BillRow(bill, { onToggle(bill) }, { onDelete(bill) }) }
    }
}

@Composable
private fun BillRow(bill: BillDto, onToggle: () -> Unit, onDelete: () -> Unit) {
    val day = bill.dueDay()
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBox(
            if (bill.paid) Icons.Filled.CheckCircle else Icons.Filled.Payments,
            size = 36.dp,
            radius = 10.dp,
            bg = OjolColors.Aqua,
            iconSize = 20.dp
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(bill.name, style = OjolText.LabelLg, color = OjolColors.TextPrimary, maxLines = 1)
            val tenor = bill.remainingTenor?.let { " | sisa $it bulan" }.orEmpty()
            Text(
                (day?.let { "Setiap tgl $it" } ?: "Tanpa tanggal") + tenor,
                style = OjolText.BodySm,
                color = OjolColors.TextVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatRupiah(bill.amount), style = OjolText.TitleMd, color = OjolColors.TextPrimary, maxLines = 1)
            Text(
                if (bill.paid) "Lunas, ketuk untuk batalkan" else "Tandai lunas",
                style = OjolText.LabelMd,
                color = OjolColors.Primary,
                modifier = Modifier.clickable(onClick = onToggle).padding(vertical = 2.dp)
            )
        }
        Icon(
            Icons.Filled.Delete,
            contentDescription = "Hapus ${bill.name}",
            tint = OjolColors.TextVariant,
            modifier = Modifier.padding(start = 8.dp).size(20.dp).clickable(onClick = onDelete)
        )
    }
}

@Composable
private fun EmergencyCard(
    fund: Long,
    target: Long,
    progress: Float,
    percent: Int,
    onAdd: () -> Unit,
    onWithdraw: () -> Unit
) {
    OjolCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBox(Icons.Filled.Savings, size = 44.dp, radius = 22.dp, bg = OjolColors.Aqua)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Kas Dana Darurat", style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold))
                Text("Bantalan saat mogok atau sepi order", style = OjolText.BodySm, color = OjolColors.TextVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(OjolColors.GrayBox)
                .padding(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Total Terkumpul", style = OjolText.BodySm, color = OjolColors.TextVariant)
                    Text(
                        formatRupiah(fund),
                        style = OjolText.HeadlineMd.copy(fontWeight = FontWeight.Bold),
                        color = OjolColors.Primary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Target", style = OjolText.BodySm, color = OjolColors.TextVariant)
                    Text(if (target > 0) formatRupiah(target) else "-", style = OjolText.TitleMd)
                }
            }
            Spacer(Modifier.height(8.dp))
            ProgressLine(progress = progress, color = OjolColors.Primary)
            if (percent > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Disisihkan $percent% dari untung bersih.",
                    style = OjolText.BodySm,
                    color = OjolColors.TextVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                text = "Tambah Simpanan",
                onClick = onAdd,
                leadingIcon = Icons.Filled.Add,
                modifier = Modifier.weight(1.3f),
                height = 48.dp
            )
            SoftButton(
                text = "Tarik Dana",
                onClick = onWithdraw,
                modifier = Modifier.weight(1f),
                fg = OjolColors.TextPrimary
            )
        }
    }
}
