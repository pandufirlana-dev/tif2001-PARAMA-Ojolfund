package com.ojolfund.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ojolfund.app.data.toInput
import com.ojolfund.app.ui.components.AnimatedEmptyState
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.readReceiptFile
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.screens.TransactionDetailScreen
import com.ojolfund.app.ui.screens.TransactionFormScreen
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.viewmodel.LedgerViewModel
import com.ojolfund.app.viewmodel.SaveResult
import kotlinx.coroutines.launch

/** Form Catat ([editId] null) atau Ubah transaksi: menyimpan ke API lalu kembali ke layar sebelumnya bila berhasil. */
@Composable
fun TransactionFormRoute(ledgerVm: LedgerViewModel, editId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState by ledgerVm.list.collectAsState()
    val recent by ledgerVm.transactions.collectAsState()
    val saving by ledgerVm.saving.collectAsState()
    var error by remember { mutableStateOf<String?>(null) }
    val initial = editId?.let { id -> (listState.items + recent).firstOrNull { it.id == id } }

    if (editId != null && initial == null) {
        Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
            DetailHeader(title = "Ubah Transaksi", onBack = onBack)
            AnimatedEmptyState(
                icon = Icons.Filled.Receipt,
                title = "Transaksi tidak ditemukan",
                subtitle = "Kembali ke daftar lalu pilih transaksinya lagi."
            )
        }
        return
    }

    TransactionFormScreen(
        initial = initial,
        saving = saving,
        errorMessage = error,
        onBack = onBack,
        onSave = { draft, receiptUri ->
            error = null
            scope.launch {
                val receipt = receiptUri?.let { readReceiptFile(context, it) }
                if (receiptUri != null && receipt == null) {
                    error = "Foto struk tidak dapat dibaca. Pilih foto lain."
                    return@launch
                }
                val onResult: (SaveResult) -> Unit = { result ->
                    when (result) {
                        is SaveResult.Success -> {
                            result.notice?.let { context.toast(it) }
                            onBack()
                        }
                        is SaveResult.Failure -> error = result.message
                    }
                }
                if (editId == null) {
                    ledgerVm.create(draft.toInput(), receipt, onResult = onResult)
                } else {
                    ledgerVm.update(editId, draft.toInput(initial), receipt, onResult)
                }
            }
        }
    )
}

/** Detail transaksi dengan Hapus ke API; galat dari server ditampilkan sebagai toast. */
@Composable
fun TransactionDetailRoute(ledgerVm: LedgerViewModel, id: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val listState by ledgerVm.list.collectAsState()
    val recent by ledgerVm.transactions.collectAsState()
    TransactionDetailScreen(
        transaction = (listState.items + recent).firstOrNull { it.id == id },
        onBack = onBack,
        onEdit = onEdit,
        onDelete = {
            ledgerVm.delete(id) { result ->
                when (result) {
                    is SaveResult.Success -> onBack()
                    is SaveResult.Failure -> context.toast(result.message)
                }
            }
        }
    )
}
