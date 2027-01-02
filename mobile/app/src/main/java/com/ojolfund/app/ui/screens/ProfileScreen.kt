package com.ojolfund.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.BuildConfig
import com.ojolfund.app.data.formatRupiah
import com.ojolfund.app.data.local.ThemeMode
import com.ojolfund.app.data.remote.dto.PlanBody
import com.ojolfund.app.data.timeLabel
import com.ojolfund.app.ui.components.AmountDialog
import com.ojolfund.app.ui.components.ChoiceChip
import com.ojolfund.app.ui.components.IconBox
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolTopBar
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.rememberAvatarBitmap
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.LedgerViewModel
import com.ojolfund.app.viewmodel.PlanViewModel
import com.ojolfund.app.viewmodel.ProfileViewModel
import com.ojolfund.app.viewmodel.SaveResult

/**
 * Layar Profil. Nama dan email dari akun yang masuk; nomor WA, area, platform, komisi, dan target harian
 * disimpan di HP ini ([LocalSettings]).
 */
@Composable
fun ProfileScreen(
    vm: ProfileViewModel,
    ledgerVm: LedgerViewModel,
    planVm: PlanViewModel,
    onEditProfile: () -> Unit,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {}
) {
    val context = LocalContext.current
    val profile by vm.profile.collectAsState()
    val settings by vm.settings.collectAsState()
    val plan by planVm.state.collectAsState()
    val ledger by ledgerVm.list.collectAsState()
    val avatar = rememberAvatarBitmap(settings.avatarVersion, settings.avatarUrl)
    var syncRequested by remember { mutableStateOf(false) }
    var lastSync by remember { mutableStateOf<String?>(null) }
    var showLogout by remember { mutableStateOf(false) }
    var showTarget by remember { mutableStateOf(false) }
    val syncing = syncRequested && ledger.loading

    LaunchedEffect(Unit) {
        vm.refresh()
        planVm.load()
    }

    LaunchedEffect(ledger.loading) {
        if (syncRequested && !ledger.loading) {
            syncRequested = false
            val error = ledger.error
            if (error == null) lastSync = timeLabel(System.currentTimeMillis())
            context.toast(error ?: "Data terbaru sudah dimuat dari server")
        }
    }

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        OjolTopBar(
            subtitle = "Profil — Ojolfund",
            onBell = { context.toast("Belum ada notifikasi baru") },
            onAvatar = { context.toast("Ini profil kamu") }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Kartu profil
            OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(OjolColors.Primary)
                            .clickable(onClick = onEditProfile),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatar != null) {
                            Image(
                                bitmap = avatar,
                                contentDescription = "Foto profil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = "Foto profil",
                                tint = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                profile?.name?.ifBlank { null } ?: "Driver",
                                style = OjolText.TitleLg.copy(fontWeight = FontWeight.Bold),
                                color = OjolColors.TextPrimary,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Pill(
                                "Driver Aktif",
                                bg = OjolColors.Aqua,
                                fg = OjolColors.PrimaryDeep,
                                dot = true,
                                textSize = 10.sp
                            )
                        }
                        Text(
                            settings.phone.ifBlank { "Nomor WhatsApp belum diisi" },
                            style = OjolText.BodyMd,
                            color = OjolColors.TextVariant
                        )
                        Row(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(OjolColors.GrayBox2)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Badge,
                                contentDescription = null,
                                tint = OjolColors.TextVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                profile?.email ?: "Email belum tersimpan",
                                style = OjolText.LabelSm.copy(fontSize = 11.sp),
                                color = OjolColors.TextVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.GrayBox)
                        .padding(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "PLATFORM NARIK",
                            style = OjolText.LabelSm.copy(fontSize = 11.sp),
                            color = OjolColors.TextPrimary
                        )
                        Text(
                            "${settings.platforms.size} Platform Dipilih",
                            style = OjolText.LabelSm.copy(fontSize = 11.sp),
                            color = OjolColors.Primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PLATFORMS.forEach { (key, name, dot) ->
                            PlatformChip(
                                name = name,
                                dot = dot,
                                selected = key in settings.platforms,
                                modifier = Modifier.weight(1f)
                            ) {
                                vm.updateSettings {
                                    val next = if (key in it.platforms) it.platforms - key else it.platforms + key
                                    it.copy(platforms = next)
                                }
                            }
                        }
                    }
                }
            }

            // Akun
            OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 14.dp) {
                AccountRow(Icons.Filled.Person, "Edit Profil", "Nama, nomor WhatsApp, email, area narik", onEditProfile)
                Spacer(Modifier.height(6.dp))
                AccountRow(Icons.Filled.Lock, "Ganti Kata Sandi", "Perbarui kata sandi akunmu", onChangePassword)
            }

            // Pusat sinkronisasi offline
            OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
                SectionTitleRow(
                    icon = Icons.Filled.Sync,
                    title = "Pusat Sinkronisasi Offline",
                    subtitle = "Catatan tersimpan di server OjoLFund",
                    badge = {
                        Pill(
                            "Server",
                            bg = OjolColors.Aqua,
                            fg = OjolColors.PrimaryDeep,
                            dot = true,
                            textSize = 11.sp
                        )
                    }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.AquaSoft)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = OjolColors.PrimaryDeep,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "Catatan trip dan bensin langsung dikirim ke server saat disimpan, jadi simpan saat " +
                            "ada sinyal. " +
                            "Antrean offline otomatis masih dalam pengembangan.",
                        style = OjolText.BodyMd.copy(fontSize = 13.sp),
                        color = OjolColors.PrimaryDeep
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SyncInfoBox(
                        title = "Antrean Offline",
                        value = "Segera hadir",
                        footIcon = Icons.Filled.Schedule,
                        foot = "Belum tersedia",
                        footColor = OjolColors.TextVariant,
                        modifier = Modifier.weight(1f)
                    )
                    SyncInfoBox(
                        title = "Aman di Cloud",
                        value = if (ledger.totalRows > 0) "${ledger.totalRows} catatan" else "Belum ada",
                        footIcon = Icons.Filled.Schedule,
                        foot = lastSync?.let { "Terakhir $it WIB" } ?: "Belum disinkronkan",
                        footColor = OjolColors.TextVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = if (syncing) "Menyinkronkan…" else "Sinkronkan Sekarang",
                    onClick = {
                        if (!syncing) {
                            syncRequested = true
                            ledgerVm.refresh()
                        }
                    },
                    leadingIcon = Icons.Filled.Sync,
                    enabled = !syncing
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.GrayBox)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = OjolColors.PrimaryDeep,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Mode Hemat Kuota Seluler", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                        Text(
                            "Hanya sinkron foto struk saat terhu...",
                            style = OjolText.BodySm,
                            color = OjolColors.TextVariant,
                            maxLines = 1
                        )
                    }
                    Switch(
                        checked = settings.saveData,
                        onCheckedChange = { on -> vm.updateSettings { it.copy(saveData = on) } },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = OjolColors.Primary,
                            checkedThumbColor = Color.White,
                            uncheckedTrackColor = OjolColors.GrayBox2,
                            uncheckedThumbColor = Color.White,
                            uncheckedBorderColor = OjolColors.Border
                        )
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.GrayBox2)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.Lightbulb,
                        contentDescription = null,
                        tint = OjolColors.Warning,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "Pengaturan ini disimpan di HP. Penghematan kuota aktif setelah antrean offline tersedia.",
                        style = OjolText.BodySm,
                        color = OjolColors.TextVariant
                    )
                }
            }

            // Tampilan (tema terang/gelap)
            OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
                SectionTitleRow(
                    icon = Icons.Filled.DarkMode,
                    title = "Tampilan",
                    subtitle = "Pilih tema terang, gelap, atau ikuti sistem",
                    badge = null
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        text = "Sistem",
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeModeChange(ThemeMode.SYSTEM) }
                    )
                    ChoiceChip(
                        text = "Terang",
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeModeChange(ThemeMode.LIGHT) }
                    )
                    ChoiceChip(
                        text = "Gelap",
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { onThemeModeChange(ThemeMode.DARK) }
                    )
                }
            }

            // Pencadangan & keamanan
            OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
                SectionTitleRow(
                    icon = Icons.Filled.Shield,
                    title = "Pencadangan & Keamanan",
                    subtitle = "Data akunmu ada di server OjoLFund",
                    badge = { Pill("Otomatis", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep, textSize = 11.sp) }
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.GrayBox)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InfoRow(
                        Icons.Filled.Cloud,
                        "Penyimpanan Tujuan",
                        "Server OjoLFund\n(${profile?.email ?: "akun kamu"})",
                        OjolColors.TextPrimary
                    )
                    InfoRow(Icons.Filled.Schedule, "Jadwal Otomatis", "Saat data disimpan", OjolColors.TextPrimary)
                    InfoRow(Icons.Filled.Fingerprint, "Kunci Biometrik", "Segera hadir", OjolColors.TextVariant)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineAction("Cadangkan Manual", Icons.Filled.CloudUpload, Modifier.weight(1f)) {
                        context.toast("Cadangan manual belum tersedia. Datamu sudah tersimpan di server.")
                    }
                    OutlineAction("Pulihkan Data", Icons.Filled.Restore, Modifier.weight(1f)) {
                        context.toast("Pemulihan data belum tersedia. Masuk lagi untuk memuat data dari server.")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(OjolColors.GrayBox2)
                        .clickable { context.toast("Unduh rekap belum tersedia. Buka menu Laporan untuk ringkasan.") },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = null,
                        tint = OjolColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Unduh Rekap Buku Kas (Excel / PDF)", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                }
            }

            // Pengaturan komisi & target
            OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 16.dp) {
                SectionTitleRow(
                    icon = Icons.Filled.Tune,
                    title = "Pengaturan Komisi & Target",
                    subtitle = "Hitungan Bersih Otomatis",
                    badge = null
                )
                Spacer(Modifier.height(8.dp))
                CommissionRow(
                    "Potongan Gojek (GoRide)",
                    "Komisi standar aplikator",
                    settings.commissionGojek,
                    OjolColors.GoRideText
                ) { vm.updateSettings { it.copy(commissionGojek = nextPercent(it.commissionGojek)) } }
                CommissionRow(
                    "Potongan Grab (GrabBike)",
                    "Bagi hasil bagi mitra",
                    settings.commissionGrab,
                    OjolColors.GrabText
                ) { vm.updateSettings { it.copy(commissionGrab = nextPercent(it.commissionGrab)) } }
                CommissionRow(
                    "Potongan Maxim Driver",
                    "Komisi order aktif",
                    settings.commissionMaxim,
                    OjolColors.Warning
                ) { vm.updateSettings { it.copy(commissionMaxim = nextPercent(it.commissionMaxim)) } }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.GrayBox)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().clickable { showTarget = true },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Flag,
                                contentDescription = null,
                                tint = OjolColors.Warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Target Cuan Bersih", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                        }
                        Text(
                            "${formatRupiah(plan.dailyTarget)} / hari",
                            style = OjolText.LabelLg,
                            color = OjolColors.Primary
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = OjolColors.PrimaryDeep,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Pengingat Servis & Oli", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                        }
                        Pill("Segera hadir", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep, textSize = 11.sp)
                    }
                }
            }

            // Bantuan
            OjolCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), padding = 14.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { context.openUrl(GUIDE_URL) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.MenuBook,
                        contentDescription = null,
                        tint = OjolColors.PrimaryDeep,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Panduan Driver & FAQ", style = OjolText.LabelLg, color = OjolColors.TextPrimary)
                        Text(
                            "Tips maksimalkan buku kas saat on-bid",
                            style = OjolText.BodySm,
                            color = OjolColors.TextVariant
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = OjolColors.TextVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OjolColors.Wash)
                        .clickable { context.toast("Dukungan WhatsApp belum tersedia") }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.SupportAgent,
                        contentDescription = null,
                        tint = OjolColors.PrimaryDeep,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Dukungan WhatsApp OjoLFund", style = OjolText.LabelLg, color = OjolColors.PrimaryDeep)
                        Text(
                            "Segera hadir",
                            style = OjolText.BodySm,
                            color = OjolColors.PrimaryDeep
                        )
                    }
                    Icon(
                        Icons.Filled.Chat,
                        contentDescription = null,
                        tint = OjolColors.PrimaryDeep,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "OjoLFund v${BuildConfig.VERSION_NAME}",
                    style = OjolText.LabelSm.copy(fontSize = 11.sp),
                    color = OjolColors.TextPrimary
                )
                Text(
                    "100% Khusus Pejuang Aspal & Pengemudi Tangguh",
                    style = OjolText.BodySm,
                    color = OjolColors.TextVariant,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(OjolColors.GrayBox2)
                    .clickable { showLogout = true },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = OjolColors.ShiftRed,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text("Keluar dari Akun Driver", style = OjolText.LabelLg, color = OjolColors.ShiftRed)
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showTarget) {
        AmountDialog(
            title = "Target Cuan Bersih per Hari",
            confirmLabel = "Simpan",
            onDismiss = { showTarget = false },
            onConfirm = { amount ->
                showTarget = false
                if (amount > 0) {
                    val body = PlanBody(plan.monthlyTarget, plan.emergencyTarget, amount, plan.emergencyPercent)
                    planVm.saveTargets(body) { if (it is SaveResult.Failure) context.toast(it.message) }
                }
            },
            hint = "Disimpan di server, sama dengan target di layar Shift dan Target."
        )
    }

    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            title = { Text("Keluar dari akun?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Kamu perlu masuk lagi untuk membuka datamu. Catatan di server tetap aman.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showLogout = false
                    onLogout()
                }) { Text("Keluar", color = OjolColors.ShiftRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showLogout = false }) { Text("Batal", color = OjolColors.TextVariant) }
            }
        )
    }
}

