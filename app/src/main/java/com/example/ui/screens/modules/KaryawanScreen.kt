package com.example.ui.screens.modules

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.KaryawanEntity
import com.example.ui.components.PijarCard
import com.example.ui.components.PijarModuleTopBar
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.pijarTextFieldColors
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme

private enum class KaryawanSortColumn(val label: String, val width: Dp) {
    NIK("NIK", 82.dp),
    NAMA("Nama", 148.dp),
    DEPARTEMEN("Departemen", 104.dp),
    DIVISI("Divisi", 104.dp),
    JABATAN("Jabatan", 122.dp),
    TIPE("Tipe", 76.dp),
    STATUS("Status", 90.dp),
    ANGGOTA("Anggota", 68.dp)
}

private enum class KspFilter(val label: String) {
    ALL("Semua"),
    YA("Anggota KSP"),
    TIDAK("Non-KSP")
}

private enum class KaryawanViewMode { TABLE, CARD }

@Composable
fun KaryawanScreen(
    karyawanList: List<KaryawanEntity>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onLoadFoto: suspend (KaryawanEntity) -> Result<String>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var kspFilter by remember { mutableStateOf(KspFilter.ALL) }
    var selectedTipe by remember { mutableStateOf<String?>(null) }
    var sortColumn by remember { mutableStateOf<KaryawanSortColumn?>(null) }
    var sortAscending by remember { mutableStateOf(true) }
    var viewMode by remember { mutableStateOf(KaryawanViewMode.TABLE) }
    var detailItem by remember { mutableStateOf<KaryawanEntity?>(null) }

    val availableTipes = remember(karyawanList) {
        karyawanList.map { it.tipe.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    val kspCount = remember(karyawanList) {
        karyawanList.count { it.anggotaKsp.equals("Ya", ignoreCase = true) }
    }
    val nonKspCount = remember(karyawanList, kspCount) {
        karyawanList.size - kspCount
    }

    val queryMatched = remember(karyawanList, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            karyawanList
        } else {
            karyawanList.filter { item ->
                item.nik.contains(q, ignoreCase = true) ||
                    item.nama.contains(q, ignoreCase = true) ||
                    item.departemen.contains(q, ignoreCase = true) ||
                    item.divisi.contains(q, ignoreCase = true) ||
                    item.jabatan.contains(q, ignoreCase = true) ||
                    item.tipe.contains(q, ignoreCase = true) ||
                    item.statusHarian.contains(q, ignoreCase = true) ||
                    item.anggotaKsp.contains(q, ignoreCase = true)
            }
        }
    }

    val kspFilterCounts = remember(queryMatched, selectedTipe) {
        val scoped = if (selectedTipe == null) {
            queryMatched
        } else {
            queryMatched.filter { it.tipe.equals(selectedTipe, ignoreCase = true) }
        }
        val ya = scoped.count { it.anggotaKsp.equals("Ya", ignoreCase = true) }
        mapOf(
            KspFilter.ALL to scoped.size,
            KspFilter.YA to ya,
            KspFilter.TIDAK to (scoped.size - ya)
        )
    }

    val tipeFilterCounts = remember(queryMatched, kspFilter, availableTipes) {
        val scoped = when (kspFilter) {
            KspFilter.ALL -> queryMatched
            KspFilter.YA -> queryMatched.filter { it.anggotaKsp.equals("Ya", ignoreCase = true) }
            KspFilter.TIDAK -> queryMatched.filter { !it.anggotaKsp.equals("Ya", ignoreCase = true) }
        }
        availableTipes.associateWith { tipe ->
            scoped.count { it.tipe.equals(tipe, ignoreCase = true) }
        }
    }

    val filteredAndSorted = remember(
        queryMatched,
        kspFilter,
        selectedTipe,
        sortColumn,
        sortAscending
    ) {
        val filtered = queryMatched.filter { item ->
            val matchKsp = when (kspFilter) {
                KspFilter.ALL -> true
                KspFilter.YA -> item.anggotaKsp.equals("Ya", ignoreCase = true)
                KspFilter.TIDAK -> !item.anggotaKsp.equals("Ya", ignoreCase = true)
            }
            val matchTipe = selectedTipe == null || item.tipe.equals(selectedTipe, ignoreCase = true)
            matchKsp && matchTipe
        }

        val col = sortColumn
        if (col == null) {
            filtered
        } else {
            val cmp = Comparator<KaryawanEntity> { a, b ->
                val va = when (col) {
                    KaryawanSortColumn.NIK -> a.nik
                    KaryawanSortColumn.NAMA -> a.nama
                    KaryawanSortColumn.DEPARTEMEN -> a.departemen
                    KaryawanSortColumn.DIVISI -> a.divisi
                    KaryawanSortColumn.JABATAN -> a.jabatan
                    KaryawanSortColumn.TIPE -> a.tipe
                    KaryawanSortColumn.STATUS -> a.statusHarian
                    KaryawanSortColumn.ANGGOTA -> a.anggotaKsp
                }
                val vb = when (col) {
                    KaryawanSortColumn.NIK -> b.nik
                    KaryawanSortColumn.NAMA -> b.nama
                    KaryawanSortColumn.DEPARTEMEN -> b.departemen
                    KaryawanSortColumn.DIVISI -> b.divisi
                    KaryawanSortColumn.JABATAN -> b.jabatan
                    KaryawanSortColumn.TIPE -> b.tipe
                    KaryawanSortColumn.STATUS -> b.statusHarian
                    KaryawanSortColumn.ANGGOTA -> b.anggotaKsp
                }
                va.compareTo(vb, ignoreCase = true)
            }
            if (sortAscending) filtered.sortedWith(cmp) else filtered.sortedWith(cmp.reversed())
        }
    }

    val onHeaderClick: (KaryawanSortColumn) -> Unit = { col ->
        if (sortColumn != col) {
            sortColumn = col
            sortAscending = true
        } else if (sortAscending) {
            sortAscending = false
        } else {
            sortColumn = null
            sortAscending = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PijarModuleTopBar(
                title = "Karyawan",
                subtitle = "Total aktif: ${karyawanList.size} • KSP: $kspCount • Non-KSP: $nonKspCount",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("refresh_karyawan_button")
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
                                contentDescription = "Muat ulang data karyawan",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
        ) {
            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari NIK, nama, departemen, divisi, jabatan...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Cari karyawan"
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Hapus pencarian",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = pijarTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("karyawan_search_input")
            )

            // Dynamic Filter Chips (KSP + Tipe) with live total count per filter
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                items(KspFilter.entries) { filter ->
                    val count = kspFilterCounts[filter] ?: 0
                    FilterChip(
                        selected = kspFilter == filter,
                        onClick = { kspFilter = filter },
                        label = { Text("${filter.label} ($count)", maxLines = 1) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("filter_ksp_${filter.name.lowercase()}")
                    )
                }
                if (availableTipes.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .height(24.dp)
                                .width(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                    items(availableTipes) { tipe ->
                        val active = selectedTipe == tipe
                        val count = tipeFilterCounts[tipe] ?: 0
                        FilterChip(
                            selected = active,
                            onClick = { selectedTipe = if (active) null else tipe },
                            label = { Text("$tipe ($count)", maxLines = 1) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }

            // Result count & View Mode Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeFilterLabel = buildList {
                    if (kspFilter != KspFilter.ALL) add(kspFilter.label)
                    selectedTipe?.let { add(it) }
                }.joinToString(" • ")
                Text(
                    text = if (isLoading && karyawanList.isEmpty()) {
                        "Memuat dari bddhrd.karyawan..."
                    } else {
                        "Total: ${filteredAndSorted.size} dari ${karyawanList.size} aktif" +
                            (if (activeFilterLabel.isNotEmpty()) " ($activeFilterLabel)" else "") +
                            (sortColumn?.let { " • Urut ${it.label}" } ?: "")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ViewModeChip(
                            selected = viewMode == KaryawanViewMode.TABLE,
                            icon = Icons.Outlined.TableChart,
                            contentDescription = "Tampilan tabel",
                            onClick = { viewMode = KaryawanViewMode.TABLE },
                            testTag = "karyawan_mode_table"
                        )
                        ViewModeChip(
                            selected = viewMode == KaryawanViewMode.CARD,
                            icon = Icons.Outlined.ViewAgenda,
                            contentDescription = "Tampilan kartu",
                            onClick = { viewMode = KaryawanViewMode.CARD },
                            testTag = "karyawan_mode_card"
                        )
                    }
                }
            }

            // Main Content
            if (isLoading && karyawanList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Mengambil data karyawan aktif...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (filteredAndSorted.isEmpty()) {
                SimpleEmptyState(
                    icon = Icons.Outlined.Badge,
                    title = if (karyawanList.isEmpty()) "Belum Ada Data Karyawan" else "Tidak Ditemukan",
                    description = if (karyawanList.isEmpty()) {
                        "Ketuk ikon muat ulang di kanan atas untuk menarik data aktif dari bddhrd.karyawan."
                    } else {
                        "Tidak ada karyawan yang sesuai dengan pencarian atau filter saat ini."
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Crossfade(
                    targetState = viewMode,
                    animationSpec = tween(180),
                    label = "karyawan_view_mode",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { mode ->
                    when (mode) {
                        KaryawanViewMode.TABLE -> DynamicKaryawanTable(
                            items = filteredAndSorted,
                            sortColumn = sortColumn,
                            sortAscending = sortAscending,
                            onHeaderClick = onHeaderClick,
                            onOpenDetail = { detailItem = it }
                        )
                        KaryawanViewMode.CARD -> DynamicKaryawanCards(
                            items = filteredAndSorted,
                            onOpenDetail = { detailItem = it }
                        )
                    }
                }
            }
        }
    }

    detailItem?.let { item ->
        KaryawanDetailDialog(
            karyawan = item,
            onLoadFoto = onLoadFoto,
            onDismiss = { detailItem = null }
        )
    }
}

@Composable
private fun ViewModeChip(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DynamicKaryawanTable(
    items: List<KaryawanEntity>,
    sortColumn: KaryawanSortColumn?,
    sortAscending: Boolean,
    onHeaderClick: (KaryawanSortColumn) -> Unit,
    onOpenDetail: (KaryawanEntity) -> Unit
) {
    val hScroll = rememberScrollState()
    val actionWidth = 78.dp
    val horizontalPad = 12.dp
    val tableWidth = remember {
        KaryawanSortColumn.entries.fold(actionWidth + horizontalPad) { acc, col -> acc + col.width }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(hScroll)
        ) {
            Column(
                modifier = Modifier
                    .width(tableWidth)
                    .fillMaxHeight()
            ) {
                // Soft Tinted Header Row (compact, no rigid vertical borders)
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 6.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KaryawanSortColumn.entries.forEach { col ->
                        val isSorted = sortColumn == col
                        Row(
                            modifier = Modifier
                                .width(col.width)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onHeaderClick(col) }
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = col.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSorted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isSorted) {
                                Icon(
                                    imageVector = if (sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                    contentDescription = if (sortAscending) "Urut naik" else "Urut turun",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(actionWidth)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Action",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Compact Zebra-Striped Rows
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                        val rowBg = if (index % 2 == 0) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
                        }
                        val isKsp = item.anggotaKsp.equals("Ya", ignoreCase = true)

                        Column {
                            Row(
                                modifier = Modifier
                                    .background(rowBg)
                                    .clickable { onOpenDetail(item) }
                                    .heightIn(min = 38.dp)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                    .testTag("karyawan_row_${item.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // NIK (nomer)
                                Text(
                                    text = item.nik.ifBlank { "-" },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(KaryawanSortColumn.NIK.width)
                                        .padding(horizontal = 4.dp)
                                )
                                // Nama (no photo in list)
                                Text(
                                    text = item.nama.ifBlank { "-" },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(KaryawanSortColumn.NAMA.width)
                                        .padding(horizontal = 4.dp)
                                )
                                // Departemen
                                Text(
                                    text = item.departemen.ifBlank { "-" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(KaryawanSortColumn.DEPARTEMEN.width)
                                        .padding(horizontal = 4.dp)
                                )
                                // Divisi
                                Text(
                                    text = item.divisi.ifBlank { "-" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(KaryawanSortColumn.DIVISI.width)
                                        .padding(horizontal = 4.dp)
                                )
                                // Jabatan
                                Text(
                                    text = item.jabatan.ifBlank { "-" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(KaryawanSortColumn.JABATAN.width)
                                        .padding(horizontal = 4.dp)
                                )
                                // Tipe pill
                                Box(
                                    modifier = Modifier
                                        .width(KaryawanSortColumn.TIPE.width)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    DynamicPillBadge(
                                        text = item.tipe.ifBlank { "-" },
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        compact = true
                                    )
                                }
                                // Status Harian pill
                                Box(
                                    modifier = Modifier
                                        .width(KaryawanSortColumn.STATUS.width)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    DynamicPillBadge(
                                        text = item.statusHarian.ifBlank { "-" },
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        compact = true
                                    )
                                }
                                // Anggota KSP pill
                                Box(
                                    modifier = Modifier
                                        .width(KaryawanSortColumn.ANGGOTA.width)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    DynamicPillBadge(
                                        text = if (isKsp) "Ya" else "Tidak",
                                        containerColor = if (isKsp) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (isKsp) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        compact = true
                                    )
                                }
                                // Action (Detail)
                                Box(
                                    modifier = Modifier.width(actionWidth),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        onClick = { onOpenDetail(item) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("karyawan_detail_btn_${item.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Visibility,
                                                contentDescription = "Detail ${item.nama}",
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Detail",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DynamicKaryawanCards(
    items: List<KaryawanEntity>,
    onOpenDetail: (KaryawanEntity) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { it.id }) { item ->
                val isKsp = item.anggotaKsp.equals("Ya", ignoreCase = true)
                PijarCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("karyawan_card_${item.id}"),
                    onClick = { onOpenDetail(item) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.nama.ifBlank { "-" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "NIK: ${item.nik.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            DynamicPillBadge(
                                text = if (isKsp) "KSP: Ya" else "KSP: Tidak",
                                containerColor = if (isKsp) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isKsp) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (item.departemen.isNotBlank()) {
                                DynamicPillBadge(
                                    text = item.departemen,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (item.divisi.isNotBlank()) {
                                DynamicPillBadge(
                                    text = item.divisi,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.jabatan.isNotBlank()) {
                                DynamicPillBadge(
                                    text = item.jabatan,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            if (item.tipe.isNotBlank()) {
                                DynamicPillBadge(
                                    text = item.tipe,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.statusHarian.isNotBlank()) {
                                DynamicPillBadge(
                                    text = item.statusHarian,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun DynamicPillBadge(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    compact: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(if (compact) 6.dp else 8.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 4.dp
            )
        )
    }
}

@Composable
private fun KaryawanDetailDialog(
    karyawan: KaryawanEntity,
    onLoadFoto: suspend (KaryawanEntity) -> Result<String>,
    onDismiss: () -> Unit
) {
    var fotoSource by remember(karyawan.id) { mutableStateOf(karyawan.fotoSource) }
    var isLoadingFoto by remember(karyawan.id) { mutableStateOf(false) }

    LaunchedEffect(karyawan.id, karyawan.fotoSource) {
        if (fotoSource.isBlank() && !karyawan.remoteId.isNullOrBlank()) {
            isLoadingFoto = true
            onLoadFoto(karyawan).onSuccess { loaded ->
                if (loaded.isNotBlank()) {
                    fotoSource = loaded
                }
            }
            isLoadingFoto = false
        }
    }

    val imageModel = remember(fotoSource) {
        resolveCoilImageModel(fotoSource)
    }
    val isKsp = karyawan.anggotaKsp.equals("Ya", ignoreCase = true)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .testTag("karyawan_detail_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header with close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Detail Karyawan",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup dialog"
                        )
                    }
                }

                // Portrait Photo + Primary Name & KSP Status
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        when {
                            isLoadingFoto -> Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            imageModel != null -> AsyncImage(
                                model = imageModel,
                                contentDescription = "Foto ${karyawan.nama}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("karyawan_detail_foto")
                            )
                            else -> Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "Foto belum tersedia",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(54.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = karyawan.nama.ifBlank { "-" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DynamicPillBadge(
                            text = "NIK: ${karyawan.nik.ifBlank { "-" }}",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                        DynamicPillBadge(
                            text = if (isKsp) "Anggota KSP: Ya" else "Anggota KSP: Tidak",
                            containerColor = if (isKsp) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (isKsp) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                // Complete Columns List from bddhrd.karyawan SQL
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        DetailInfoRow("UID", karyawan.remoteId?.ifBlank { "-" } ?: "-")
                        DetailInfoDivider()
                        DetailInfoRow("NIK (Nomer)", karyawan.nik.ifBlank { "-" })
                        DetailInfoDivider()
                        DetailInfoRow("Nama", karyawan.nama.ifBlank { "-" })
                        DetailInfoDivider()
                        DetailInfoRow("Departemen", karyawan.departemen.ifBlank { "-" })
                        DetailInfoDivider()
                        DetailInfoRow("Divisi", karyawan.divisi.ifBlank { "-" })
                        DetailInfoDivider()
                        DetailInfoRow("Jabatan", karyawan.jabatan.ifBlank { "-" })
                        DetailInfoDivider()
                        DetailInfoRow("Tipe", karyawan.tipe.ifBlank { "-" })
                        DetailInfoDivider()
                        DetailInfoRow("Status Harian", karyawan.statusHarian.ifBlank { "-" })
                        DetailInfoDivider()
                        DetailInfoRow("Anggota KSP", if (isKsp) "Ya" else "Tidak")
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("karyawan_detail_close_button")
                ) {
                    Text("Tutup")
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.62f)
        )
    }
}

@Composable
private fun DetailInfoDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Preview(name = "Karyawan - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Karyawan - Light", showBackground = true)
@Composable
private fun KaryawanScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        KaryawanScreen(
            karyawanList = PreviewFixtures.karyawanList,
            isLoading = false,
            onRefresh = {},
            onLoadFoto = { Result.success("") },
            onBack = {}
        )
    }
}

