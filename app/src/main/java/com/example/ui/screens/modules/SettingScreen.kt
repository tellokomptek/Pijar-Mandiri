package com.example.ui.screens.modules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectionSettings
import com.example.data.local.SyncLogEntity
import com.example.data.local.ThemeMode
import com.example.data.repository.ConnectionFormData
import com.example.data.sync.SyncState
import com.example.ui.components.KoneksiServerForm
import com.example.ui.components.PijarCard
import com.example.ui.components.PijarModuleTopBar
import com.example.ui.components.ThemeModeSelector
import com.example.ui.util.formatDateTime
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme

private val syncIntervals = listOf(5, 15, 30, 60)

@Composable
fun SettingScreen(
    settings: ConnectionSettings,
    syncState: SyncState,
    syncLogs: List<SyncLogEntity>,
    pendingCount: Int,
    isTestingConnection: Boolean,
    connectionTestStatus: String?,
    onSaveConnection: (ConnectionFormData) -> Unit,
    onTestConnection: (ConnectionFormData) -> Unit,
    onSaveAutoSync: (enabled: Boolean, intervalMinutes: Int) -> Unit,
    onSyncNow: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            PijarModuleTopBar(
                title = "Setting",
                subtitle = "Koneksi server, bddhrd & sinkron otomatis",
                onBack = onBack
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Server & Database Config (Online / Lokal + Knock)
                item {
                    PijarCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Koneksi Server (Sama dengan Kayu)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Pilih Online (dengan Knock) atau Lokal • IP & Port sama, DB berbeda",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            KoneksiServerForm(
                                settings = settings,
                                isTesting = isTestingConnection,
                                connectionStatus = connectionTestStatus,
                                onTest = onTestConnection,
                                onSaveAndSync = onSaveConnection,
                                saveButtonLabel = "Simpan & Sinkron"
                            )
                        }
                    }
                }

                // Periodic Auto-Sync Config
                item {
                    PijarCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("Sinkronisasi Otomatis", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "SQLite ${settings.databaseName} ↔ Online",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = settings.autoSyncEnabled,
                                    onCheckedChange = { onSaveAutoSync(it, settings.syncIntervalMinutes) },
                                    modifier = Modifier.testTag("auto_sync_switch")
                                )
                            }

                            Text(
                                text = "Interval Sinkronisasi Berkala",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(syncIntervals) { mins ->
                                    FilterChip(
                                        selected = settings.syncIntervalMinutes == mins,
                                        onClick = { onSaveAutoSync(settings.autoSyncEnabled, mins) },
                                        label = { Text("$mins mnt") }
                                    )
                                }
                            }

                            Text(
                                text = "Status: ${syncState.lastResultMessage}\nAntrean belum sinkron: $pendingCount • Terakhir: ${formatDateTime(settings.lastSyncAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = onSyncNow,
                                enabled = !syncState.isSyncing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("setting_sync_now_button")
                            ) {
                                if (syncState.isSyncing) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Menyinkronkan...")
                                } else {
                                    Text("Sinkronisasi Sekarang")
                                }
                            }
                        }
                    }
                }

                // Appearance (Dark / Light / Sistem)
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Tema Tampilan", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Default Dark • dapat diubah ke Light atau Sistem",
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

                // Sync Logs Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Riwayat Sinkronisasi", style = MaterialTheme.typography.titleMedium)
                        }
                        if (syncLogs.isNotEmpty()) {
                            IconButton(onClick = onClearLogs) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Bersihkan riwayat")
                            }
                        }
                    }
                }

                if (syncLogs.isEmpty()) {
                    item {
                        PijarCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Belum ada riwayat sinkronisasi tercatat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(syncLogs, key = { it.id }) { log ->
                        PijarCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = when (log.status) {
                                        "SUKSES" -> MaterialTheme.colorScheme.primaryContainer
                                        "GAGAL" -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.secondaryContainer
                                    }
                                ) {
                                    Text(
                                        text = log.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (log.status) {
                                            "SUKSES" -> MaterialTheme.colorScheme.onPrimaryContainer
                                            "GAGAL" -> MaterialTheme.colorScheme.onErrorContainer
                                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = log.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatDateTime(log.timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Setting - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Setting - Light", showBackground = true)
@Composable
private fun SettingScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        SettingScreen(
            settings = PreviewFixtures.settings,
            syncState = PreviewFixtures.syncState,
            syncLogs = PreviewFixtures.syncLogs,
            pendingCount = 2,
            isTestingConnection = false,
            connectionTestStatus = null,
            onSaveConnection = {},
            onTestConnection = {},
            onSaveAutoSync = { _, _ -> },
            onSyncNow = {},
            onSelectThemeMode = {},
            onClearLogs = {},
            onBack = {}
        )
    }
}

