package com.ojolfund.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.data.SEARCH_DEBOUNCE_MS
import com.ojolfund.app.data.SampleData
import com.ojolfund.app.data.TagKind
import com.ojolfund.app.data.Transaction
import com.ojolfund.app.data.TypeFilter
import com.ojolfund.app.data.categoryLabel
import com.ojolfund.app.data.filterTransactions
import com.ojolfund.app.data.formatNumber
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.summarize
import com.ojolfund.app.data.upToPage
import com.ojolfund.app.ui.components.AnimatedEmptyState
import com.ojolfund.app.ui.components.ChoiceChip
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolRefreshBox
import com.ojolfund.app.ui.components.OjolTopBar
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.components.SoftButton
import com.ojolfund.app.ui.components.StaggerIn
import com.ojolfund.app.ui.components.TagIcon
import com.ojolfund.app.ui.components.rememberSkeletonLoading
import com.ojolfund.app.ui.components.tagStyle
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.LedgerViewModel
import kotlinx.coroutines.delay

/**
 * Daftar transaksi dengan pencarian (debounce 300 ms), filter jenis dan kategori, serta "Muat lebih banyak".
 * Penyaringan dan halaman masih di sisi klien karena data di memori; aturannya dipisah di TransactionQuery.kt agar
 * saat endpoint server siap, parameter search, category, page, dan limit tinggal dikirim ke API.
 * [errorMessage] diisi saat pemuatan dari server gagal; sementara selalu null karena data masih lokal.
 */
