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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.KaryawanEntity
import com.example.data.local.SimpananEntity
import com.example.ui.components.KaryawanDropdownField
import com.example.ui.components.PijarCard
import com.example.ui.components.PijarModuleTopBar
import com.example.ui.components.RecordSyncChip
import com.example.ui.components.SimpleEmptyState
import com.example.ui.theme.PijarTheme
import com.example.ui.util.formatDateShort
import com.example.ui.util.formatRupiah
import com.example.ui.util.parseDigitsToLong
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme

private val jenisSimpananOptions = listOf("Semua", "Pokok", "Wajib", "Sukarela")

@Composable
fun SimpananScreen(
    simpananList: List<SimpananEntity>,
    karyawanList: List<KaryawanEntity>,
    onSave: (SimpananEntity) -> Unit,
    onDelete: (SimpananEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedFilter by remember { mutableStateOf("Semua") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(simpananList, selectedFilter) {
        if (selectedFilter == "Semua") simpananList
        else simpananList.filter { it.jenis.equals(selectedFilter, ignoreCase = true) }
    }
    val totalFiltered = remember(filtered) { filtered.sumOf { it.nominal } }

    Scaffold(
        topBar = {
            PijarModuleTopBar(
                title = "Simpanan",
                subtitle = "Total: ${formatRupiah(totalFiltered)}",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_simpanan_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah Simpanan")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                val sageColor = PijarTheme.accents.sage
                // Summary Strip
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = sageColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Simpanan ($selectedFilter)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatRupiah(totalFiltered),
                                style = MaterialTheme.typography.headlineSmall,
                                color = sageColor
                            )
                        }
                        Text(
                            text = "${filtered.size} transaksi",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(jenisSimpananOptions) { jenis ->
                        FilterChip(
                            selected = selectedFilter == jenis,
                            onClick = { selectedFilter = jenis },
                            label = { Text(jenis) }
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    SimpleEmptyState(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        title = "Belum Ada Transaksi Simpanan",
                        description = if (karyawanList.isEmpty()) {
                            "Tambahkan data karyawan terlebih dahulu, lalu catat setoran simpanan di sini."
                        } else {
                            "Ketuk tombol + untuk mencatat simpanan Pokok, Wajib, atau Sukarela."
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 8.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            PijarCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = item.namaKaryawan,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            RecordSyncChip(item.syncStatus)
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Simpanan ${item.jenis} • ${formatDateShort(item.tanggal)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (item.keterangan.isNotBlank()) {
                                            Text(
                                                text = item.keterangan,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatRupiah(item.nominal),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PijarTheme.accents.sage
                                    )
                                    IconButton(onClick = { onDelete(item) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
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

    if (showAddDialog) {
        SimpananFormDialog(
            karyawanList = karyawanList,
            onDismiss = { showAddDialog = false },
            onSave = {
                onSave(it)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SimpananFormDialog(
    karyawanList: List<KaryawanEntity>,
    onDismiss: () -> Unit,
    onSave: (SimpananEntity) -> Unit
) {
    var selectedKaryawan by remember { mutableStateOf(karyawanList.firstOrNull()) }
    var selectedJenis by remember { mutableStateOf("Wajib") }
    var nominalText by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Simpanan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KaryawanDropdownField(
                    karyawanList = karyawanList,
                    selectedKaryawan = selectedKaryawan,
                    onSelect = { selectedKaryawan = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Pokok", "Wajib", "Sukarela").forEach { jenis ->
                        FilterChip(
                            selected = selectedJenis == jenis,
                            onClick = { selectedJenis = jenis },
                            label = { Text(jenis) }
                        )
                    }
                }
                OutlinedTextField(
                    value = nominalText,
                    onValueChange = { nominalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("simpanan_nominal_input")
                )
                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    label = { Text("Keterangan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val emp = selectedKaryawan
                    val nominal = parseDigitsToLong(nominalText)
                    when {
                        emp == null -> errorMsg = "Pilih karyawan terlebih dahulu."
                        nominal <= 0L -> errorMsg = "Nominal harus lebih dari 0."
                        else -> onSave(
                            SimpananEntity(
                                karyawanId = emp.id,
                                namaKaryawan = emp.nama,
                                jenis = selectedJenis,
                                nominal = nominal,
                                tanggal = System.currentTimeMillis(),
                                keterangan = keterangan.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_simpanan_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Preview(name = "Simpanan - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Simpanan - Light", showBackground = true)
@Composable
private fun SimpananScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        SimpananScreen(
            simpananList = PreviewFixtures.simpananList,
            karyawanList = PreviewFixtures.karyawanList,
            onSave = {},
            onDelete = {},
            onBack = {}
        )
    }
}

