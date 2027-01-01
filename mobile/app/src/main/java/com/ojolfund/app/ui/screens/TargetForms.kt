package com.ojolfund.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Savings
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ojolfund.app.data.WORK_DAYS_PER_MONTH
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.nextDueDate
import com.ojolfund.app.data.parseIsoMillis
import com.ojolfund.app.data.remote.dto.BillBody
import com.ojolfund.app.data.remote.dto.EnvelopeBody
import com.ojolfund.app.data.remote.dto.PlanBody
import com.ojolfund.app.data.shortDateLabel
import com.ojolfund.app.data.suggestedDailyTarget
import com.ojolfund.app.ui.components.ChipChoices
import com.ojolfund.app.ui.components.FormField
import com.ojolfund.app.ui.components.FormScaffold
import com.ojolfund.app.ui.components.FormSection
import com.ojolfund.app.ui.components.HintBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.RupiahField
import com.ojolfund.app.ui.components.SegmentedTabs
import com.ojolfund.app.ui.components.ToggleRow
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.PlanViewModel
import com.ojolfund.app.viewmodel.SaveResult

private const val JUTA = 1_000_000L
private val MONTHLY_CHIPS = listOf(5L * JUTA, 6_500_000L, 8L * JUTA)
private val EMERGENCY_PERCENTS = listOf(5, 10, 15, 20)
private val ONBOARDING_DAILY = listOf(150_000L, 250_000L, 350_000L)
private val ONBOARDING_PERCENTS = listOf(0, 5, 10, 15)
private val DEPOSIT_CHIPS = listOf(20_000L, 50_000L, 100_000L)
private const val MAX_TITLE = 40
private const val MAX_TENOR_DIGITS = 3
private const val MAX_DAY = 31
private const val REMIND_DAYS = 3

private fun juta(value: Long): String = when {
    value % JUTA == 0L -> "${value / JUTA} Juta"
    else -> "${value / JUTA},${(value % JUTA) / 100_000} Juta"
}

private fun percentLabel(value: Int) = "$value%"

/** Atur target: target bulanan (dengan estimasi harian), target dana darurat, dan persen sisihan. */
@Composable
fun EditTargetScreen(vm: PlanViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    var monthly by remember(state.loaded) { mutableLongStateOf(state.monthlyTarget) }
    var daily by remember(state.loaded) { mutableLongStateOf(state.dailyTarget) }
    var dailyEdited by remember(state.loaded) { mutableStateOf(state.dailyTarget > 0) }
    var emergency by remember(state.loaded) { mutableLongStateOf(state.emergencyTarget) }
    var percent by remember(state.loaded) { mutableStateOf(state.emergencyPercent) }
    var submitted by remember { mutableStateOf(false) }
    val monthlyError = if (submitted && monthly <= 0) "Isi target lebih dari nol" else null
    val shownDaily = if (dailyEdited) daily else suggestedDailyTarget(monthly)

    FormScaffold(
        title = "Atur Target",
        subtitle = "Target cuan dan dana darurat",
        onBack = onBack,
        buttonText = "Simpan Target",
        buttonIcon = Icons.Filled.Check,
        busy = state.saving,
        onSubmit = {
            submitted = true
            if (monthly > 0) {
                vm.saveTargets(PlanBody(monthly, emergency, shownDaily, percent)) { result ->
                    if (result is SaveResult.Failure) context.toast(result.message) else onBack()
                }
            }
        }
    ) {
        FormSection(title = "Target Cuan Bulanan") {
            RupiahField(
                label = "Target Bersih per Bulan",
                value = monthly,
                onValueChange = { monthly = it },
                error = monthlyError
            )
            ChipChoices(
                options = MONTHLY_CHIPS.map { juta(it) },
                selected = MONTHLY_CHIPS.firstOrNull { it == monthly }?.let { juta(it) },
                onSelect = { label -> monthly = MONTHLY_CHIPS.first { juta(it) == label } }
            )
            RupiahField(
                label = "Target Harian (estimasi bulanan / $WORK_DAYS_PER_MONTH hari)",
                value = shownDaily,
                onValueChange = {
                    daily = it
                    dailyEdited = true
                }
            )
        }
        FormSection(title = "Dana Darurat", icon = Icons.Filled.Savings) {
            RupiahField(label = "Target Dana Darurat", value = emergency, onValueChange = { emergency = it })
            Text("Sisihkan dari untung bersih", style = OjolText.LabelLg, color = OjolColors.TextVariant)
            ChipChoices(
                options = EMERGENCY_PERCENTS.map(::percentLabel),
                selected = percentLabel(percent).takeIf { percent in EMERGENCY_PERCENTS },
                onSelect = { percent = it.removeSuffix("%").toInt() }
            )
        }
    }
}

