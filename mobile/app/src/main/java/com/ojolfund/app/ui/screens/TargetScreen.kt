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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.fullDateLabel
import com.ojolfund.app.data.parseIsoMillis
import com.ojolfund.app.data.remote.dto.BillDto
import com.ojolfund.app.data.remote.dto.EnvelopeDto
import com.ojolfund.app.ui.components.AmountDialog
import com.ojolfund.app.ui.components.AmountField
import com.ojolfund.app.ui.components.ChoiceChip
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.FormDialog
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolRefreshBox
import com.ojolfund.app.ui.components.OjolTextField
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.ProgressLine
import com.ojolfund.app.ui.components.SectionHeader
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.components.SoftButton
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.PlanViewModel
import com.ojolfund.app.viewmodel.SaveResult

private enum class PlanDialog { NONE, TARGETS, DEPOSIT, WITHDRAW, ENVELOPE, BILL }

private val DATE_FORMAT = Regex("""\d{4}-\d{2}-\d{2}""")

/** Target bulanan, dana darurat, amplop anggaran, dan cicilan/tagihan, semuanya dari API. */
@Composable
fun TargetScreen(vm: PlanViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var dialog by remember { mutableStateOf(PlanDialog.NONE) }
    var spentFor by remember { mutableStateOf<EnvelopeDto?>(null) }
    LaunchedEffect(Unit) { vm.load() }

    val report: (SaveResult) -> Unit = { result ->
        if (result is SaveResult.Failure) context.toast(result.message)
    }
    val close: (SaveResult) -> Unit = { result ->
        report(result)
        if (result is SaveResult.Success) dialog = PlanDialog.NONE
    }

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(title = "Target & Pos Keuangan", subtitle = "Target bulanan, amplop, dan cicilan", onBack = onBack)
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
                        ShimmerBox(Modifier.fillMaxWidth().height(130.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(130.dp))
                    }
                    state.error != null && !state.loaded -> ErrorState(state.error.orEmpty(), onRetry = vm::load)
                    else -> {
                        state.error?.let { ErrorState(it, onRetry = vm::load) }
                        TargetCard(
                            target = state.monthlyTarget,
                            profit = state.monthProfit,
                            progress = state.targetProgress,
                            onEdit = { dialog = PlanDialog.TARGETS }
                        )
                        FundCard(
                            balance = state.balance,
                            target = state.emergencyTarget,
                            progress = state.fundProgress,
                            onDeposit = { dialog = PlanDialog.DEPOSIT },
                            onWithdraw = { dialog = PlanDialog.WITHDRAW }
                        )
                        SectionHeader("Amplop Anggaran", action = "Tambah", onAction = { dialog = PlanDialog.ENVELOPE })
                        EnvelopeList(
                            envelopes = state.envelopes,
                            onAddSpent = { spentFor = it },
                            onDelete = { vm.deleteEnvelope(it, report) }
                        )
                        SectionHeader("Cicilan & Tagihan", action = "Tambah", onAction = { dialog = PlanDialog.BILL })
                        BillList(
                            bills = state.bills,
                            onTogglePaid = { vm.togglePaid(it, report) },
                            onDelete = { vm.deleteBill(it, report) }
                        )
                    }
                }
            }
        }
    }

    when (dialog) {
        PlanDialog.NONE -> Unit
        PlanDialog.TARGETS -> TargetsDialog(
            monthly = state.monthlyTarget,
            emergency = state.emergencyTarget,
            saving = state.saving,
            onDismiss = { dialog = PlanDialog.NONE },
            onSave = { monthly, emergency -> vm.saveTargets(monthly, emergency, close) }
        )
        PlanDialog.DEPOSIT -> AmountDialog(
            title = "Setor ke Dana Darurat",
            confirmLabel = "Setor",
            onDismiss = { dialog = PlanDialog.NONE },
            onConfirm = { if (it > 0) vm.moveSavings(it, close) }
        )
        PlanDialog.WITHDRAW -> AmountDialog(
            title = "Tarik dari Dana Darurat",
            confirmLabel = "Tarik",
            hint = "Saldo saat ini ${formatRupiah(state.balance)}",
            onDismiss = { dialog = PlanDialog.NONE },
            onConfirm = { if (it > 0) vm.moveSavings(-it, close) }
        )
        PlanDialog.ENVELOPE -> EnvelopeDialog(
            saving = state.saving,
            onDismiss = { dialog = PlanDialog.NONE },
            onSave = { title, amount -> vm.addEnvelope(title, amount, close) }
        )
        PlanDialog.BILL -> BillDialog(
            saving = state.saving,
            onDismiss = { dialog = PlanDialog.NONE },
            onSave = { kind, name, amount, due -> vm.addBill(kind, name, amount, due, close) }
        )
    }
    spentFor?.let { envelope ->
        AmountDialog(
            title = "Pemakaian ${envelope.title}",
            confirmLabel = "Tambah",
            hint = "Terpakai ${formatRupiah(envelope.spent)} dari ${formatRupiah(envelope.amount)}",
            onDismiss = { spentFor = null },
            onConfirm = {
                if (it > 0) {
                    vm.addEnvelopeSpent(envelope, it, report)
                    spentFor = null
                }
            }
        )
    }
}

