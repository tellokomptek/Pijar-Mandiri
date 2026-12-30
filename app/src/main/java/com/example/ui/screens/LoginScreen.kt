package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import com.example.data.local.ConnectionSettings
import com.example.data.local.ServerProtocol
import com.example.data.local.ThemeMode
import com.example.data.repository.ConnectionFormData
import com.example.ui.components.KoneksiServerForm
import com.example.ui.components.pijarTextFieldColors
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme

@Composable
fun LoginScreen(
    settings: ConnectionSettings,
    isDarkTheme: Boolean,
    isLoggingIn: Boolean,
    isTestingConnection: Boolean,
    connectionTestStatus: String?,
    onClearConnectionStatus: () -> Unit,
    onToggleThemeMode: (ThemeMode) -> Unit,
    onLogin: (username: String, password: String) -> Unit,
    onEnterOffline: (username: String) -> Unit,
    onSaveConnection: (ConnectionFormData) -> Unit,
    onTestConnection: (ConnectionFormData) -> Unit,
    modifier: Modifier = Modifier
) {
    var username by remember { mutableStateOf(settings.rememberUsername) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(settings.rememberUsername) {
        if (username.isBlank() && settings.rememberUsername.isNotBlank()) {
            username = settings.rememberUsername
        }
    }

    val previewBanner = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_login_banner_1798533028532)
    } else null

    val previewLogo = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_pijar_icon_1798533026888)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Header Banner with brand emblem overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
            ) {
                AsyncImage(
                    model = R.drawable.img_login_banner_1798533028532,
                    contentDescription = stringResource(R.string.cd_login_banner),
                    placeholder = previewBanner,
                    error = previewBanner,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF042D22).copy(alpha = 0.55f),
                                    Color(0xFF073B2D).copy(alpha = 0.85f)
                                )
                            )
                        )
                )

                // Top server config action inside safe status bar area
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = "Database",
                                tint = Color(0xFFFDEBD3),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "DB: ${settings.databaseName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                onToggleThemeMode(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("login_theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (isDarkTheme) "Ganti ke tema terang" else "Ganti ke tema gelap",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = { showServerDialog = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("server_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Pengaturan Server",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Centered Brand Identity
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 8.dp,
                        color = Color(0xFF076447),
                        modifier = Modifier.size(68.dp)
                    ) {
                        AsyncImage(
                            model = R.drawable.img_pijar_icon_1798533026888,
                            contentDescription = stringResource(R.string.cd_app_logo),
                            placeholder = previewLogo,
                            error = previewLogo,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5F2E8)
                    )
                }
            }

            // Overlapping Login Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 20.dp)
                    .offset(y = (-24).dp),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column {
                        Text(
                            text = "Masuk Akun",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Autentikasi terhubung ke ${settings.loginEndpoint}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Server status banner
                    Surface(
                        onClick = { showServerDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = if (settings.isServerConfigured) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("connection_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (settings.isServerConfigured) {
                                    Icons.Rounded.Storage
                                } else {
                                    Icons.Outlined.CloudOff
                                },
                                contentDescription = "Status server",
                                tint = if (settings.isServerConfigured) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            val needsDbUser = settings.serverProtocol == ServerProtocol.MYSQL && settings.dbUser.isBlank()
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        !settings.isServerConfigured -> "Atur Koneksi Online / Lokal"
                                        needsDbUser -> "Lengkapi User & Password MySQL"
                                        else -> "Koneksi ${settings.connectionMode.label} • ${settings.serverProtocol.label}" +
                                            if (settings.shouldKnockBeforeConnect) " • Knock Aktif" else ""
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (settings.isServerConfigured) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                                Text(
                                    text = when {
                                        !settings.isServerConfigured ->
                                            "Ketuk untuk atur IP, Port, Knock & DB ${settings.databaseName}"
                                        needsDbUser ->
                                            "Ketuk untuk isi kredensial MySQL (${settings.displayAddress})"
                                        else ->
                                            "${settings.displayAddress} • DB: ${settings.databaseName}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (settings.isServerConfigured) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("User") },
                        placeholder = { Text("Masukkan user login") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = "User"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = pijarTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_user_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        placeholder = { Text("Masukkan password") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Password"
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.testTag("toggle_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showPassword) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (showPassword) "Sembunyikan password" else "Lihat password"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onLogin(username, password)
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = pijarTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_password_input")
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onLogin(username, password)
                        },
                        enabled = !isLoggingIn,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("login_submit_button")
                    ) {
                        if (isLoggingIn) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Memverifikasi...", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Text("Masuk (Online)", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = "atau",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    OutlinedButton(
                        onClick = { onEnterOffline(username) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("login_offline_button")
                    ) {
                        Text(
                            text = "Masuk Mode Offline (SQLite)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Text(
                text = "Koneksi SQLite lokal (${settings.databaseName}) + sinkronisasi otomatis berkala",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 16.dp)
            )
        }
    }

    if (showServerDialog) {
        ServerConnectionDialog(
            settings = settings,
            isTesting = isTestingConnection,
            connectionStatus = connectionTestStatus,
            onDismiss = {
                onClearConnectionStatus()
                showServerDialog = false
            },
            onSaveAndSync = { form ->
                onSaveConnection(form)
                showServerDialog = false
            },
            onTest = onTestConnection
        )
    }
}

@Composable
fun ServerConnectionDialog(
    settings: ConnectionSettings,
    isTesting: Boolean,
    connectionStatus: String?,
    onDismiss: () -> Unit,
    onSaveAndSync: (ConnectionFormData) -> Unit,
    onTest: (ConnectionFormData) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Koneksi Server",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "MySQL / HTTP • DB: ${settings.databaseName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KoneksiServerForm(
                    settings = settings,
                    isTesting = isTesting,
                    connectionStatus = connectionStatus,
                    onTest = onTest,
                    onSaveAndSync = onSaveAndSync,
                    saveButtonLabel = "Simpan"
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_server_dialog_button")
            ) {
                Text("Tutup")
            }
        }
    )
}

@Preview(name = "Login - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Login - Light", showBackground = true)
@Composable
private fun LoginScreenPreview() {
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    PijarMandiriTheme(darkTheme = isDark) {
        LoginScreen(
            settings = PreviewFixtures.settings,
            isDarkTheme = isDark,
            isLoggingIn = false,
            isTestingConnection = false,
            connectionTestStatus = null,
            onClearConnectionStatus = {},
            onToggleThemeMode = {},
            onLogin = { _, _ -> },
            onEnterOffline = {},
            onSaveConnection = {},
            onTestConnection = {}
        )
    }
}

