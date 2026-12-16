package com.ojolfund.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ojolfund.app.data.DaySummary
import com.ojolfund.app.data.formatDecimal
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.ui.components.AnimatedEmptyState
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.IconBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.components.SoftButton
import com.ojolfund.app.ui.components.growX
import com.ojolfund.app.ui.components.rememberGrow
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.SummaryViewModel

/** Ringkasan Harian: untung bersih, kontribusi platform, dan beban operasional dari GET /transactions/summary. */
@Composable
fun SummaryScreen(
    onBack: () -> Unit,
    onSeeTransactions: () -> Unit,
    vm: SummaryViewModel = viewModel(factory = SummaryViewModel.Factory)
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val day = state.summary

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(
            title = "Ringkasan Harian",
            subtitle = "Laporan Performa & Buku Kas Harian",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            DateSelector(
                label = state.dateLabel,
                isToday = state.isToday,
                canPrev = true,
                canNext = !state.isToday,
                onPrev = vm::previousDay,
                onNext = vm::nextDay
            )

            when {
                state.loading -> SummarySkeleton()
                state.error != null -> ErrorState(message = state.error.orEmpty(), onRetry = vm::retry)
                day == null || day.isEmpty -> AnimatedEmptyState(
                    icon = Icons.Filled.Payments,
                    title = "Belum ada catatan",
                    subtitle = "Belum ada order atau pengeluaran pada ${state.dateLabel}.",
                    modifier = Modifier.fillMaxWidth().testTag("summary_empty")
                )
                else -> SummaryContent(
                    day = day,
                    onShare = { shareText(context, shareMessage(state.dateLabel, day)) },
                    onSeeTransactions = onSeeTransactions
                )
            }
        }
    }
}

@Composable
private fun SummaryContent(day: DaySummary, onShare: () -> Unit, onSeeTransactions: () -> Unit) {
    NetHeroCard(day)

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MiniStat(
            icon = Icons.Filled.CheckCircle,
            label = "Order Selesai",
            value = "${day.orders} Trip",
            note = "pesanan tercatat",
            modifier = Modifier.weight(1f)
        )
        MiniStat(
            icon = Icons.Filled.Payments,
            label = "Rata-rata Bersih",
            value = formatRupiah(day.avgNetPerTrip),
            note = "per trip terselesaikan",
            modifier = Modifier.weight(1f)
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MiniStat(
            icon = Icons.Filled.Percent,
            label = "Komisi Aplikasi",
            value = formatRupiah(day.commission),
            note = formatDecimal(day.commissionPct, 1) + "% dari kotor",
            modifier = Modifier.weight(1f)
        )
        MiniStat(
            icon = Icons.Filled.Receipt,
            label = "Pengeluaran",
            value = "${day.expenseCount} Catatan",
            note = formatRupiah(day.operational) + " total",
            modifier = Modifier.weight(1f)
        )
    }

    if (day.platforms.isNotEmpty()) PlatformCard(day)
    if (day.operational > 0) OperationalCard(day)

    SoftButton(
        text = "Bagikan Rekap Cuan ke Komunitas",
        onClick = onShare,
        leadingIcon = Icons.Filled.Share,
        bg = OjolColors.AquaSoft,
        fg = OjolColors.PrimaryDeep,
        modifier = Modifier.fillMaxWidth().testTag("summary_share")
    )
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onSeeTransactions).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Lihat Semua Transaksi",
            style = OjolText.LabelLg,
            color = OjolColors.Primary
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = OjolColors.Primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SummarySkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.testTag("summary_loading")) {
        ShimmerBox(Modifier.fillMaxWidth().height(180.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShimmerBox(Modifier.weight(1f).height(88.dp))
            ShimmerBox(Modifier.weight(1f).height(88.dp))
        }
        ShimmerBox(Modifier.fillMaxWidth().height(160.dp))
    }
}

private fun shareMessage(dateLabel: String, day: DaySummary): String = "Rekap cuan $dateLabel (OjoLFund)\n" +
    "Untung bersih: ${formatRupiah(day.net)} dari ${day.orders} trip\n" +
    "Kotor ${formatRupiah(day.gross)} • Komisi ${formatRupiah(day.commission)} • " +
    "Operasional ${formatRupiah(day.operational)}"

private fun shareText(context: android.content.Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Bagikan rekap cuan"))
    } catch (_: ActivityNotFoundException) {
        context.toast("Tidak ada aplikasi untuk berbagi")
    }
}

@Composable
private fun DateSelector(
    label: String,
    isToday: Boolean,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    OjolCard(padding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArrowButton(forward = false, enabled = canPrev, onClick = onPrev)
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = OjolColors.Primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(label, style = OjolText.LabelLg, color = OjolColors.TextPrimary, maxLines = 1)
                if (isToday) {
                    Spacer(Modifier.width(6.dp))
                    Pill("Hari Ini", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep)
                }
            }
            ArrowButton(forward = true, enabled = canNext, onClick = onNext)
        }
    }
}

