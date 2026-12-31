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
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Refresh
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
import com.example.data.local.SimpananDetailEntity
import com.example.ui.components.PijarModuleTopBar
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.SimpananCategoryTabs
import com.example.ui.components.SymmetricCategoryTabBar
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme
import com.example.ui.theme.PijarTheme
import com.example.ui.util.formatNumberPlain
import com.example.ui.util.formatRupiah

private data class SimpananMasterGroup(
    val key: String,
    val tipeCode: Int,
    val tipeLabel: String,
    val periode: String,
    val rows: List<SimpananDetailEntity>,
    val total: Long,
    val breakdownText: String
)

private fun displayTipeName(tipe: String, tipeCode: Int): String {
    return when (tipeCode) {
        0 -> "Pokok"
        1 -> "Wajib"
        2 -> "SHR"
        3 -> "Sukarela"
        4 -> "Sembako"
        else -> tipe.lowercase().replaceFirstChar { it.uppercase() }.ifBlank { "Lainnya" }
    }
}

private fun buildNominalBreakdown(rows: List<SimpananDetailEntity>): String {
    if (rows.isEmpty()) return "-"
    val grouped = rows.groupingBy { it.nilaiSimpanan }
        .eachCount()
        .toList()
        .sortedBy { it.first }
        .map { (nominal, count) -> "$count x ${formatNumberPlain(nominal)}" }
    return when (grouped.size) {
        1 -> grouped.first()
        2 -> "${grouped[0]} dan ${grouped[1]}"
        else -> grouped.dropLast(1).joinToString(", ") + " dan " + grouped.last()
    }
}

private fun matchesPeriodeCutoff(
    row: SimpananDetailEntity,
    periode: PeriodeKspEntity?
): Boolean {
    if (periode == null) return true
    if (periode.selesaiSort > 0L && row.tanggalSort > 0L) {
        return row.tanggalSort <= periode.selesaiSort
    }
    val rowYear = row.periode.toIntOrNull()
    val targetYear = periode.wk.toIntOrNull()
    if (rowYear != null && targetYear != null) {
        return rowYear <= targetYear
    }
    if (row.periode.isNotBlank() && periode.wk.isNotBlank()) {
        return row.periode <= periode.wk
    }
    return true
}

