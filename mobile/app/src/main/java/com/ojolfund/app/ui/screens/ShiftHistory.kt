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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.data.ShiftPeriod
import com.ojolfund.app.data.formatDuration
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.matches
import com.ojolfund.app.data.monthLabel
import com.ojolfund.app.data.parseIsoMillis
import com.ojolfund.app.data.platformLabel
import com.ojolfund.app.data.remote.dto.ShiftDto
import com.ojolfund.app.data.shiftClockRange
import com.ojolfund.app.data.shiftMonthSummary
import com.ojolfund.app.data.shortDateLabel
import com.ojolfund.app.data.wibMonthKey
import com.ojolfund.app.ui.components.ChipChoices
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.EmptyCard
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.ShiftViewModel
import com.ojolfund.app.viewmodel.VehicleViewModel

private val PERIOD_LABELS = linkedMapOf(
    "Semua" to ShiftPeriod.ALL,
    "Minggu Ini" to ShiftPeriod.THIS_WEEK,
    "Pagi/Siang" to ShiftPeriod.DAYTIME,
    "Malam" to ShiftPeriod.NIGHT
)

/** Riwayat shift selesai: ringkasan bulan ini, filter periode, dan daftar yang bisa dibuka ke detail. */
@Composable
fun ShiftHistoryScreen(vm: ShiftViewModel, onBack: () -> Unit, onDetail: (String) -> Unit, onStart: () -> Unit) {
    val state by vm.state.collectAsState()
    var filter by remember { mutableStateOf("Semua") }
    LaunchedEffect(Unit) { vm.load() }
    val now = System.currentTimeMillis()
    val summary = shiftMonthSummary(state.history, wibMonthKey(now))
    val period = PERIOD_LABELS.getValue(filter)
    val shown = state.history.filter { it.matches(period, now) }

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(title = "Riwayat Shift", subtitle = "Rekap narik kamu", onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                state.loading -> ShimmerBox(Modifier.fillMaxWidth().height(160.dp))
                state.error != null -> ErrorState(message = state.error.orEmpty(), onRetry = vm::load)
                state.history.isEmpty() -> EmptyCard(
                    icon = Icons.Filled.Schedule,
                    title = "Belum Pernah Mulai Shift",
                    subtitle = "Shift yang sudah selesai tampil di sini lengkap dengan untung bersih dan jam narik.",
                    primaryText = "Mulai Shift Pertama",
                    onPrimary = onStart
                )
                else -> {
                    SummaryCard(monthLabel(now), summary.net, summary.hours, summary.orders, summary.perHour)
                    ChipChoices(options = PERIOD_LABELS.keys.toList(), selected = filter, onSelect = { filter = it })
                    if (shown.isEmpty()) {
                        Text("Tidak ada shift di filter ini.", style = OjolText.BodyMd, color = OjolColors.TextVariant)
                    }
                    shown.forEach { ShiftHistoryItem(it, onClick = { onDetail(it.id) }) }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(month: String, net: Long, hours: Long, orders: Int, perHour: Long) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(OjolColors.PrimaryDeep)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("Total Bersih Bulan Ini ($month)", style = OjolText.BodyMd, color = OjolColors.Aqua)
            Text(
                formatRupiah(net),
                style = OjolText.Display.copy(fontSize = 34.sp),
                color = Color.White,
                maxLines = 1
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryMini("Jam Narik", "$hours jam", Modifier.weight(1f))
            SummaryMini("Total Order", "$orders", Modifier.weight(1f))
            SummaryMini("Rata-rata / Jam", formatRupiah(perHour), Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryMini(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(10.dp)
    ) {
        Text(label, style = OjolText.LabelSm.copy(fontSize = 11.sp), color = OjolColors.Aqua, maxLines = 1)
        Text(
            value,
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun ShiftHistoryItem(shift: ShiftDto, onClick: () -> Unit) {
    val started = parseIsoMillis(shift.startedAt)
    OjolCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        padding = 14.dp
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    started?.let { shortDateLabel(it) } ?: "-",
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
                Text(shiftClockRange(shift), style = OjolText.BodySm, color = OjolColors.TextVariant)
                Text(
                    "${shift.orderCount} Order  |  ${formatDuration(shift.durationSeconds)}" +
                        (shift.distanceKm?.let { "  |  $it km" } ?: ""),
                    style = OjolText.BodySm,
                    color = OjolColors.TextVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatRupiah(shift.profit),
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.PrimaryDeep
                )
                Text("Detail", style = OjolText.LabelMd, color = OjolColors.Primary)
            }
        }
    }
}

/** Detail satu shift: untung bersih, rincian, kendaraan, dan catatan transaksi yang bertanda shift ini. */
@Composable
fun ShiftDetailScreen(vm: ShiftViewModel, vehicleVm: VehicleViewModel, shiftId: String, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val vehicles by vehicleVm.state.collectAsState()
    LaunchedEffect(shiftId) {
        vm.load()
        vehicleVm.load()
        vm.loadDetail(shiftId)
    }
    val shift = state.history.firstOrNull { it.id == shiftId } ?: state.activeTotals?.takeIf { it.id == shiftId }
    val vehicle = vehicles.vehicles.firstOrNull { it.id == shift?.vehicleId }
    val started = shift?.let { parseIsoMillis(it.startedAt) }

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(
            title = "Detail Shift",
            subtitle = started?.let { shortDateLabel(it) },
            onBack = onBack,
            trailing = {
                if (shift != null) {
                    val done = !shift.isActive
                    Pill(
                        if (done) "Selesai" else "Berjalan",
                        bg = OjolColors.Aqua,
                        fg = OjolColors.PrimaryDeep,
                        textSize = 11.sp
                    )
                }
            }
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (shift == null) {
                if (state.loading) {
                    ShimmerBox(Modifier.fillMaxWidth().height(160.dp))
                } else {
                    Text("Shift tidak ditemukan.", style = OjolText.BodyMd, color = OjolColors.TextVariant)
                }
            } else {
                OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
                    Text("Untung Bersih", style = OjolText.BodyMd, color = OjolColors.TextVariant)
                    Text(
                        formatRupiah(shift.profit),
                        style = OjolText.Display.copy(fontSize = 34.sp),
                        color = OjolColors.Primary,
                        maxLines = 1
                    )
                    Text(
                        "${shiftClockRange(shift)}  |  ${formatDuration(shift.durationSeconds)}",
                        style = OjolText.BodySm,
                        color = OjolColors.TextVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    DetailLine("Pendapatan Kotor", formatRupiah(shift.incomeGross))
                    DetailLine("Potongan Platform", "-" + formatRupiah(shift.commissionTotal))
                    DetailLine("Pengeluaran", "-" + formatRupiah(shift.expenseTotal))
                    DetailLine("Total Order", "${shift.orderCount}")
                    shift.distanceKm?.let { DetailLine("Jarak Tempuh", "$it km") }
                    if (shift.startCapital > 0) DetailLine("Modal Awal", formatRupiah(shift.startCapital))
                    shift.activePlatforms.orEmpty().takeIf { it.isNotEmpty() }?.let { list ->
                        DetailLine("Platform", list.joinToString(", ") { platformLabel(it) })
                    }
                }
                OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), padding = 14.dp) {
                    Text("Kendaraan", style = OjolText.LabelLg, color = OjolColors.TextVariant)
                    Text(
                        vehicle?.name ?: "-",
                        style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                        color = OjolColors.TextPrimary
                    )
                    shift.startOdometerKm?.let {
                        Text("Odo awal $it km", style = OjolText.BodySm, color = OjolColors.TextVariant)
                    }
                    shift.endOdometerKm?.let {
                        Text("Odo akhir $it km", style = OjolText.BodySm, color = OjolColors.TextVariant)
                    }
                }
                Text(
                    "Catatan Transaksi Shift",
                    style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary
                )
                OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), padding = 14.dp) {
                    when {
                        state.detailLoading -> ShimmerBox(Modifier.fillMaxWidth().height(60.dp))
                        state.detailTransactions.isEmpty() -> Text(
                            "Belum ada transaksi yang ditandai ke shift ini.",
                            style = OjolText.BodyMd,
                            color = OjolColors.TextVariant
                        )
                        else -> state.detailTransactions.forEachIndexed { i, tx ->
                            ShiftActivityRow(tx)
                            if (i < state.detailTransactions.lastIndex) Spacer(Modifier.height(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = OjolText.BodyMd, color = OjolColors.TextVariant)
        Spacer(Modifier.width(8.dp))
        Text(value, style = OjolText.TitleMd, color = OjolColors.TextPrimary, maxLines = 1)
    }
}