/** Buat amplop baru: ikon, nama, target bulanan, saldo awal, dan sakelar auto-save. */
@Composable
fun EnvelopeFormScreen(vm: PlanViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var icon by remember { mutableStateOf(ICON_OPTIONS.first().second) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableLongStateOf(0L) }
    var opening by remember { mutableLongStateOf(0L) }
    var auto by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    val titleError = if (submitted && title.isBlank()) "Nama amplop wajib diisi" else null
    val amountError = if (submitted && amount <= 0) "Isi target lebih dari nol" else null

    FormScaffold(
        title = "Buat Amplop Baru",
        onBack = onBack,
        buttonText = "Simpan Amplop",
        buttonIcon = Icons.Filled.Check,
        busy = state.saving,
        onSubmit = {
            submitted = true
            if (title.isNotBlank() && amount > 0) {
                val body = EnvelopeBody(title.trim(), amount, 0, null, icon, opening, auto)
                vm.saveEnvelope(null, body) { result ->
                    if (result is SaveResult.Failure) context.toast(result.message) else onBack()
                }
            }
        }
    ) {
        FormSection(title = "Ikon Amplop") {
            ChipChoices(
                options = ICON_OPTIONS.map { it.first },
                selected = ICON_OPTIONS.firstOrNull { it.second == icon }?.first,
                onSelect = { label -> icon = ICON_OPTIONS.first { it.first == label }.second }
            )
        }
        FormSection(title = "Detail Amplop") {
            FormField(
                label = "Nama Amplop",
                value = title,
                onValueChange = { title = it.take(MAX_TITLE) },
                placeholder = "Contoh: Servis Rutin",
                error = titleError
            )
            RupiahField(label = "Target Bulanan", value = amount, onValueChange = { amount = it }, error = amountError)
            RupiahField(label = "Saldo Awal", value = opening, onValueChange = { opening = it })
        }
        FormSection {
            ToggleRow(
                title = "Sisihkan Otomatis",
                subtitle = "Tandai amplop ini untuk disisihkan dari cuan harian",
                checked = auto,
                onChange = { auto = it }
            )
        }
    }
}

private val ICON_OPTIONS = listOf(
    "BBM" to "bbm",
    "Servis" to "servis",
    "Makan" to "makan",
    "Rumah" to "rumah",
    "Pulsa" to "pulsa",
    "Lainnya" to "lainnya"
)

