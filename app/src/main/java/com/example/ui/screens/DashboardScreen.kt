package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Outbox
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectionSettings
import com.example.data.local.UserDashboardSummaryEntity
import com.example.data.repository.DashboardSummary
import com.example.data.sync.SyncState
import com.example.ui.DashboardModule
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.PijarTheme
import com.example.ui.util.formatRupiah
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme

private data class MenuItemSpec(
    val module: DashboardModule,
    val number: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String
)

@Composable
private fun rememberDashboardMenus(): List<MenuItemSpec> {
    val accents = PijarTheme.accents
    return listOf(
        MenuItemSpec(
            module = DashboardModule.KARYAWAN,
            number = "1",
            title = "Karyawan",
            subtitle = "Data anggota & SDM",
            icon = Icons.Rounded.Badge,
            accent = accents.teal,
            testTag = "menu_karyawan"
        ),
        MenuItemSpec(
            module = DashboardModule.SIMPANAN,
            number = "2",
            title = "Simpanan",
            subtitle = "Pokok, wajib, sukarela",
            icon = Icons.Rounded.AccountBalanceWallet,
            accent = accents.sage,
            testTag = "menu_simpanan"
        ),
        MenuItemSpec(
            module = DashboardModule.PINJAMAN,
            number = "3",
            title = "Pinjaman",
            subtitle = "Pengajuan & saldo aktif",
            icon = Icons.Rounded.RequestQuote,
            accent = accents.gold,
            testTag = "menu_pinjaman"
        ),
        MenuItemSpec(
            module = DashboardModule.ANGSURAN,
            number = "4",
            title = "Angsuran",
            subtitle = "Pembayaran cicilan",
            icon = Icons.Rounded.Payments,
            accent = accents.blue,
            testTag = "menu_angsuran"
        ),
        MenuItemSpec(
            module = DashboardModule.PENGAMBILAN,
            number = "5",
            title = "Pengambilan",
            subtitle = "Penarikan saldo simpanan",
            icon = Icons.Rounded.Outbox,
            accent = accents.coral,
            testTag = "menu_pengambilan"
        ),
        MenuItemSpec(
            module = DashboardModule.LAPORAN,
            number = "6",
            title = "Laporan",
            subtitle = "Rekap & ekspor data",
            icon = Icons.Rounded.Assessment,
            accent = accents.plum,
            testTag = "menu_laporan"
        ),
        MenuItemSpec(
            module = DashboardModule.SETTING,
            number = "7",
            title = "Setting",
            subtitle = "Server, sync & tema",
            icon = Icons.Rounded.Settings,
            accent = accents.slate,
            testTag = "menu_setting"
        )
    )
}