/** Siklus persentase komisi 10..30. */
private fun nextPercent(current: Int): Int = if (current >= 30) 10 else current + 1

private val PLATFORMS = listOf(
    Triple("gojek", "GoRide", OjolColors.GoRideText),
    Triple("grab", "Grab", OjolColors.GrabText),
    Triple("maxim", "Maxim", OjolColors.Warning)
)

private const val GUIDE_URL = "https://github.com/pandufirlana-dev/tif2001-PARAMA-Ojolfund/blob/main/docs/user_guide.md"

private fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        toast("Tidak ada aplikasi untuk membuka tautan")
    }
}

@Composable
private fun PlatformChip(
    name: String,
    dot: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(OjolColors.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Text(
            name,
            style = OjolText.LabelMd,
            color = OjolColors.TextPrimary,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Icon(
            if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = if (selected) "Dipilih" else "Tidak dipilih",
            tint = if (selected) OjolColors.Primary else OjolColors.TextSecondary,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun AccountRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBox(icon, bg = OjolColors.Aqua, tint = OjolColors.PrimaryDeep, size = 42.dp, radius = 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = OjolText.LabelLg, color = OjolColors.TextPrimary)
            Text(subtitle, style = OjolText.BodySm, color = OjolColors.TextVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = OjolColors.TextVariant)
    }
}

@Composable
private fun SectionTitleRow(icon: ImageVector, title: String, subtitle: String, badge: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconBox(icon, bg = OjolColors.Aqua, tint = OjolColors.PrimaryDeep, size = 42.dp, radius = 12.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold), color = OjolColors.TextPrimary)
            Text(subtitle, style = OjolText.BodySm, color = OjolColors.TextVariant)
        }
        if (badge != null) badge()
    }
}

