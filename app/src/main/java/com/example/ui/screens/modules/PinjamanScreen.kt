package com.example.ui.screens.modules

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.local.PeriodeKspEntity
import com.example.data.local.PinjamanDetailEntity
import com.example.ui.components.PijarModuleTopBar
import com.example.ui.components.PinjamanCategoryTabs
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.SymmetricCategoryTabBar
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme
import com.example.ui.theme.PijarTheme
import com.example.ui.util.formatNumberPlain
import com.example.ui.util.formatRupiah

private data class PinjamanMasterGroup(
    val key: String,
    val paketCode: Int,
    val tipeLabel: String,
    val periode: String,
    val rows: List<PinjamanDetailEntity>,
    val totalPinjaman: Long,
    val totalSetoran: Long,
    val lunasCount: Int,
    val belumCount: Int
)

private data class PinjamanMonthGroup(
    val key: String,
    val bulanLabel: String,
    val rows: List<PinjamanDetailEntity>,
    val totalPinjaman: Long,
    val totalSetoran: Long,
    val lunasCount: Int,
    val belumCount: Int
)

private fun displayPinjamanTipeName(tipe: String, paketCode: Int): String {
    return when (paketCode) {
        0 -> "Uang"
        1 -> "Toko"
        2 -> "Sembako"
        else -> tipe.lowercase().replaceFirstChar { it.uppercase() }.ifBlank { "Lainnya" }
    }
}

private fun matchesPinjamanPeriode(
    row: PinjamanDetailEntity,
    periode: PeriodeKspEntity?,
    exactMatch: Boolean
): Boolean {
    if (periode == null) return true
    val targetWkStr = periode.wk.trim()
    if (targetWkStr.isEmpty()) return true
    val rowWkStr = row.periode.trim()
    if (rowWkStr.isEmpty()) return false

    val rowWkNum = rowWkStr.toIntOrNull()
    val targetWkNum = targetWkStr.toIntOrNull()
    return if (rowWkNum != null && targetWkNum != null) {
        if (exactMatch) rowWkNum == targetWkNum else rowWkNum <= targetWkNum
    } else {
        if (exactMatch) rowWkStr == targetWkStr else rowWkStr <= targetWkStr
    }
}

