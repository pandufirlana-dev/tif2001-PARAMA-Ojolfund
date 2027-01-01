package com.ojolfund.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.OjolTextField
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.validation.AuthValidator
import com.ojolfund.app.validation.PasswordStrength
import com.ojolfund.app.validation.passwordStrength
import com.ojolfund.app.viewmodel.ProfileViewModel

/**
 * Layar Ganti Kata Sandi (`PUT /auth/password`). Sandi lama yang salah dibalas 400 dengan pesan dari server,
 * jadi sesi tidak terputus.
 */
@Composable
fun ChangePasswordScreen(vm: ProfileViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val currentError = if (submitted) AuthValidator.validateLoginPassword(current) else null
    val nextError = if (submitted) AuthValidator.validateNewPassword(next) else null
    val confirmError = if (submitted) AuthValidator.validateConfirmPassword(next, confirm) else null

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(title = "Ganti Kata Sandi", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(OjolColors.AquaSoft)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Info, null, tint = OjolColors.PrimaryDeep, modifier = Modifier.size(20.dp))
                Text(
                    "Gunakan minimal 8 karakter dengan kombinasi huruf dan angka agar akun OjoLFund tetap aman.",
                    style = OjolText.BodyMd,
                    color = OjolColors.PrimaryDeep
                )
            }
            OjolTextField(
                label = "Kata Sandi Saat Ini",
                value = current,
                onValueChange = { current = it },
                leadingIcon = Icons.Filled.Lock,
                error = currentError,
                isPassword = true
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OjolTextField(
                    label = "Kata Sandi Baru",
                    value = next,
                    onValueChange = { next = it },
                    placeholder = "Minimal 8 karakter",
                    leadingIcon = Icons.Filled.Lock,
                    error = nextError,
                    isPassword = true
                )
                if (next.isNotEmpty()) StrengthBar(passwordStrength(next))
            }
            OjolTextField(
                label = "Konfirmasi Kata Sandi Baru",
                value = confirm,
                onValueChange = { confirm = it },
                leadingIcon = Icons.Filled.Lock,
                error = confirmError,
                isPassword = true,
                imeAction = ImeAction.Done
            )
        }
        Column(Modifier.background(OjolColors.Card).padding(16.dp)) {
            PrimaryButton(
                text = if (saving) "Memperbarui…" else "Perbarui Kata Sandi",
                enabled = !saving,
                onClick = {
                    submitted = true
                    val valid = AuthValidator.validateLoginPassword(current) == null &&
                        AuthValidator.validateNewPassword(next) == null &&
                        AuthValidator.validateConfirmPassword(next, confirm) == null
                    if (valid) {
                        saving = true
                        vm.changePassword(current, next) { error ->
                            saving = false
                            context.toast(error ?: "Kata sandi diperbarui")
                            if (error == null) onBack()
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun StrengthBar(strength: PasswordStrength) {
    val color = when (strength) {
        PasswordStrength.WEAK -> OjolColors.ExpenseText
        PasswordStrength.FAIR -> OjolColors.Warning
        PasswordStrength.STRONG -> OjolColors.Primary
    }
    val label = when (strength) {
        PasswordStrength.WEAK -> "Lemah"
        PasswordStrength.FAIR -> "Cukup Kuat"
        PasswordStrength.STRONG -> "Kuat"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(PasswordStrength.entries.size) { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (i <= strength.ordinal) color else OjolColors.GrayBox2)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(label, style = OjolText.LabelMd, color = color)
    }
}