@Composable
private fun SyncInfoBox(
    title: String,
    value: String,
    footIcon: ImageVector,
    foot: String,
    footColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(OjolColors.GrayBox)
            .padding(12.dp)
    ) {
        Text(title, style = OjolText.LabelSm.copy(fontSize = 11.sp), color = OjolColors.TextVariant)
        Text(
            value,
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
            color = OjolColors.TextPrimary,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(footIcon, contentDescription = null, tint = footColor, modifier = Modifier.size(13.dp))
            Text(foot, style = OjolText.LabelSm.copy(fontSize = 11.sp), color = footColor, maxLines = 1)
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String, valueColor: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = OjolColors.TextVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = OjolText.BodyMd, color = OjolColors.TextVariant, modifier = Modifier.weight(1f))
        Text(value, style = OjolText.LabelLg, color = valueColor, textAlign = TextAlign.End)
    }
}

@Composable
private fun OutlineAction(text: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(OjolColors.Card)
            .border(1.dp, OjolColors.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = OjolColors.PrimaryDeep, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = OjolText.LabelMd, color = OjolColors.PrimaryDeep, maxLines = 1)
    }
}

@Composable
private fun CommissionRow(title: String, subtitle: String, percent: Int, dot: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = OjolText.LabelLg, color = OjolColors.TextPrimary)
            Text(subtitle, style = OjolText.BodySm, color = OjolColors.TextVariant)
        }
        Text(
            "$percent%",
            style = OjolText.LabelLg.copy(fontWeight = FontWeight.Bold),
            color = OjolColors.TextPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(OjolColors.Card)
                .border(1.dp, OjolColors.Border, RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