@Composable
fun PinjamanScreen(
    pinjamanDetails: List<PinjamanDetailEntity>,
    periodeList: List<PeriodeKspEntity> = emptyList(),
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedFilter by remember { mutableStateOf("Semua") }
    var selectedPeriode by remember { mutableStateOf("") }
    val expandedState = remember { mutableStateMapOf<String, Boolean>() }

    val availablePeriodes = remember(periodeList, pinjamanDetails) {
        if (periodeList.isNotEmpty()) {
            periodeList
        } else {
            pinjamanDetails.map { it.periode }
                .filter { it.isNotBlank() }
                .distinct()
                .sortedByDescending { it.toIntOrNull() ?: Int.MIN_VALUE }
                .map { PeriodeKspEntity(wk = it) }
        }
    }

    val activePeriodeObj = remember(availablePeriodes, selectedPeriode) {
        availablePeriodes.firstOrNull { it.wk == selectedPeriode }
            ?: availablePeriodes.firstOrNull()
    }
    val activePeriodeWk = activePeriodeObj?.wk.orEmpty()
    val isExactPeriodeTab = selectedFilter != "Semua"

    // Filter semantics matching SQL:
    // - Semua: b.wk <= selectedPeriode AND a.nilai_pinjaman > 0
    // - Uang/Toko/Sembako: a.paket = 0/1/2 AND b.wk = selectedPeriode AND a.nilai_pinjaman > 0
    val filtered = remember(pinjamanDetails, selectedFilter, activePeriodeObj) {
        when (selectedFilter) {
            "Semua" -> pinjamanDetails.filter {
                it.totalPinjaman > 0L && matchesPinjamanPeriode(it, activePeriodeObj, exactMatch = false)
            }
            "Uang" -> pinjamanDetails.filter {
                it.paket == 0 && it.totalPinjaman > 0L && matchesPinjamanPeriode(it, activePeriodeObj, exactMatch = true)
            }
            "Toko" -> pinjamanDetails.filter {
                it.paket == 1 && it.totalPinjaman > 0L && matchesPinjamanPeriode(it, activePeriodeObj, exactMatch = true)
            }
            "Sembako" -> pinjamanDetails.filter {
                it.paket == 2 && it.totalPinjaman > 0L && matchesPinjamanPeriode(it, activePeriodeObj, exactMatch = true)
            }
            else -> pinjamanDetails
        }
    }

    val totalPinjamanFiltered = remember(filtered) { filtered.sumOf { it.totalPinjaman } }
    val totalSetoranFiltered = remember(filtered) { filtered.sumOf { it.totalSetoran } }
    val totalSisaFiltered = (totalPinjamanFiltered - totalSetoranFiltered).coerceAtLeast(0L)

    // Master-detail grouping for "Semua" tab: Tipe (paket ASC), then Periode (b.wk DESC)
    val masterGroups = remember(filtered, selectedFilter, activePeriodeWk) {
        if (selectedFilter != "Semua") {
            emptyList()
        } else {
            filtered.groupBy { it.paket to it.periode.ifBlank { activePeriodeWk } }
                .entries
                .sortedWith(
                    compareBy<Map.Entry<Pair<Int, String>, List<PinjamanDetailEntity>>> { it.key.first }
                        .thenByDescending { it.key.second.toIntOrNull() ?: Int.MIN_VALUE }
                        .thenByDescending { it.key.second }
                )
                .map { (keyPair, rows) ->
                    val (code, periodeWk) = keyPair
                    val label = displayPinjamanTipeName(rows.firstOrNull()?.tipe.orEmpty(), code)
                    val lunas = rows.count { it.status.equals("Lunas", ignoreCase = true) }
                    val belum = rows.size - lunas
                    PinjamanMasterGroup(
                        key = "ALL_${code}_${periodeWk.ifBlank { "ALL" }}",
                        paketCode = code,
                        tipeLabel = label,
                        periode = periodeWk,
                        rows = rows.sortedBy { it.tanggalSort },
                        totalPinjaman = rows.sumOf { it.totalPinjaman },
                        totalSetoran = rows.sumOf { it.totalSetoran },
                        lunasCount = lunas,
                        belumCount = belum
                    )
                }
        }
    }

    // Per-Bulan grouping exclusively for "Toko" tab (no outer Periode wrapper)
    val tokoMonthGroups = remember(filtered, selectedFilter, activePeriodeWk) {
        if (selectedFilter != "Toko") {
            emptyList()
        } else {
            filtered.groupBy { it.bulan.trim().ifBlank { "Tanpa Bulan" } }
                .entries
                .sortedBy { (_, rows) -> rows.minOfOrNull { it.tanggalSort } ?: Long.MAX_VALUE }
                .map { (bulanLabel, rows) ->
                    val sortedRows = rows.sortedBy { it.tanggalSort }
                    val lunas = sortedRows.count { it.status.equals("Lunas", ignoreCase = true) }
                    val belum = sortedRows.size - lunas
                    PinjamanMonthGroup(
                        key = "TOKO_${activePeriodeWk}_${bulanLabel}",
                        bulanLabel = bulanLabel,
                        rows = sortedRows,
                        totalPinjaman = sortedRows.sumOf { it.totalPinjaman },
                        totalSetoran = sortedRows.sumOf { it.totalSetoran },
                        lunasCount = lunas,
                        belumCount = belum
                    )
                }
        }
    }

    val flatSortedRows = remember(filtered, selectedFilter) {
        if (selectedFilter == "Uang" || selectedFilter == "Sembako") {
            filtered.sortedBy { it.tanggalSort }
        } else {
            emptyList()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PijarModuleTopBar(
                title = "Pinjaman",
                subtitle = "Total: ${formatRupiah(totalPinjamanFiltered)} • ${filtered.size} transaksi",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("refresh_pinjaman_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Muat ulang data pinjaman",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                val goldColor = PijarTheme.accents.gold

                // Compact Summary Strip (aligned to 12.dp rail, matches SimpananScreen)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = goldColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (activePeriodeObj != null) {
                                        "Total Pinjaman ($selectedFilter • ${activePeriodeObj.wk})"
                                    } else {
                                        "Total Pinjaman ($selectedFilter)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatRupiah(totalPinjamanFiltered),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = goldColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = goldColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${filtered.size} transaksi",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = goldColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (filtered.isNotEmpty()) {
                            Text(
                                text = "Total Bayar: ${formatRupiah(totalSetoranFiltered)} • Sisa: ${formatRupiah(totalSisaFiltered)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Symmetrical Category Tab Bar (Semua, Uang, Toko, Sembako) aligned to 12.dp
                SymmetricCategoryTabBar(
                    tabs = PinjamanCategoryTabs,
                    selectedKey = selectedFilter,
                    accentColor = goldColor,
                    horizontalPadding = 12.dp,
                    onSelect = { selectedFilter = it }
                )

                // Periode Filter Bar directly below the category tabs
                if (activePeriodeObj != null) {
                    PeriodeFilterBar(
                        periodes = availablePeriodes,
                        activePeriode = activePeriodeObj,
                        isExactPeriodeTab = isExactPeriodeTab,
                        accentColor = goldColor,
                        onSelectPeriode = { selectedPeriode = it }
                    )
                }

                // Body Content
                when {
                    isLoading && pinjamanDetails.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = goldColor)
                                Text(
                                    text = "Memuat rincian pinjaman...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    filtered.isEmpty() -> {
                        SimpleEmptyState(
                            icon = Icons.Outlined.RequestQuote,
                            title = "Belum Ada Data Pinjaman",
                            description = if (selectedFilter == "Semua") {
                                if (activePeriodeObj != null) {
                                    "Tidak ada rincian pinjaman s/d periode ${activePeriodeObj.wk}. Ketuk muat ulang untuk menarik data terbaru."
                                } else {
                                    "Ketuk ikon muat ulang di kanan atas untuk menarik rincian pinjaman dari bddhrd."
                                }
                            } else {
                                "Tidak ada rincian pinjaman $selectedFilter pada periode ${activePeriodeObj?.wk ?: "terpilih"}."
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 6.dp,
                                bottom = 24.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            when (selectedFilter) {
                                "Semua" -> {
                                    items(masterGroups, key = { it.key }) { group ->
                                        val isExpanded = expandedState[group.key] ?: true
                                        PinjamanMasterDetailCard(
                                            group = group,
                                            expanded = isExpanded,
                                            isSemuaTab = true,
                                            selectedPeriodeWk = group.periode.ifBlank { activePeriodeWk },
                                            accentColor = goldColor,
                                            onToggleExpand = { expandedState[group.key] = !isExpanded }
                                        )
                                    }
                                }
                                "Toko" -> {
                                    items(tokoMonthGroups, key = { it.key }) { monthGroup ->
                                        val isExpanded = expandedState[monthGroup.key] ?: true
                                        PinjamanMonthCard(
                                            group = monthGroup,
                                            expanded = isExpanded,
                                            accentColor = goldColor,
                                            onToggleExpand = { expandedState[monthGroup.key] = !isExpanded }
                                        )
                                    }
                                }
                                else -> {
                                    item(key = "FLAT_${selectedFilter}_${activePeriodeWk}") {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                            ),
                                            tonalElevation = 1.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            PinjamanTipeDetailTable(rows = flatSortedRows)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinjamanMasterDetailCard(
    group: PinjamanMasterGroup,
    expanded: Boolean,
    isSemuaTab: Boolean,
    selectedPeriodeWk: String,
    accentColor: Color,
    onToggleExpand: () -> Unit
) {
    val headerTitle = if (group.periode.isNotBlank()) {
        "Pinjaman ${group.tipeLabel} Periode ${group.periode}"
    } else {
        "Pinjaman ${group.tipeLabel}"
    }
    val sisa = (group.totalPinjaman - group.totalSetoran).coerceAtLeast(0L)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentColor.copy(alpha = 0.10f))
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Bayar ${formatRupiah(group.totalSetoran)} • Sisa ${formatRupiah(sisa)} • ${group.lunasCount} Lunas, ${group.belumCount} Belum",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Total ${group.tipeLabel} ${formatRupiah(group.totalPinjaman)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${group.rows.size} trx",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Tutup detail" else "Buka detail",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    if (isSemuaTab) {
                        PinjamanSemuaDetailTable(
                            rows = group.rows,
                            selectedPeriodeWk = selectedPeriodeWk,
                            accentColor = accentColor
                        )
                    } else {
                        PinjamanTipeDetailTable(rows = group.rows)
                    }
                }
            }
        }
    }
}

@Composable
private fun PinjamanMonthCard(
    group: PinjamanMonthGroup,
    expanded: Boolean,
    accentColor: Color,
    onToggleExpand: () -> Unit
) {
    val sisa = (group.totalPinjaman - group.totalSetoran).coerceAtLeast(0L)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .background(accentColor.copy(alpha = 0.10f))
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = group.bulanLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Bayar ${formatRupiah(group.totalSetoran)} • Sisa ${formatRupiah(sisa)} • ${group.lunasCount} Lunas, ${group.belumCount} Belum",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Total Toko ${formatRupiah(group.totalPinjaman)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${group.rows.size} trx",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Tutup detail" else "Buka detail",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    PinjamanTipeDetailTable(rows = group.rows)
                }
            }
        }
    }
}

/**
 * Table for "Semua" tab:
 * Columns: Tipe | Tgl | Bulan | Termin | Periode
 */
@Composable
private fun PinjamanSemuaDetailTable(
    rows: List<PinjamanDetailEntity>,
    selectedPeriodeWk: String,
    accentColor: Color
) {
    val hScroll = rememberScrollState()
    val wTipe = 78.dp
    val wTgl = 82.dp
    val wBulan = 84.dp
    val wTermin = 58.dp
    val wPeriode = 62.dp
    val padH = 12.dp
    val tableWidth = wTipe + wTgl + wBulan + wTermin + wPeriode + padH

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(hScroll)
    ) {
            Column(modifier = Modifier.width(tableWidth)) {
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tipe",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(wTipe).padding(horizontal = 3.dp)
                    )
                    Text(
                        text = "Tgl",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(wTgl).padding(horizontal = 3.dp)
                    )
                    Text(
                        text = "Bulan",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(wBulan).padding(horizontal = 3.dp)
                    )
                    Text(
                        text = "Termin",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(wTermin).padding(horizontal = 2.dp)
                    )
                    Text(
                        text = "Periode",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(wPeriode).padding(horizontal = 2.dp)
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                rows.forEachIndexed { idx, row ->
                    val rowBg = if (idx % 2 == 0) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                    }
                    val periodeText = selectedPeriodeWk.ifBlank { row.periode.ifBlank { "-" } }
                    Row(
                        modifier = Modifier
                            .background(rowBg)
                            .heightIn(min = 32.dp)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = displayPinjamanTipeName(row.tipe, row.paket),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(wTipe).padding(horizontal = 3.dp)
                        )
                        Text(
                            text = row.tanggal.ifBlank { "-" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(wTgl).padding(horizontal = 3.dp)
                        )
                        Text(
                            text = row.bulan.ifBlank { "-" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(wBulan).padding(horizontal = 3.dp)
                        )
                        Text(
                            text = "${row.termin}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.width(wTermin).padding(horizontal = 2.dp)
                        )
                        Text(
                            text = periodeText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.width(wPeriode).padding(horizontal = 2.dp)
                        )
                    }
                    if (idx < rows.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    }
                }
            }
        }
}

/**
 * Table for specific Pinjaman tabs (Uang, Toko, Sembako):
 * Columns: Tgl | Bulan | Termin | Total Pinjaman | Total Bayar | Status
 */
@Composable
private fun PinjamanTipeDetailTable(
    rows: List<PinjamanDetailEntity>
) {
    val hScroll = rememberScrollState()
    val wTgl = 78.dp
    val wBulan = 74.dp
    val wTermin = 52.dp
    val wPinjaman = 98.dp
    val wBayar = 94.dp
    val wStatus = 68.dp
    val padH = 12.dp
    val tableWidth = wTgl + wBulan + wTermin + wPinjaman + wBayar + wStatus + padH
    val sageColor = PijarTheme.accents.sage
    val belumColor = PijarTheme.accents.gold

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(hScroll)
    ) {
        Column(modifier = Modifier.width(tableWidth)) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tgl",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(wTgl).padding(horizontal = 3.dp)
                )
                Text(
                    text = "Bulan",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(wBulan).padding(horizontal = 3.dp)
                )
                Text(
                    text = "Termin",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(wTermin).padding(horizontal = 2.dp)
                )
                Text(
                    text = "Total Pinjaman",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(wPinjaman).padding(horizontal = 3.dp)
                )
                Text(
                    text = "Total Bayar",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(wBayar).padding(horizontal = 3.dp)
                )
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(wStatus).padding(horizontal = 2.dp)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            rows.forEachIndexed { idx, row ->
                val rowBg = if (idx % 2 == 0) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                }
                val isLunas = row.status.equals("Lunas", ignoreCase = true)
                val badgeColor = if (isLunas) sageColor else belumColor
                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .heightIn(min = 34.dp)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.tanggal.ifBlank { "-" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(wTgl).padding(horizontal = 3.dp)
                    )
                    Text(
                        text = row.bulan.ifBlank { "-" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(wBulan).padding(horizontal = 3.dp)
                    )
                    Text(
                        text = "${row.termin}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.width(wTermin).padding(horizontal = 2.dp)
                    )
                    Text(
                        text = formatNumberPlain(row.totalPinjaman),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.width(wPinjaman).padding(horizontal = 3.dp)
                    )
                    Text(
                        text = formatNumberPlain(row.totalSetoran),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.width(wBayar).padding(horizontal = 3.dp)
                    )
                    Box(
                        modifier = Modifier.width(wStatus),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isLunas) "Lunas" else "Belum",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = badgeColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                }
            }
        }
    }
}

@Preview(name = "Pinjaman - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Pinjaman - Light", showBackground = true)
@Composable
private fun PinjamanScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        PinjamanScreen(
            pinjamanDetails = PreviewFixtures.pinjamanDetails,
            periodeList = PreviewFixtures.periodeKspList,
            isLoading = false,
            onRefresh = {},
            onBack = {}
        )
    }
}
