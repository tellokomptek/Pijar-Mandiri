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
import androidx.compose.material.icons.outlined.Payments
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
import com.example.data.local.AngsuranDetailEntity
import com.example.data.local.PeriodeKspEntity
import com.example.ui.components.PijarModuleTopBar
import com.example.ui.components.PinjamanCategoryTabs
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.SymmetricCategoryTabBar
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme
import com.example.ui.theme.PijarTheme
import com.example.ui.util.formatNumberPlain
import com.example.ui.util.formatRupiah

private data class AngsuranMasterGroup(
    val key: String,
    val paketCode: Int,
    val tipeLabel: String,
    val uidPinjaman: String,
    val totalPinjaman: Long,
    val totalAngsuran: Long,
    val periode: String,
    val rows: List<AngsuranDetailEntity>
)

private fun displayAngsuranTipeName(tipe: String, paketCode: Int): String {
    return when (paketCode) {
        0 -> "Uang"
        1 -> "Toko"
        2 -> "Sembako"
        else -> tipe.lowercase().replaceFirstChar { it.uppercase() }.ifBlank { "Lainnya" }
    }
}

private fun matchesAngsuranPeriode(
    row: AngsuranDetailEntity,
    periode: PeriodeKspEntity?,
    exactMatch: Boolean
): Boolean {
    if (periode == null) return true
    val targetWkStr = periode.wk.trim()
    if (targetWkStr.isEmpty()) return true
    val rowWkStr = row.periodeWk.trim().ifBlank { row.periode.trim() }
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
fun AngsuranScreen(
    angsuranDetails: List<AngsuranDetailEntity>,
    periodeList: List<PeriodeKspEntity> = emptyList(),
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedFilter by remember { mutableStateOf("Semua") }
    var selectedPeriode by remember { mutableStateOf("") }
    val expandedState = remember { mutableStateMapOf<String, Boolean>() }

    val availablePeriodes = remember(periodeList, angsuranDetails) {
        if (periodeList.isNotEmpty()) {
            periodeList
        } else {
            angsuranDetails.map { it.periodeWk.ifBlank { it.periode } }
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
    // - Semua: b.wk <= selectedPeriode AND a.setoran > 0
    // - Uang/Toko/Sembako: a.paket = 0/1/2 AND b.wk = selectedPeriode AND a.setoran > 0
    val filtered = remember(angsuranDetails, selectedFilter, activePeriodeObj, isExactPeriodeTab) {
        when (selectedFilter) {
            "Semua" -> angsuranDetails.filter {
                it.setoran > 0L && matchesAngsuranPeriode(it, activePeriodeObj, exactMatch = false)
            }
            "Uang" -> angsuranDetails.filter {
                it.paket == 0 && it.setoran > 0L && matchesAngsuranPeriode(it, activePeriodeObj, exactMatch = true)
            }
            "Toko" -> angsuranDetails.filter {
                it.paket == 1 && it.setoran > 0L && matchesAngsuranPeriode(it, activePeriodeObj, exactMatch = true)
            }
            "Sembako" -> angsuranDetails.filter {
                it.paket == 2 && it.setoran > 0L && matchesAngsuranPeriode(it, activePeriodeObj, exactMatch = true)
            }
            else -> angsuranDetails
        }
    }

    val totalAngsuranFiltered = remember(filtered) { filtered.sumOf { it.setoran } }

    // Group:
    // - On "Semua": group by (paket, uidPinjaman) ordered by paket ASC, uidPinjaman ASC
    // - On per-tipe tabs: group by uidPinjaman ordered by uidPinjaman ASC
    val masterGroups = remember(filtered, selectedFilter, activePeriodeWk) {
        if (selectedFilter == "Semua") {
            filtered.groupBy { it.paket to it.uidPinjaman }
                .entries
                .sortedWith(
                    compareBy<Map.Entry<Pair<Int, String>, List<AngsuranDetailEntity>>> { it.key.first }
                        .thenBy { it.key.second.toLongOrNull() ?: Long.MAX_VALUE }
                        .thenBy { it.key.second }
                )
                .map { (keyPair, rows) ->
                    val (paketCode, uidPinj) = keyPair
                    val label = displayAngsuranTipeName(rows.firstOrNull()?.tipe.orEmpty(), paketCode)
                    val totalPinjaman = rows.firstOrNull()?.nilaiPinjaman ?: 0L
                    val groupPeriode = rows.map { it.periode.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .sorted()
                        .let { distinct ->
                            when {
                                distinct.isEmpty() -> activePeriodeWk
                                distinct.size == 1 -> distinct.first()
                                else -> distinct.last()
                            }
                        }
                    AngsuranMasterGroup(
                        key = "ALL_${paketCode}_${uidPinj}_${activePeriodeWk.ifBlank { "ALL" }}",
                        paketCode = paketCode,
                        tipeLabel = label,
                        uidPinjaman = uidPinj,
                        totalPinjaman = totalPinjaman,
                        totalAngsuran = rows.sumOf { it.setoran },
                        periode = groupPeriode,
                        rows = rows.sortedBy { it.tanggalSort }
                    )
                }
        } else {
            filtered.groupBy { it.uidPinjaman }
                .entries
                .sortedWith(
                    compareBy<Map.Entry<String, List<AngsuranDetailEntity>>> {
                        it.key.toLongOrNull() ?: Long.MAX_VALUE
                    }.thenBy { it.key }
                )
                .map { (uidPinj, rows) ->
                    val paketCode = rows.firstOrNull()?.paket ?: 0
                    val label = displayAngsuranTipeName(rows.firstOrNull()?.tipe.orEmpty(), paketCode)
                    val totalPinjaman = rows.firstOrNull()?.nilaiPinjaman ?: 0L
                    val groupPeriode = rows.map { it.periode.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .sorted()
                        .let { distinct ->
                            when {
                                distinct.isEmpty() -> activePeriodeWk
                                distinct.size == 1 -> distinct.first()
                                else -> distinct.last()
                            }
                        }
                    AngsuranMasterGroup(
                        key = "${selectedFilter}_${uidPinj}_${activePeriodeWk.ifBlank { "ALL" }}",
                        paketCode = paketCode,
                        tipeLabel = label,
                        uidPinjaman = uidPinj,
                        totalPinjaman = totalPinjaman,
                        totalAngsuran = rows.sumOf { it.setoran },
                        periode = groupPeriode,
                        rows = rows.sortedBy { it.tanggalSort }
                    )
                }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PijarModuleTopBar(
                title = "Angsuran",
                subtitle = "Total: ${formatRupiah(totalAngsuranFiltered)} • ${filtered.size} transaksi",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("refresh_angsuran_button")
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
                                contentDescription = "Muat ulang data angsuran",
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
                val blueColor = PijarTheme.accents.blue

                // Compact Summary Strip (aligned to 12.dp rail, matches Simpanan & Pinjaman)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = blueColor.copy(alpha = 0.14f),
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
                                        "Total Angsuran ($selectedFilter • ${activePeriodeObj.wk})"
                                    } else {
                                        "Total Angsuran ($selectedFilter)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatRupiah(totalAngsuranFiltered),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = blueColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = blueColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${filtered.size} transaksi",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = blueColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (masterGroups.isNotEmpty()) {
                            Text(
                                text = "${masterGroups.size} ID Pinjaman tercatat",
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
                    accentColor = blueColor,
                    horizontalPadding = 12.dp,
                    onSelect = { selectedFilter = it }
                )

                // Periode Filter Bar directly below the category tabs
                if (activePeriodeObj != null) {
                    PeriodeFilterBar(
                        periodes = availablePeriodes,
                        activePeriode = activePeriodeObj,
                        isExactPeriodeTab = isExactPeriodeTab,
                        accentColor = blueColor,
                        onSelectPeriode = { selectedPeriode = it }
                    )
                }

                // Body Content
                when {
                    isLoading && angsuranDetails.isEmpty() -> {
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
                                CircularProgressIndicator(color = blueColor)
                                Text(
                                    text = "Memuat rincian angsuran...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    filtered.isEmpty() -> {
                        SimpleEmptyState(
                            icon = Icons.Outlined.Payments,
                            title = "Belum Ada Data Angsuran",
                            description = if (selectedFilter == "Semua") {
                                if (activePeriodeObj != null) {
                                    "Tidak ada rincian angsuran s/d periode ${activePeriodeObj.wk}. Ketuk muat ulang untuk menarik data terbaru."
                                } else {
                                    "Ketuk ikon muat ulang di kanan atas untuk menarik rincian angsuran dari bddhrd."
                                }
                            } else {
                                "Tidak ada rincian angsuran $selectedFilter pada periode ${activePeriodeObj?.wk ?: "terpilih"}."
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
                                AngsuranMasterDetailCard(
                                    group = group,
                                    expanded = isExpanded,
                                    accentColor = blueColor,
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
private fun AngsuranMasterDetailCard(
    group: AngsuranMasterGroup,
    expanded: Boolean,
    accentColor: Color,
    onToggleExpand: () -> Unit
) {
    val periodeText = group.periode.ifBlank { "-" }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Master header: Tipe, ID Pinjaman, Total Pinjaman, Total Angsuran, Periode
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentColor.copy(alpha = 0.10f))
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = group.tipeLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = accentColor,
                            maxLines = 1
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = "ID Pinjaman: ${group.uidPinjaman}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Periode $periodeText",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Tutup detail" else "Buka detail",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Total Pinjaman",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatRupiah(group.totalPinjaman),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Total Angsuran (${group.rows.size} trx)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatRupiah(group.totalAngsuran),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Detail table: Tgl | Week | Bulan | Angsuran | Periode
            AnimatedVisibility(visible = expanded) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    AngsuranDetailTable(
                        rows = group.rows,
                        selectedPeriodeWk = group.periode
                    )
                }
            }
        }
    }
}

/**
 * Detail table for both "Semua" and per-tipe tabs:
 * Columns: Tgl | Week | Bulan | Angsuran | Periode
 */
@Composable
private fun AngsuranDetailTable(
    rows: List<AngsuranDetailEntity>,
    selectedPeriodeWk: String
) {
    val hScroll = rememberScrollState()
    val wTgl = 80.dp
    val wWeek = 60.dp
    val wBulan = 78.dp
    val wAngsuran = 102.dp
    val wPeriode = 58.dp
    val padH = 12.dp
    val tableWidth = wTgl + wWeek + wBulan + wAngsuran + wPeriode + padH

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
                    text = "Angsuran",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(wAngsuran).padding(horizontal = 3.dp)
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
                val periodeText = row.periode.ifBlank { selectedPeriodeWk.ifBlank { "-" } }
                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .heightIn(min = 32.dp)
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
                        text = formatNumberPlain(row.setoran),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.width(wAngsuran).padding(horizontal = 3.dp)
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

@Preview(name = "Angsuran - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Angsuran - Light", showBackground = true)
@Composable
private fun AngsuranScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        AngsuranScreen(
            angsuranDetails = PreviewFixtures.angsuranDetails,
            periodeList = PreviewFixtures.periodeKspList,
            isLoading = false,
            onRefresh = {},
            onBack = {}
        )
    }
}
