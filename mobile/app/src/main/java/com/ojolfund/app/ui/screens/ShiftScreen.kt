package com.ojolfund.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ojolfund.app.data.formatClock
import com.ojolfund.app.data.formatDuration
import com.ojolfund.app.data.fullDateLabel
import com.ojolfund.app.data.parseIsoMillis
import com.ojolfund.app.data.remote.dto.ShiftDto
import com.ojolfund.app.data.repository.ShiftAction
import com.ojolfund.app.data.timeLabel
import com.ojolfund.app.ui.components.AnimatedEmptyState
import com.ojolfund.app.ui.components.ErrorState
import com.ojolfund.app.ui.components.OjolCard
import com.ojolfund.app.ui.components.OjolRefreshBox
import com.ojolfund.app.ui.components.PageHeader
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.SectionHeader
import com.ojolfund.app.ui.components.ShimmerBox
import com.ojolfund.app.ui.components.SoftButton
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.viewmodel.SaveResult
import com.ojolfund.app.viewmodel.ShiftViewModel
import kotlinx.coroutines.delay

private const val TICK_MS = 1000L

/** Shift kerja: timer, jeda, selesai, dan riwayat. Durasi dihitung server (jeda tidak ikut dihitung). */
@Composable
fun ShiftScreen(vm: ShiftViewModel, vehicleId: String?, vehicleName: String?, onProfile: () -> Unit) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmFinish by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(TICK_MS)
            now = System.currentTimeMillis()
        }
    }
    val report: (SaveResult) -> Unit = { if (it is SaveResult.Failure) context.toast(it.message) }
    val active = state.active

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
                        ShimmerBox(Modifier.fillMaxWidth().height(170.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(120.dp))
                    }
                    state.error != null -> ErrorState(message = state.error.orEmpty(), onRetry = vm::load)
                    else -> {
                        OjolCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            padding = 20.dp
                        ) {
                            if (active == null) {
                                Text(
                                    "Belum ada shift berjalan",
                                    style = OjolText.TitleLg,
                                    color = OjolColors.TextPrimary
                                )
                                Text(
                                    vehicleName?.let { "Motor: $it" } ?: "Tanpa kendaraan terpilih",
                                    style = OjolText.BodyMd,
                                    color = OjolColors.TextVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                PrimaryButton(
                                    text = "Mulai Shift",
                                    leadingIcon = Icons.Filled.PlayArrow,
                                    loading = state.busy,
                                    onClick = { vm.start(vehicleId, report) }
                                )
                            } else {
                                Pill(
                                    if (state.isPaused) "Dijeda" else "Sedang berjalan",
                                    bg = if (state.isPaused) OjolColors.WarningBg else OjolColors.Aqua,
                                    fg = if (state.isPaused) OjolColors.MaximText else OjolColors.PrimaryDeep,
                                    dot = true,
                                    pulse = !state.isPaused
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    formatClock(state.elapsedSeconds(now)),
                                    style = OjolText.Display.copy(fontSize = 40.sp),
                                    color = OjolColors.TextPrimary
                                )
                                Text(
                                    "Mulai ${active.startLabel()}",
                                    style = OjolText.BodyMd,
                                    color = OjolColors.TextVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val paused = state.isPaused
                                    SoftButton(
                                        text = if (paused) "Lanjut" else "Jeda",
                                        leadingIcon = if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                        onClick = {
                                            vm.act(if (paused) ShiftAction.RESUME else ShiftAction.PAUSE, report)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    PrimaryButton(
                                        text = "Selesai",
                                        leadingIcon = Icons.Filled.Stop,
                                        color = OjolColors.ShiftRed,
                                        onClick = { confirmFinish = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        SectionHeader("Riwayat Shift")
                        if (state.history.isEmpty()) {
                            AnimatedEmptyState(
                                icon = Icons.Filled.Schedule,
                                title = "Belum ada riwayat shift",
                                subtitle = "Shift yang sudah selesai akan muncul di sini"
                            )
                        } else {
                            OjolCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp) {
                                state.history.forEach { shift -> HistoryRow(shift) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Selesaikan shift?", fontWeight = FontWeight.Bold) },
            text = { Text("Durasi kerja akan dikunci dan masuk riwayat serta laporan.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    vm.act(ShiftAction.FINISH, report)
                }) { Text("Selesai", color = OjolColors.ShiftRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmFinish = false }) { Text("Batal", color = OjolColors.TextVariant) }
            }
        )
    }
}

private fun ShiftDto.startLabel(): String = parseIsoMillis(startedAt)?.let { "${timeLabel(it)} WIB" } ?: "-"

@Composable
private fun HistoryRow(shift: ShiftDto) {
    val started = parseIsoMillis(shift.startedAt)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                started?.let { fullDateLabel(it) } ?: "-",
                style = OjolText.TitleMd,
                color = OjolColors.TextPrimary
            )
            Text(
                started?.let { "Mulai ${timeLabel(it)} WIB" } ?: "",
                style = OjolText.BodySm,
                color = OjolColors.TextVariant
            )
        }
        Text(
            formatDuration(shift.durationSeconds),
            style = OjolText.TitleMd.copy(fontWeight = FontWeight.Bold),
            color = OjolColors.PrimaryDeep
        )
    }
}