@Composable
fun SimpananScreen(
    simpananDetails: List<SimpananDetailEntity>,
    periodeList: List<PeriodeKspEntity> = emptyList(),
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedFilter by remember { mutableStateOf("Semua") }
    var selectedPeriode by remember { mutableStateOf("") }
    val expandedState = remember { mutableStateMapOf<String, Boolean>() }

    val availablePeriodes = remember(periodeList, simpananDetails) {
        if (periodeList.isNotEmpty()) {
            periodeList
        } else {
            simpananDetails.map { it.periode }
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
    val isExactPeriodeTab = selectedFilter == "SHR" || selectedFilter == "Sembako"

    // Apply exact SQL filter semantics per tab + selected periode
    val filtered = remember(simpananDetails, selectedFilter, activePeriodeObj) {
        when (selectedFilter) {
            "Semua" -> simpananDetails.filter {
                it.nilaiSimpanan > 0L && matchesPeriodeCutoff(it, activePeriodeObj)
            }
            "Pokok" -> simpananDetails.filter {
                it.tipeSimpanan == 0 && it.nilaiSimpanan > 0L && matchesPeriodeCutoff(it, activePeriodeObj)
            }
            "Wajib" -> simpananDetails.filter {
                it.tipeSimpanan == 1 && it.nilaiSimpanan > 0L && matchesPeriodeCutoff(it, activePeriodeObj)
            }
            "SHR" -> simpananDetails.filter {
                it.tipeSimpanan == 2 && it.nilaiSimpanan > 0L &&
                    (activePeriodeObj == null || it.periode == activePeriodeObj.wk)
            }
            "Sukarela" -> simpananDetails.filter {
                it.tipeSimpanan == 3 && it.nilaiSimpanan > 0L && matchesPeriodeCutoff(it, activePeriodeObj)
            }
            "Sembako" -> simpananDetails.filter {
                it.tipeSimpanan == 4 &&
                    (activePeriodeObj == null || it.periode == activePeriodeObj.wk)
            }
            else -> simpananDetails
        }
    }

    val totalFiltered = remember(filtered) { filtered.sumOf { it.nilaiSimpanan } }

    // Master groups:
    // - On Semua tab: grouped by (Tipe, Periode) -> Tipe ASC, Periode DESC
    // - On per-tipe tabs: grouped by Periode DESC
    val masterGroups = remember(filtered, selectedFilter) {
        if (selectedFilter == "Semua") {
            filtered.groupBy { it.tipeSimpanan to it.periode }
                .entries
                .sortedWith(
                    compareBy<Map.Entry<Pair<Int, String>, List<SimpananDetailEntity>>> { it.key.first }
                        .thenByDescending { it.key.second.toIntOrNull() ?: Int.MIN_VALUE }
                        .thenByDescending { it.key.second }
                )
                .map { (keyPair, rows) ->
                    val (code, periode) = keyPair
                    val label = displayTipeName(rows.firstOrNull()?.tipe.orEmpty(), code)
                    SimpananMasterGroup(
                        key = "ALL_${code}_${periode.ifBlank { "ALL" }}",
                        tipeCode = code,
                        tipeLabel = label,
                        periode = periode,
                        rows = rows,
                        total = rows.sumOf { it.nilaiSimpanan },
                        breakdownText = buildNominalBreakdown(rows)
                    )
                }
        } else {
            filtered.groupBy { it.periode }
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<SimpananDetailEntity>>> {
                        it.key.toIntOrNull() ?: Int.MIN_VALUE
                    }.thenByDescending { it.key }
                )
                .map { (periode, rows) ->
                    val code = rows.firstOrNull()?.tipeSimpanan ?: 0
                    val label = displayTipeName(rows.firstOrNull()?.tipe.orEmpty(), code)
                    SimpananMasterGroup(
                        key = "${selectedFilter}_${periode.ifBlank { "ALL" }}",
                        tipeCode = code,
                        tipeLabel = label,
                        periode = periode,
                        rows = rows,
                        total = rows.sumOf { it.nilaiSimpanan },
                        breakdownText = buildNominalBreakdown(rows)
                    )
                }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PijarModuleTopBar(
                title = "Simpanan",
                subtitle = "Total: ${formatRupiah(totalFiltered)} • ${filtered.size} transaksi",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("refresh_simpanan_button")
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
                                contentDescription = "Muat ulang data simpanan",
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
                val sageColor = PijarTheme.accents.sage

                // Compact Summary Strip (aligned to 12.dp rail, matches filtered detail rows)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = sageColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activePeriodeObj != null) {
                                    "Total Simpanan ($selectedFilter • ${activePeriodeObj.wk})"
                                } else {
                                    "Total Simpanan ($selectedFilter)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatRupiah(totalFiltered),
                                style = MaterialTheme.typography.headlineSmall,
                                color = sageColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = sageColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "${filtered.size} transaksi",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = sageColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Symmetrical Category Tab Bar (Semua, Pokok, Wajib, SHR, Sukarela, Sembako)
                SymmetricCategoryTabBar(
                    tabs = SimpananCategoryTabs,
                    selectedKey = selectedFilter,
                    accentColor = sageColor,
                    onSelect = { selectedFilter = it }
                )

                // Periode Filter Bar directly below the category tabs
                if (activePeriodeObj != null) {
                    PeriodeFilterBar(
                        periodes = availablePeriodes,
                        activePeriode = activePeriodeObj,
                        isExactPeriodeTab = isExactPeriodeTab,
                        accentColor = sageColor,
                        onSelectPeriode = { selectedPeriode = it }
                    )
                }

                // Body Content
                when {
                    isLoading && simpananDetails.isEmpty() -> {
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
                                CircularProgressIndicator(color = sageColor)
                                Text(
                                    text = "Memuat rincian simpanan...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    filtered.isEmpty() -> {
                        SimpleEmptyState(
                            icon = Icons.Outlined.AccountBalanceWallet,
                            title = "Belum Ada Data Simpanan",
                            description = if (selectedFilter == "Semua") {
                                if (activePeriodeObj != null) {
                                    "Tidak ada rincian simpanan s/d periode ${activePeriodeObj.wk}. Ketuk muat ulang untuk menarik data terbaru."
                                } else {
                                    "Ketuk ikon muat ulang di kanan atas untuk menarik rincian simpanan dari bddhrd."
                                }
                            } else {
                                "Tidak ada rincian simpanan $selectedFilter pada periode ${activePeriodeObj?.wk ?: "terpilih"}."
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
                            items(masterGroups, key = { it.key }) { group ->
                                val isExpanded = expandedState[group.key] ?: true
                                SimpananMasterDetailCard(
                                    group = group,
                                    expanded = isExpanded,
                                    showTipeColumn = false,
                                    accentColor = sageColor,
                                    onToggleExpand = { expandedState[group.key] = !isExpanded }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpananMasterDetailCard(
    group: SimpananMasterGroup,
    expanded: Boolean,
    showTipeColumn: Boolean,
    accentColor: Color,
    onToggleExpand: () -> Unit
) {
    val headerTitle = if (group.periode.isNotBlank()) {
        "Simpanan ${group.tipeLabel} Periode ${group.periode}"
    } else {
        "Simpanan ${group.tipeLabel}"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Master Header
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
                        text = "Jumlah ${group.breakdownText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Total ${group.tipeLabel} ${formatRupiah(group.total)}",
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

            // Detail Table (Tgl, Week, Bulan, Nilai Simpanan, Periode)
            AnimatedVisibility(visible = expanded) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    SimpananDetailTable(
                        rows = group.rows,
                        showTipeColumn = showTipeColumn,
                        accentColor = accentColor,
                        insideCard = true
                    )
                }
            }
        }
    }
}

@Composable
private fun SimpananDetailTable(
    rows: List<SimpananDetailEntity>,
    showTipeColumn: Boolean,
    accentColor: Color,
    insideCard: Boolean = false
) {
    val hScroll = rememberScrollState()
    val wTipe = 74.dp
    val wTgl = 78.dp
    val wWeek = 54.dp
    val wBulan = 72.dp
    val wNilai = 100.dp
    val wPeriode = 54.dp
    val padH = 12.dp
    val tableWidth = (if (showTipeColumn) wTipe else 0.dp) + wTgl + wWeek + wBulan + wNilai + wPeriode + padH

    val content: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScroll)
        ) {
            Column(modifier = Modifier.width(tableWidth)) {
                // Header Row
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showTipeColumn) {
                        Text(
                            text = "Tipe",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.width(wTipe).padding(horizontal = 3.dp)
                        )
                    }
                    Text(
                        text = "Tgl",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(wTgl).padding(horizontal = 3.dp)
                    )
                    Text(
                        text = "Week",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(wWeek).padding(horizontal = 2.dp)
                    )
                    Text(
                        text = "Bulan",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(wBulan).padding(horizontal = 3.dp)
                    )
                    Text(
                        text = "Nilai Simpanan",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(wNilai).padding(horizontal = 3.dp)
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

                // Data Rows (compact zebra striping)
                rows.forEachIndexed { idx, row ->
                    val rowBg = if (idx % 2 == 0) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                    }
                    Row(
                        modifier = Modifier
                            .background(rowBg)
                            .heightIn(min = 32.dp)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showTipeColumn) {
                            Text(
                                text = displayTipeName(row.tipe, row.tipeSimpanan),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(wTipe).padding(horizontal = 3.dp)
                            )
                        }
                        Text(
                            text = row.tanggal.ifBlank { "-" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(wTgl).padding(horizontal = 3.dp)
                        )
                        Text(
                            text = row.wk.ifBlank { "-" },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.width(wWeek).padding(horizontal = 2.dp)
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
                            text = formatNumberPlain(row.nilaiSimpanan),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(wNilai).padding(horizontal = 3.dp)
                        )
                        Text(
                            text = row.periode.ifBlank { "-" },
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

    if (insideCard) {
        content()
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            content()
        }
    }
}

@Preview(name = "Simpanan - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Simpanan - Light", showBackground = true)
@Composable
private fun SimpananScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        SimpananScreen(
            simpananDetails = PreviewFixtures.simpananDetails,
            periodeList = PreviewFixtures.periodeKspList,
            isLoading = false,
            onRefresh = {},
            onBack = {}
        )
    }
}