/** Tambah cicilan atau tagihan: tab jenis, nama, nominal, tanggal jatuh tempo bulanan, sisa tenor, pengingat. */
@Composable
fun BillFormScreen(vm: PlanViewModel, initialKind: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var tab by remember { mutableStateOf(if (initialKind == "bill") 1 else 0) }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableLongStateOf(0L) }
    var day by remember { mutableStateOf("") }
    var tenor by remember { mutableStateOf("") }
    var remind by remember { mutableStateOf(true) }
    var submitted by remember { mutableStateOf(false) }
    val dayValue = day.toIntOrNull()
    val nameError = if (submitted && name.isBlank()) "Nama wajib diisi" else null
    val amountError = if (submitted && amount <= 0) "Isi nominal lebih dari nol" else null
    val dayError = if (submitted && dayValue !in 1..MAX_DAY) "Isi tanggal 1 sampai $MAX_DAY" else null

    FormScaffold(
        title = if (tab == 0) "Tambah Cicilan" else "Tambah Tagihan",
        onBack = onBack,
        buttonText = "Simpan",
        buttonIcon = Icons.Filled.Check,
        busy = state.saving,
        onSubmit = {
            submitted = true
            if (name.isNotBlank() && amount > 0 && dayValue in 1..MAX_DAY) {
                val body = BillBody(
                    kind = if (tab == 0) "leasing" else "bill",
                    name = name.trim(),
                    amount = amount,
                    dueDate = nextDueDate(dayValue ?: 1, System.currentTimeMillis()),
                    paid = false,
                    remainingTenor = if (tab == 0) tenor.toIntOrNull() else null,
                    remindDaysBefore = if (remind) REMIND_DAYS else 0
                )
                vm.saveBill(null, body) { result ->
                    if (result is SaveResult.Failure) context.toast(result.message) else onBack()
                }
            }
        }
    ) {
        SegmentedTabs(listOf("Cicilan", "Tagihan"), tab, { tab = it })
        FormSection(title = "Detail") {
            FormField(
                label = if (tab == 0) "Nama Cicilan" else "Nama Tagihan",
                value = name,
                onValueChange = { name = it.take(MAX_TITLE) },
                placeholder = if (tab == 0) "Contoh: Cicilan Motor" else "Contoh: Paket Data",
                error = nameError
            )
            RupiahField(
                label = "Nominal per Bulan",
                value = amount,
                onValueChange = { amount = it },
                error = amountError
            )
            FormField(
                label = "Jatuh Tempo (Setiap tgl)",
                value = day,
                onValueChange = { day = it.filter(Char::isDigit).take(2) },
                keyboardType = KeyboardType.Number,
                placeholder = "5",
                error = dayError
            )
            if (tab == 0) {
                FormField(
                    label = "Sisa Tenor",
                    value = tenor,
                    onValueChange = { tenor = it.filter(Char::isDigit).take(MAX_TENOR_DIGITS) },
                    suffix = "bulan",
                    keyboardType = KeyboardType.Number
                )
            }
        }
        FormSection {
            ToggleRow(
                title = "Ingatkan H-$REMIND_DAYS",
                subtitle = "Disimpan di server sebagai $REMIND_DAYS hari sebelum jatuh tempo",
                checked = remind,
                onChange = { remind = it }
            )
        }
    }
}

/** Dana darurat: saldo, setor atau tarik dengan nominal cepat, catatan, dan riwayat mutasi dari server. */
@Composable
fun EmergencyFundScreen(vm: PlanViewModel, startWithdraw: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.load() }
    var tab by remember { mutableStateOf(if (startWithdraw) 1 else 0) }
    var amount by remember { mutableLongStateOf(0L) }
    var note by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    val withdraw = tab == 1
    val error = when {
        !submitted -> null
        amount <= 0 -> "Isi nominal lebih dari nol"
        withdraw && amount > state.balance -> "Melebihi saldo ${formatRupiah(state.balance)}"
        else -> null
    }

    FormScaffold(
        title = "Dana Darurat",
        subtitle = "Setor dan tarik kapan saja",
        onBack = onBack,
        buttonText = if (withdraw) "Tarik Dana" else "Setor Dana",
        buttonIcon = Icons.Filled.Check,
        busy = state.saving,
        onSubmit = {
            submitted = true
            if (amount > 0 && !(withdraw && amount > state.balance)) {
                vm.moveSavings(if (withdraw) -amount else amount, note) { result ->
                    if (result is SaveResult.Failure) {
                        context.toast(result.message)
                    } else {
                        amount = 0
                        note = ""
                        submitted = false
                    }
                }
            }
        }
    ) {
        OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 18.dp) {
            Text("Saldo Dana Darurat", style = OjolText.BodyMd, color = OjolColors.TextVariant)
            Text(
                formatRupiah(state.balance),
                style = OjolText.Display.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.Primary,
                maxLines = 1
            )
            if (state.emergencyTarget > 0) {
                Text(
                    "Target ${formatRupiah(state.emergencyTarget)}",
                    style = OjolText.BodySm,
                    color = OjolColors.TextVariant
                )
            }
        }
        SegmentedTabs(listOf("Setor", "Tarik"), tab, { tab = it })
        FormSection {
            RupiahField(label = "Nominal", value = amount, onValueChange = { amount = it }, error = error)
            if (!withdraw) {
                ChipChoices(
                    options = DEPOSIT_CHIPS.map { "+" + formatRupiah(it) },
                    selected = null,
                    onSelect = { label -> amount += DEPOSIT_CHIPS.first { "+" + formatRupiah(it) == label } }
                )
            }
            FormField(label = "Catatan (opsional)", value = note, onValueChange = { note = it.take(MAX_TITLE * 2) })
        }
        Text(
            "Riwayat Mutasi",
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
            color = OjolColors.TextPrimary
        )
        OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), padding = 14.dp) {
            if (state.savingEntries.isEmpty()) {
                Text("Belum ada mutasi.", style = OjolText.BodyMd, color = OjolColors.TextVariant)
            }
            state.savingEntries.forEach { entry ->
                val date = entry.occurredAt?.let { parseIsoMillis(it) }?.let { shortDateLabel(it) }.orEmpty()
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (entry.amount >= 0) "Setoran" else "Penarikan",
                            style = OjolText.LabelLg,
                            color = OjolColors.TextPrimary
                        )
                        Text(
                            listOf(date, entry.notes.orEmpty()).filter { it.isNotBlank() }.joinToString(" | "),
                            style = OjolText.BodySm,
                            color = OjolColors.TextVariant
                        )
                    }
                    Text(
                        formatRupiah(entry.amount, withSign = true),
                        style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                        color = if (entry.amount >= 0) OjolColors.PrimaryDeep else OjolColors.Expense
                    )
                }
            }
        }
    }
}