@Composable
private fun TargetCard(target: Long, profit: Long?, progress: Float, onEdit: () -> Unit) {
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Target Laba Bulan Ini",
                style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (target > 0) "Ubah" else "Atur",
                style = OjolText.LabelLg,
                color = OjolColors.Primary,
                modifier = Modifier.clickable(onClick = onEdit).padding(vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        if (target <= 0) {
            Text(
                "Belum ada target. Atur target laba bulanan untuk memantau progres.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant
            )
        } else {
            Text(
                profit?.let { formatRupiah(it) } ?: "-",
                style = OjolText.HeadlineLg,
                color = OjolColors.Primary
            )
            Text("dari target ${formatRupiah(target)}", style = OjolText.BodyMd, color = OjolColors.TextVariant)
            Spacer(Modifier.height(10.dp))
            ProgressLine(progress = progress, color = OjolColors.Primary)
            Spacer(Modifier.height(4.dp))
            Text("${(progress * 100).toInt()}% tercapai", style = OjolText.BodySm, color = OjolColors.TextVariant)
        }
    }
}

@Composable
private fun FundCard(balance: Long, target: Long, progress: Float, onDeposit: () -> Unit, onWithdraw: () -> Unit) {
    OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
        Text(
            "Dana Darurat",
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
            color = OjolColors.TextPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(formatRupiah(balance), style = OjolText.HeadlineLg, color = OjolColors.PrimaryDeep)
        if (target > 0) {
            Text("dari target ${formatRupiah(target)}", style = OjolText.BodyMd, color = OjolColors.TextVariant)
            Spacer(Modifier.height(10.dp))
            ProgressLine(progress = progress, color = OjolColors.PrimaryDeep)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton(text = "Setor", onClick = onDeposit, modifier = Modifier.weight(1f))
            SoftButton(
                text = "Tarik",
                onClick = onWithdraw,
                modifier = Modifier.weight(1f),
                fg = OjolColors.TextVariant
            )
        }
    }
}

@Composable
private fun EnvelopeList(envelopes: List<EnvelopeDto>, onAddSpent: (EnvelopeDto) -> Unit, onDelete: (String) -> Unit) {
    OjolCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
        if (envelopes.isEmpty()) {
            Text(
                "Belum ada amplop. Buat amplop untuk BBM, makan, atau servis.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        envelopes.forEach { env ->
            val progress = if (env.amount > 0) env.spent.toFloat() / env.amount else 0f
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        env.title,
                        style = OjolText.TitleMd,
                        color = OjolColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "+ Pakai",
                        style = OjolText.LabelLg,
                        color = OjolColors.Primary,
                        modifier = Modifier.clickable { onAddSpent(env) }.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Hapus ${env.title}",
                        tint = OjolColors.TextSecondary,
                        modifier = Modifier.size(22.dp).clickable { onDelete(env.id) }
                    )
                }
                Text(
                    "${formatRupiah(env.spent)} dari ${formatRupiah(env.amount)}",
                    style = OjolText.BodySm,
                    color = if (progress > 1f) OjolColors.ExpenseText else OjolColors.TextVariant
                )
                Spacer(Modifier.height(6.dp))
                ProgressLine(
                    progress = progress,
                    color = if (progress > 1f) OjolColors.ExpenseText else OjolColors.Primary
                )
            }
        }
    }
}