@Composable
fun TransactionsScreen(
    ledgerVm: LedgerViewModel,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Int) -> Unit,
    onProfile: () -> Unit,
    errorMessage: String? = null,
    onRetry: () -> Unit = {}
) {
    val context = LocalContext.current
    val loading = rememberSkeletonLoading("transactions")
    val all by ledgerVm.transactions.collectAsState()
    var filter by remember { mutableIntStateOf(0) } // 0 semua, 1 pendapatan, 2 pengeluaran
    var category by remember { mutableStateOf<TagKind?>(null) }
    var query by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    LaunchedEffect(query) {
        delay(SEARCH_DEBOUNCE_MS)
        keyword = query.trim()
    }
    var page by remember(filter, category, keyword) { mutableIntStateOf(1) }

    val typeFilter = when (filter) {
        1 -> TypeFilter.INCOME
        2 -> TypeFilter.EXPENSE
        else -> TypeFilter.ALL
    }
    val matched = all.filterTransactions(typeFilter, category, keyword)
    val shown = matched.upToPage(page)
    val grouped = shown.groupBy { it.group }
    val summary = all.summarize()

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        OjolTopBar(
            subtitle = "Transaksi",
            onBell = { context.toast("Belum ada notifikasi baru") },
            onAvatar = onProfile
        )

        OjolRefreshBox(Modifier.weight(1f), onRefreshed = { context.toast("Data tersinkron") }) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Judul halaman dan filter bulan
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Riwayat Transaksi",
                            style = OjolText.HeadlineLg.copy(fontSize = 26.sp),
                            color = OjolColors.TextPrimary
                        )
                        Text("Buku kas harian multi-platform", style = OjolText.BodyMd, color = OjolColors.TextVariant)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(OjolColors.GrayBox2)
                            .clickable { context.toast("Filter bulan (demo): Okt 2024") }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = OjolColors.PrimaryDeep,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Okt 2024", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                        Icon(
                            Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = OjolColors.TextVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Rekap bulan ini
                OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), padding = 14.dp) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.Analytics,
                                contentDescription = null,
                                tint = OjolColors.PrimaryDeep,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                "REKAP TRANSAKSI",
                                style = OjolText.LabelSm.copy(fontSize = 11.sp),
                                color = OjolColors.TextPrimary
                            )
                        }
                        Pill(
                            "${all.size} transaksi",
                            bg = OjolColors.Aqua,
                            fg = OjolColors.PrimaryDeep,
                            textSize = 11.sp
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RecapBox(
                            "Pemasukan",
                            "+${formatNumber(summary.income)}",
                            "${summary.incomeCount} transaksi",
                            OjolColors.Emerald,
                            OjolColors.GrayBox,
                            Modifier.weight(1f)
                        )
                        RecapBox(
                            "Pengeluaran",
                            "-${formatNumber(summary.expense)}",
                            "${summary.expenseCount} transaksi",
                            OjolColors.ExpenseText,
                            OjolColors.GrayBox,
                            Modifier.weight(1f)
                        )
                        RecapBox(
                            "Sisa Untung",
                            formatNumber(summary.net),
                            "↗ ${summary.marginPercent}%",
                            OjolColors.PrimaryDeep,
                            OjolColors.Wash,
                            Modifier.weight(1f)
                        )
                    }
                }

                // Pencarian
                SearchField(query = query, onQueryChange = { query = it })

                // Chip filter jenis
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChipItem("Semua (${all.size})", filter == 0) { filter = 0 }
                    FilterChipItem("Pendapatan (${summary.incomeCount})", filter == 1) { filter = 1 }
                    FilterChipItem("Pengeluaran (${summary.expenseCount})", filter == 2) { filter = 2 }
                }

                // Chip filter kategori
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChoiceChip("Semua kategori", selected = category == null, onClick = { category = null })
                    categoryFilters.forEach { kind ->
                        ChoiceChip(kind.categoryLabel, selected = category == kind, onClick = { category = kind })
                    }
                }

                // Daftar per hari: memuat, galat, atau isi
                if (errorMessage != null) {
                    ErrorState(message = errorMessage, onRetry = onRetry)
                } else if (loading) {
                    repeat(5) { ShimmerBox(Modifier.fillMaxWidth().height(72.dp), RoundedCornerShape(16.dp)) }
                } else {
                    grouped.forEach { (group, items) ->
                        GroupHeader(group, matched.filter { it.group == group }.sumOf { it.amount })
                        items.forEachIndexed { index, tx ->
                            StaggerIn(index) {
                                TransactionCard(tx, onClick = { onOpenTransaction(tx.id) })
                            }
                        }
                    }
                    if (matched.size > shown.size) {
                        SoftButton(
                            text = "Muat lebih banyak (${matched.size - shown.size} lagi)",
                            onClick = { page += 1 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (errorMessage == null && !loading && shown.isEmpty()) {
                    AnimatedEmptyState(
                        icon = Icons.Filled.Receipt,
                        title = "Belum ada transaksi",
                        subtitle = if (keyword.isEmpty()) {
                            "Tidak ada transaksi pada filter ini. Coba ganti filter atau catat transaksi baru."
                        } else {
                            "Tidak ada hasil untuk \"$keyword\". Coba kata kunci lain."
                        }
                    )
                }

                // Info bawah
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(OjolColors.GrayBox)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(OjolColors.Aqua),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Receipt,
                            contentDescription = null,
                            tint = OjolColors.PrimaryDeep,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        "Data Transaksi Rapi & Tersinkron",
                        style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                        color = OjolColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Semua pemasukan dari 3 aplikasi mitra otomatis terhubung dengan buku kas harianmu.",
                        style = OjolText.BodyMd,
                        color = OjolColors.TextVariant,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(72.dp))
            }

            // Tombol melayang
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(OjolColors.Primary)
                    .clickable(onClick = onAddTransaction)
                    .padding(horizontal = 36.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Filled.AddCircleOutline,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    "Catat Transaksi Baru",
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun RecapBox(
    label: String,
    value: String,
    caption: String,
    valueColor: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = OjolText.LabelSm.copy(fontSize = 11.sp), color = OjolColors.TextPrimary, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
            color = valueColor,
            maxLines = 1
        )
        Text(
            caption,
            style = OjolText.LabelSm.copy(fontSize = 11.sp),
            color = if (caption.startsWith("↗")) OjolColors.PrimaryDeep else OjolColors.PrimaryDeep
        )
    }
}

private val categoryFilters = listOf(
    TagKind.GORIDE,
    TagKind.GRAB,
    TagKind.MAXIM,
    TagKind.BBM,
    TagKind.PARKIR,
    TagKind.MAKAN,
    TagKind.LAINNYA
)

/** Kolom cari: ikon kaca pembesar, tombol hapus teks saat terisi, dan tombol Cari di keyboard menutup keyboard. */
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(OjolColors.GrayBox)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = null,
            tint = OjolColors.TextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Cari transaksi", style = OjolText.BodyLg, color = OjolColors.TextSecondary)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = OjolText.BodyLg.copy(color = OjolColors.TextPrimary),
                cursorBrush = SolidColor(OjolColors.Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(role = Role.Button) { onQueryChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Hapus pencarian",
                    tint = OjolColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterChipItem(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = OjolText.LabelLg,
        color = if (selected) Color.White else OjolColors.TextPrimary,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) OjolColors.PrimaryDark else OjolColors.Card)
            .border(1.dp, if (selected) OjolColors.PrimaryDeep else OjolColors.Border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        maxLines = 1
    )
}

@Composable
private fun GroupHeader(group: String, netAmount: Long) {
    val net = "Bersih: ${formatRupiah(netAmount, withSign = true)}"
    val isToday = group == SampleData.GROUP_TODAY
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.size(
                    8.dp
                ).clip(CircleShape).background(if (isToday) OjolColors.Primary else OjolColors.Inactive)
            )
            Text(group, style = OjolText.TitleMd.copy(fontWeight = FontWeight.SemiBold), color = OjolColors.TextPrimary)
        }
        Spacer(Modifier.width(8.dp))
        Pill(
            net,
            bg = if (isToday) OjolColors.Aqua else OjolColors.GrayBox2,
            fg = if (isToday) OjolColors.PrimaryDeep else OjolColors.TextVariant,
            textSize = 10.sp
        )
    }
}

@Composable
private fun TransactionCard(tx: Transaction, onClick: () -> Unit) {
    val style = tagStyle(tx.tagKind)
    OjolCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        padding = 14.dp,
        onClick = onClick
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TagIcon(tx.tagKind, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Pill(tx.tag, bg = style.bg, fg = style.fg, textSize = 10.sp)
                    Text(tx.time, style = OjolText.BodyMd, color = OjolColors.TextVariant)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    tx.title,
                    style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
                    color = OjolColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tx.subtitle,
                    style = OjolText.BodyMd.copy(fontSize = 13.sp),
                    color = OjolColors.TextVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatRupiah(tx.amount, withSign = true),
                    style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                    color = if (tx.isIncome) OjolColors.Emerald else OjolColors.ExpenseText,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (tx.isIncome) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = OjolColors.Emerald,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        tx.method,
                        style = OjolText.LabelSm.copy(fontSize = 11.sp),
                        color = if (tx.isIncome) OjolColors.Emerald else OjolColors.TextVariant
                    )
                }
            }
        }
    }
}
