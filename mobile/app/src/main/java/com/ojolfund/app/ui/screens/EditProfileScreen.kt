package com.ojolfund.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ojolfund.app.ui.components.DetailHeader
import com.ojolfund.app.ui.components.OjolTextField
import com.ojolfund.app.ui.components.Pill
import com.ojolfund.app.ui.components.PrimaryButton
import com.ojolfund.app.ui.components.avatarJpegBytes
import com.ojolfund.app.ui.components.rememberAvatarBitmap
import com.ojolfund.app.ui.components.saveAvatar
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.ui.theme.OjolText
import com.ojolfund.app.validation.AuthValidator
import com.ojolfund.app.viewmodel.ProfileViewModel
import kotlinx.coroutines.launch

/**
 * Layar Edit Profil: nama, nomor WhatsApp, dan area narik disimpan lewat `PUT /auth/me`. Email hanya tampil
 * (tidak bisa diubah). Foto diunggah ke server (`POST /auth/me/avatar`) dan disalin di HP ini.
 */
@Composable
fun EditProfileScreen(vm: ProfileViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by vm.profile.collectAsState()
    val settings by vm.settings.collectAsState()
    var name by remember(profile) { mutableStateOf(profile?.name.orEmpty()) }
    var phone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var area by remember(settings.area) { mutableStateOf(settings.area) }
    var avatarChanged by remember { mutableStateOf(false) }
    var avatarTick by remember { mutableStateOf(0L) }
    var submitted by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val avatar = rememberAvatarBitmap(settings.avatarVersion + avatarTick, settings.avatarUrl)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                if (saveAvatar(context, uri)) {
                    avatarChanged = true
                    avatarTick += 1
                } else {
                    context.toast("Foto tidak bisa dibaca")
                }
            }
        }
    }

    val nameError = if (submitted) AuthValidator.validateName(name) else null
    val phoneError = if (submitted) AuthValidator.validatePhone(phone) else null

    Column(Modifier.fillMaxSize().background(OjolColors.Canvas)) {
        DetailHeader(
            title = "Edit Profil",
            onBack = onBack,
            trailing = {
                Pill("Akun Tersinkron", bg = OjolColors.Aqua, fg = OjolColors.PrimaryDeep, dot = true)
            }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box {
                Box(
                    Modifier.size(104.dp).clip(CircleShape).background(OjolColors.Primary),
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
                        Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(56.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(OjolColors.PrimaryDeep)
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.CameraAlt,
                        contentDescription = "Ganti foto",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                "Ketuk ikon kamera untuk ganti foto",
                style = OjolText.BodySm,
                color = OjolColors.TextVariant,
                textAlign = TextAlign.Center
            )
            OjolTextField(
                label = "Nama Lengkap",
                value = name,
                onValueChange = { name = it },
                leadingIcon = Icons.Filled.Person,
                error = nameError,
                capitalization = KeyboardCapitalization.Words
            )
            OjolTextField(
                label = "Nomor WhatsApp",
                value = phone,
                onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' }.take(16) },
                placeholder = "+6281200000000",
                error = phoneError,
                leadingIcon = Icons.Filled.Phone,
                keyboardType = KeyboardType.Phone
            )
            OjolTextField(
                label = "Email",
                value = profile?.email.orEmpty(),
                onValueChange = {},
                leadingIcon = Icons.Filled.Email,
                enabled = false
            )
            OjolTextField(
                label = "Area Narik Utama",
                value = area,
                onValueChange = { area = it },
                placeholder = "Contoh: Kediri Kota",
                leadingIcon = Icons.Filled.LocationOn,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Words
            )
        }
        Column(Modifier.background(OjolColors.Card).padding(16.dp)) {
            PrimaryButton(
                text = if (saving) "Menyimpan…" else "Simpan Perubahan",
                enabled = !saving,
                onClick = {
                    submitted = true
                    if (AuthValidator.validateName(name) == null && AuthValidator.validatePhone(phone) == null) {
                        saving = true
                        scope.launch {
                            val jpeg = if (avatarChanged) avatarJpegBytes(context) else null
                            vm.saveProfile(name, phone, area, jpeg) { error ->
                                saving = false
                                context.toast(error ?: "Profil diperbarui")
                                if (error == null) onBack()
                            }
                        }
                    }
                }
            )
        }
    }
}