private val RESTRICTED_WITHOUT_KSP = setOf(
    DashboardModule.KARYAWAN,
    DashboardModule.LAPORAN,
    DashboardModule.SETTING
)

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    settings: ConnectionSettings,
    syncState: SyncState,
    hasKspFullAccess: Boolean,
    onOpenModule: (DashboardModule) -> Unit,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier,
    userSummary: UserDashboardSummaryEntity? = null,
    isRefreshingSummary: Boolean = false
) {
    val dashboardMenus = rememberDashboardMenus()
    val accents = PijarTheme.accents
    val simpananTotal = userSummary?.simpanan ?: 0L
    val ambilTotal = userSummary?.ambil ?: 0L
    val pinjamTotal = userSummary?.pinjam ?: 0L
    val bayarTotal = userSummary?.bayar ?: 0L
    val sisaTotal = userSummary?.sisa ?: 0L
    val saldoBersih = userSummary?.saldoBersih ?: 0L
    val saldoAkhir = saldoBersih - sisaTotal

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Dashboard",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Ringkasan & menu utama ${settings.databaseName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SyncStatusPill(
                        isSyncing = syncState.isSyncing,
                        isServerConfigured = settings.isServerConfigured,
                        pendingCount = summary.pendingSyncCount,
                        onClick = onSyncClick
                    )
                }
            }

            // Highlight Financial Summary Banner + Compact 2x2 Metric Mini Tiles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(accents.heroStart, accents.heroEnd)
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Saldo Akhir",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD5F2E8)
                                )
                                val badgeText = when {
                                    userSummary != null -> "UID: ${userSummary.uidKry}"
                                    isRefreshingSummary -> "Memuat..."
                                    else -> null
                                }
                                if (badgeText != null) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(7.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = formatRupiah(saldoAkhir),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    lineHeight = MaterialTheme.typography.headlineLarge.fontSize
                                ),
                                color = if (saldoAkhir < 0L) accents.negativeOnHero else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Saldo Bersih",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD5F2E8)
                                    )
                                    Text(
                                        text = formatRupiah(saldoBersih),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (saldoBersih < 0L) accents.negativeOnHero else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sisa Pinjaman",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFDEBD3)
                                    )
                                    Text(
                                        text = formatRupiah(sisaTotal),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricMiniTile(
                            label = "Total Simpanan",
                            value = formatRupiah(simpananTotal),
                            accentColor = accents.sage,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = "Total Pengambilan",
                            value = formatRupiah(ambilTotal),
                            accentColor = accents.coral,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricMiniTile(
                            label = "Total Pinjaman",
                            value = formatRupiah(pinjamTotal),
                            accentColor = accents.gold,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = "Total Angsuran",
                            value = formatRupiah(bayarTotal),
                            accentColor = accents.blue,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Section Title
            item {
                Text(
                    text = "Menu Utama",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // 7 Main Menu Cards (2x3 grid + full-width Setting card)
            item {
                val pairs = dashboardMenus.take(6).chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    pairs.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { item ->
                                val isEnabled = hasKspFullAccess || item.module !in RESTRICTED_WITHOUT_KSP
                                DashboardMenuGridCard(
                                    spec = item,
                                    enabled = isEnabled,
                                    onClick = { onOpenModule(item.module) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    // 7. Setting (full width anchored card)
                    val settingSpec = dashboardMenus.last()
                    val isSettingEnabled = hasKspFullAccess || settingSpec.module !in RESTRICTED_WITHOUT_KSP
                    Surface(
                        onClick = { onOpenModule(settingSpec.module) },
                        enabled = isSettingEnabled,
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isSettingEnabled) 0.7f else 0.35f)
                        ),
                        tonalElevation = if (isSettingEnabled) 1.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isSettingEnabled) 1f else 0.45f)
                            .testTag(settingSpec.testTag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(settingSpec.accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = settingSpec.icon,
                                    contentDescription = settingSpec.title,
                                    tint = settingSpec.accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${settingSpec.number}. ${settingSpec.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isSettingEnabled) {
                                        "Koneksi server, database ${settings.databaseName}, sinkron otomatis (${settings.syncIntervalMinutes} mnt)"
                                    } else {
                                        "Akses dinonaktifkan"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (isSettingEnabled) {
                                    Icons.AutoMirrored.Rounded.ArrowForwardIos
                                } else {
                                    Icons.Rounded.Lock
                                },
                                contentDescription = if (isSettingEnabled) null else "Menu terkunci",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(if (isSettingEnabled) 16.dp else 18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMenuGridCard(
    spec: MenuItemSpec,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 0.7f else 0.35f)
        ),
        tonalElevation = if (enabled) 1.dp else 0.dp,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .testTag(spec.testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(spec.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.title,
                        tint = spec.accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    if (enabled) {
                        Text(
                            text = spec.number,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Menu terkunci",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .size(14.dp)
                        )
                    }
                }
            }
            Column {
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (enabled) spec.subtitle else "Akses dinonaktifkan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(name = "Dashboard Penuh - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Dashboard Penuh - Light", showBackground = true)
@Composable
private fun DashboardScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        DashboardScreen(
            summary = PreviewFixtures.summary,
            settings = PreviewFixtures.settings,
            syncState = PreviewFixtures.syncState,
            hasKspFullAccess = true,
            onOpenModule = {},
            onSyncClick = {},
            userSummary = PreviewFixtures.userDashboardSummary
        )
    }
}

@Preview(name = "Dashboard Terbatas - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DashboardScreenRestrictedPreview() {
    PijarMandiriTheme(darkTheme = true) {
        DashboardScreen(
            summary = PreviewFixtures.summary,
            settings = PreviewFixtures.settings,
            syncState = PreviewFixtures.syncState,
            hasKspFullAccess = false,
            onOpenModule = {},
            onSyncClick = {},
            userSummary = PreviewFixtures.userDashboardSummary
        )
    }
}

