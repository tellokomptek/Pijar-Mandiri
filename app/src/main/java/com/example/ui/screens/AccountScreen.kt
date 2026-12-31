package com.example.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectionSettings
import com.example.data.local.ThemeMode
import com.example.data.local.UserProfileEntity
import com.example.data.local.UserSessionEntity
import com.example.ui.components.PijarCard
import com.example.ui.components.ThemeModeSelector
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme
import com.example.ui.theme.PijarTheme
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
    session: UserSessionEntity?,
    settings: ConnectionSettings,
    userProfile: UserProfileEntity?,
    isLoadingProfile: Boolean,
    onRefreshProfile: () -> Unit,
    onVerifyCurrentPassword: suspend (String) -> Result<Unit>,
    onChangePassword: suspend (String, String) -> Result<Unit>,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    val displayName = userProfile?.nama?.takeIf { it.isNotBlank() }
        ?: session?.fullName?.takeIf { it.isNotBlank() }
        ?: "Pengguna"
    val displayUsername = userProfile?.userName?.takeIf { it.isNotBlank() }
        ?: session?.username?.takeIf { it.isNotBlank() }
        ?: "-"
    val displayNik = userProfile?.nik?.takeIf { it.isNotBlank() }?.let { "NIK: $it" }
        ?: session?.role?.takeIf { it.isNotBlank() }
        ?: "-"
    val isOnlineAuth = session?.authMode == "ONLINE"

    val anggotaRaw = userProfile?.anggotaKoperasi?.trim()?.uppercase().orEmpty()
    val isAnggotaYa = anggotaRaw == "YA"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Account",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Profile Card
            item {
                PijarCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val initials = displayName
                            .split(" ")
                            .filter { it.isNotBlank() }
                            .take(2)
                            .joinToString("") { it.first().uppercaseChar().toString() }
                            .ifBlank { "PM" }

                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "@$displayUsername • $displayNik",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isOnlineAuth) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    }
                                ) {
                                    Text(
                                        text = if (isOnlineAuth) {
                                            "Login Online"
                                        } else {
                                            "Offline (${settings.databaseName})"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isOnlineAuth) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (isOnlineAuth) {
                                    val fullAccess = session.hasKspFullAccess
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (fullAccess) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ) {
                                        Text(
                                            text = if (fullAccess) "Akses Penuh" else "Akses Terbatas",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (fullAccess) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Informasi User Card (replaces Informasi Koneksi)
            item {
                PijarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Informasi User",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = onRefreshProfile,
                                enabled = !isLoadingProfile && isOnlineAuth,
                                modifier = Modifier.testTag("account_refresh_profile_button")
                            ) {
                                if (isLoadingProfile) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Muat ulang informasi user",
                                        tint = if (isOnlineAuth) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        InfoRow(
                            icon = Icons.Outlined.Apartment,
                            label = "Departement",
                            value = userProfile?.departement?.takeIf { it.isNotBlank() } ?: "-"
                        )
                        InfoRow(
                            icon = Icons.Outlined.AccountTree,
                            label = "Divisi",
                            value = userProfile?.divisi?.takeIf { it.isNotBlank() } ?: "-"
                        )
                        InfoRow(
                            icon = Icons.Outlined.WorkOutline,
                            label = "Jabatan",
                            value = userProfile?.jabatan?.takeIf { it.isNotBlank() } ?: "-"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = "Anggota Koperasi",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Anggota Koperasi",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (anggotaRaw.isEmpty()) {
                                Text(
                                    text = "-",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                val badgeColor = if (isAnggotaYa) {
                                    PijarTheme.accents.sage
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = badgeColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = anggotaRaw,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        Button(
                            onClick = { showChangePasswordDialog = true },
                            enabled = isOnlineAuth,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("change_password_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ganti Password")
                        }
                        if (!isOnlineAuth) {
                            Text(
                                text = "Ganti password tersedia saat login online.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Appearance Selector (Dark / Light / Sistem)
            item {
                PijarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DarkMode,
                                contentDescription = "Tema tampilan",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Tema Tampilan",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Pilih Dark, Light, atau ikuti sistem",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        ThemeModeSelector(
                            selectedMode = settings.themeMode,
                            onSelectMode = onSelectThemeMode
                        )
                    }
                }
            }

            // Logout
            item {
                Button(
                    onClick = { showLogoutConfirm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Keluar",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar dari Akun", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePasswordDialog = false },
            onVerifyCurrentPassword = onVerifyCurrentPassword,
            onChangePassword = onChangePassword
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Keluar Akun?") },
            text = {
                Text("Data lokal pada SQLite ${settings.databaseName} tetap aman tersimpan di perangkat.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text("Keluar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onVerifyCurrentPassword: suspend (String) -> Result<Unit>,
    onChangePassword: suspend (String, String) -> Result<Unit>
) {
    val scope = rememberCoroutineScope()
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var showOld by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    var isOldVerified by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (isOldVerified) "Password Baru" else "Verifikasi Password Lama",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isOldVerified) {
                    Text(
                        text = "Masukkan password lama Anda terlebih dahulu untuk melanjutkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = oldPassword,
                        onValueChange = {
                            oldPassword = it
                            errorMessage = null
                        },
                        label = { Text("Password Lama") },
                        singleLine = true,
                        enabled = !isProcessing,
                        visualTransformation = if (showOld) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(
                                onClick = { showOld = !showOld },
                                modifier = Modifier.testTag("toggle_old_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showOld) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showOld) "Sembunyikan password lama" else "Tampilkan password lama",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        isError = errorMessage != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("old_password_input")
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PijarTheme.accents.sage.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = PijarTheme.accents.sage,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Password lama terverifikasi. Silakan buat password baru.",
                                style = MaterialTheme.typography.labelMedium,
                                color = PijarTheme.accents.sage
                            )
                        }
                    }

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            errorMessage = null
                        },
                        label = { Text("Password Baru") },
                        singleLine = true,
                        enabled = !isProcessing,
                        visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(
                                onClick = { showNew = !showNew },
                                modifier = Modifier.testTag("toggle_new_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showNew) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showNew) "Sembunyikan password baru" else "Tampilkan password baru",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_password_input")
                    )

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorMessage = null
                        },
                        label = { Text("Konfirmasi Password Baru") },
                        singleLine = true,
                        enabled = !isProcessing,
                        visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(
                                onClick = { showConfirm = !showConfirm },
                                modifier = Modifier.testTag("toggle_confirm_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showConfirm) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showConfirm) "Sembunyikan konfirmasi" else "Tampilkan konfirmasi",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_new_password_input")
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!isOldVerified) {
                        if (oldPassword.isEmpty()) {
                            errorMessage = "Masukkan password lama terlebih dahulu."
                            return@Button
                        }
                        scope.launch {
                            isProcessing = true
                            errorMessage = null
                            val res = onVerifyCurrentPassword(oldPassword)
                            isProcessing = false
                            res.onSuccess {
                                isOldVerified = true
                                errorMessage = null
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Password lama tidak sesuai."
                            }
                        }
                    } else {
                        when {
                            newPassword.length < 4 -> {
                                errorMessage = "Password baru minimal 4 karakter."
                            }
                            newPassword != confirmPassword -> {
                                errorMessage = "Konfirmasi password baru tidak sama."
                            }
                            newPassword == oldPassword -> {
                                errorMessage = "Password baru harus berbeda dengan password lama."
                            }
                            else -> {
                                scope.launch {
                                    isProcessing = true
                                    errorMessage = null
                                    val res = onChangePassword(oldPassword, newPassword)
                                    isProcessing = false
                                    res.onSuccess {
                                        onDismiss()
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: "Gagal memperbarui password."
                                    }
                                }
                            }
                        }
                    }
                },
                enabled = !isProcessing,
                modifier = Modifier.testTag(
                    if (isOldVerified) "save_new_password_button" else "verify_old_password_button"
                )
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (isOldVerified) "Simpan Password" else "Cek Password")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isProcessing
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 190.dp)
        )
    }
}

@Preview(name = "Account - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Account - Light", showBackground = true)
@Composable
private fun AccountScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        AccountScreen(
            session = PreviewFixtures.sessionFullAccess,
            settings = PreviewFixtures.settings,
            userProfile = PreviewFixtures.userProfile,
            isLoadingProfile = false,
            onRefreshProfile = {},
            onVerifyCurrentPassword = { Result.success(Unit) },
            onChangePassword = { _, _ -> Result.success(Unit) },
            onSelectThemeMode = {},
            onLogout = {}
        )
    }
}