@Composable
private fun BillList(bills: List<BillDto>, onTogglePaid: (BillDto) -> Unit, onDelete: (String) -> Unit) {
    OjolCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
        if (bills.isEmpty()) {
            Text(
                "Belum ada cicilan atau tagihan.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        bills.forEach { bill ->
            val due = bill.dueDate?.let { parseIsoMillis("${it}T00:00:00") }?.let { fullDateLabel(it) }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(bill.name, style = OjolText.TitleMd, color = OjolColors.TextPrimary)
                    Text(
                        listOfNotNull(
                            formatRupiah(bill.amount),
                            if (bill.kind == "leasing") "Cicilan" else "Tagihan",
                            due?.let { "Jatuh tempo $it" }
                        ).joinToString(" • "),
                        style = OjolText.BodySm,
                        color = OjolColors.TextVariant
                    )
                }
                Pill(
                    if (bill.paid) "Lunas" else "Belum",
                    bg = if (bill.paid) OjolColors.Aqua else OjolColors.WarningBg,
                    fg = if (bill.paid) OjolColors.PrimaryDeep else OjolColors.MaximText,
                    textSize = 10.sp,
                    modifier = Modifier.clickable { onTogglePaid(bill) }
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Hapus ${bill.name}",
                    tint = OjolColors.TextSecondary,
                    modifier = Modifier.size(22.dp).clickable { onDelete(bill.id) }
                )
            }
        }
    }
}

@Composable
private fun TargetsDialog(
    monthly: Long,
    emergency: Long,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (monthly: Long, emergency: Long) -> Unit
) {
    var monthlyValue by remember { mutableLongStateOf(monthly) }
    var emergencyValue by remember { mutableLongStateOf(emergency) }
    FormDialog(
        title = "Atur Target",
        confirmLabel = "Simpan",
        saving = saving,
        onDismiss = onDismiss,
        onConfirm = { onSave(monthlyValue, emergencyValue) }
    ) {
        Text("Target laba bulanan", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
        AmountField(value = monthlyValue, onValueChange = { monthlyValue = it })
        Text("Target dana darurat", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
        AmountField(value = emergencyValue, onValueChange = { emergencyValue = it })
    }
}

@Composable
private fun EnvelopeDialog(saving: Boolean, onDismiss: () -> Unit, onSave: (title: String, amount: Long) -> Unit) {
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    FormDialog(
        title = "Tambah Amplop",
        confirmLabel = "Simpan",
        saving = saving,
        onDismiss = onDismiss,
        onConfirm = {
            error = if (title.isBlank()) "Nama amplop wajib diisi" else null
            if (error == null) onSave(title, amount)
        }
    ) {
        OjolTextField(
            label = "Nama amplop",
            value = title,
            onValueChange = { title = it.take(100) },
            placeholder = "Bensin mingguan",
            error = error,
            capitalization = KeyboardCapitalization.Sentences
        )
        Text("Anggaran", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
        AmountField(value = amount, onValueChange = { amount = it })
    }
}

@Composable
private fun BillDialog(
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (kind: String, name: String, amount: Long, dueDate: String?) -> Unit
) {
    var leasing by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableLongStateOf(0L) }
    var due by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var dueError by remember { mutableStateOf<String?>(null) }
    FormDialog(
        title = "Tambah Cicilan atau Tagihan",
        confirmLabel = "Simpan",
        saving = saving,
        onDismiss = onDismiss,
        onConfirm = {
            nameError = if (name.isBlank()) "Nama wajib diisi" else null
            amountError = if (amount < 1) "Nominal minimal Rp1" else null
            dueError = if (due.isNotBlank() && !DATE_FORMAT.matches(due)) "Format tanggal: 2027-01-31" else null
            if (nameError == null && amountError == null && dueError == null) {
                onSave(if (leasing) "leasing" else "bill", name, amount, due.ifBlank { null })
            }
        }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(text = "Cicilan", selected = leasing, onClick = { leasing = true })
            ChoiceChip(text = "Tagihan", selected = !leasing, onClick = { leasing = false })
        }
        OjolTextField(
            label = "Nama",
            value = name,
            onValueChange = { name = it.take(100) },
            placeholder = "Cicilan motor",
            error = nameError,
            capitalization = KeyboardCapitalization.Sentences
        )
        Text("Nominal", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
        AmountField(value = amount, onValueChange = { amount = it })
        amountError?.let { Text(it, style = OjolText.BodySm, color = OjolColors.ExpenseText) }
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