/** Onboarding langkah 2: target harian dan persen dana darurat; bulanan dihitung dari harian. */
@Composable
fun OnboardingTargetScreen(vm: PlanViewModel, onDone: () -> Unit, onBack: () -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var daily by remember { mutableLongStateOf(ONBOARDING_DAILY[1]) }
    var percent by remember { mutableStateOf(5) }

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        OnboardingTop(step = 2, onSkip = onSkip, onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Berapa target harianmu?",
                style = OjolText.HeadlineMd.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.TextPrimary
            )
            Text(
                "Dipakai untuk progres di layar Shift dan Target. Bisa diubah kapan saja.",
                style = OjolText.BodyMd,
                color = OjolColors.TextVariant
            )
            FormSection(title = "Target Cuan Bersih per Hari") {
                RupiahField(label = "Target Harian", value = daily, onValueChange = { daily = it })
                ChipChoices(
                    options = ONBOARDING_DAILY.map { formatRupiah(it) },
                    selected = formatRupiah(daily).takeIf { daily in ONBOARDING_DAILY },
                    onSelect = { label -> daily = ONBOARDING_DAILY.first { formatRupiah(it) == label } }
                )
            }
            FormSection(title = "Sisihkan untuk Dana Darurat") {
                ChipChoices(
                    options = ONBOARDING_PERCENTS.map(::percentLabel),
                    selected = percentLabel(percent),
                    onSelect = { percent = it.removeSuffix("%").toInt() }
                )
            }
            HintBox {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Info, null, tint = OjolColors.PrimaryDeep, modifier = Modifier.size(20.dp))
                    Text(
                        "Target bulanan otomatis ${formatRupiah(daily * WORK_DAYS_PER_MONTH)} " +
                            "($WORK_DAYS_PER_MONTH hari kerja).",
                        style = OjolText.BodySm,
                        color = OjolColors.PrimaryDeep
                    )
                }
            }
        }
        Column(Modifier.padding(16.dp)) {
            PrimaryButton(
                text = "Mulai Pakai OjolFund",
                leadingIcon = Icons.Filled.Check,
                loading = state.saving,
                onClick = {
                    val body = PlanBody(daily * WORK_DAYS_PER_MONTH, state.emergencyTarget, daily, percent)
                    vm.saveTargets(body) { result ->
                        if (result is SaveResult.Failure) context.toast(result.message) else onDone()
                    }
                }
            )
        }
    }
}