@Composable
private fun ArrowButton(forward: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) OjolColors.GrayBox2 else OjolColors.GrayBox)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (forward) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = if (forward) "Hari berikutnya" else "Hari sebelumnya",
            tint = if (enabled) OjolColors.TextPrimary else OjolColors.TextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun NetHeroCard(day: DaySummary) {
    OjolCard(padding = 18.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "UNTUNG BERSIH RIIL",
                style = OjolText.LabelMd,
                color = OjolColors.TextVariant,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            formatRupiah(day.net),
            style = OjolText.Display,
            color = OjolColors.Primary,
            modifier = Modifier.testTag("summary_net")
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(OjolColors.GrayBox)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EquationPart("Kotor", compact(day.gross), "${day.orders} Order", OjolColors.TextPrimary)
            Text("–", color = OjolColors.TextSecondary)
            EquationPart(
                "Komisi",
                compact(day.commission),
                formatDecimal(day.commissionPct, 1) + "%",
                OjolColors.ExpenseText
            )
            Text("–", color = OjolColors.TextSecondary)
            EquationPart("Operasional", compact(day.operational), "Pengeluaran", OjolColors.ExpenseText)
            Text("=", color = OjolColors.TextSecondary)
            EquationPart("Bersih", compact(day.net), "Kantong", OjolColors.Primary)
        }
    }
}

private fun compact(value: Long): String = "Rp" + (value / 1_000) + "k"

@Composable
private fun EquationPart(title: String, value: String, note: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = OjolText.LabelSm.copy(fontSize = 10.sp), color = color)
        Text(value, style = OjolText.LabelLg, color = color)
        Text(note, style = OjolText.BodySm.copy(fontSize = 10.sp), color = OjolColors.TextVariant)
    }
}

@Composable
private fun MiniStat(
    icon: ImageVector,
    label: String,
    value: String,
    note: String,
    modifier: Modifier = Modifier,
    noteColor: Color = OjolColors.TextVariant
) {
    OjolCard(modifier = modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = OjolText.BodySm, color = OjolColors.TextVariant, modifier = Modifier.weight(1f))
            IconBox(icon, size = 32.dp, radius = 16.dp, iconSize = 18.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(value, style = OjolText.HeadlineMd.copy(fontWeight = FontWeight.Bold), color = OjolColors.TextPrimary)
        Text(note, style = OjolText.LabelSm.copy(fontSize = 11.sp), color = noteColor)
    }
}

@Composable
private fun PlatformCard(day: DaySummary) {
    val colors = listOf(OjolColors.Primary, OjolColors.Emerald, OjolColors.Warning)
    OjolCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Kontribusi Platform Mitra",
                style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            Text("${day.platforms.size} Aplikasi Aktif", style = OjolText.LabelMd, color = OjolColors.TextVariant)
        }
        Spacer(Modifier.height(10.dp))
        val grow = rememberGrow(delayMillis = 200)
        Row(
            Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).growX(grow),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            day.platforms.forEachIndexed { i, p ->
                Box(
                    Modifier
                        .weight(p.sharePct.toFloat().coerceAtLeast(1f))
                        .height(8.dp)
                        .background(colors[i % colors.size])
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            day.platforms.forEach { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(OjolColors.GrayBox)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(OjolColors.GrayBox2),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(p.code, style = OjolText.LabelMd, color = OjolColors.TextVariant)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                        Text(
                            "${p.trips} Trip • ${formatDecimal(p.sharePct, 1)}% share",
                            style = OjolText.BodySm,
                            color = OjolColors.TextVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatRupiah(p.net), style = OjolText.TitleMd, color = OjolColors.Primary)
                        Text("Kotor ${formatRupiah(p.gross)}", style = OjolText.BodySm, color = OjolColors.TextVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun OperationalCard(day: DaySummary) {
    OjolCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.LocalGasStation,
                contentDescription = null,
                tint = OjolColors.ExpenseText,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Beban Operasional",
                style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                color = OjolColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(formatRupiah(-day.operational), style = OjolText.TitleMd, color = OjolColors.ExpenseText)
        }
        Spacer(Modifier.height(8.dp))
        if (day.fuelCost > 0) ExpenseLine("BBM", -day.fuelCost)
        if (day.parkingCost > 0) ExpenseLine("Parkir", -day.parkingCost)
        if (day.otherCost > 0) ExpenseLine("Makan & lainnya", -day.otherCost)
    }
}

@Composable
private fun ExpenseLine(label: String, amount: Long) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = OjolText.BodyMd, color = OjolColors.TextPrimary, modifier = Modifier.weight(1f))
        Text(formatRupiah(amount), style = OjolText.LabelLg, color = OjolColors.TextPrimary)
    }
}
