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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.data.local.PinjamanEntity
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

@Composable
fun PinjamanScreen(
    pinjamanList: List<PinjamanEntity>,
    karyawanList: List<KaryawanEntity>,
    onSave: (KaryawanEntity, Long, Double, Int, String) -> Unit,
    onDelete: (PinjamanEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showAddDialog by remember { mutableStateOf(false) }
    val totalSisa = remember(pinjamanList) {
        pinjamanList.filter { it.status == "Aktif" }.sumOf { it.sisaPinjaman }
    }

    Scaffold(
        topBar = {
            PijarModuleTopBar(
                title = "Pinjaman",
                subtitle = "Sisa aktif: ${formatRupiah(totalSisa)}",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_pinjaman_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah Pinjaman")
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
                val goldColor = PijarTheme.accents.gold
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = goldColor.copy(alpha = 0.14f),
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
                                text = "Total Sisa Pinjaman Aktif",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatRupiah(totalSisa),
                                style = MaterialTheme.typography.headlineSmall,
                                color = goldColor
                            )
                        }
                        Text(
                            text = "${pinjamanList.count { it.status == "Aktif" }} aktif",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (pinjamanList.isEmpty()) {
                    SimpleEmptyState(
                        icon = Icons.Outlined.RequestQuote,
                        title = "Belum Ada Pinjaman",
                        description = if (karyawanList.isEmpty()) {
                            "Tambahkan data karyawan terlebih dahulu sebelum mencatat pinjaman."
                        } else {
                            "Ketuk tombol + untuk mencatat pengajuan pinjaman karyawan."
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
                        items(pinjamanList, key = { it.id }) { item ->
                            val paidAmount = (item.totalKewajiban - item.sisaPinjaman).coerceAtLeast(0L)
                            val progress = if (item.totalKewajiban > 0L) {
                                (paidAmount.toFloat() / item.totalKewajiban.toFloat()).coerceIn(0f, 1f)
                            } else 0f

                            PijarCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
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
                                            Text(
                                                text = "Pokok ${formatRupiah(item.nominalPokok)} • Bunga ${item.bungaPersen}% • ${item.tenorBulan} bln",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (item.status == "Lunas") {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            }
                                        ) {
                                            Text(
                                                text = item.status,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (item.status == "Lunas") {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        IconButton(onClick = { onDelete(item) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Hapus",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = if (item.status == "Lunas") {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            PijarTheme.accents.gold
                                        },
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Sisa: ${formatRupiah(item.sisaPinjaman)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = formatDateShort(item.tanggalPengajuan),
                                            style = MaterialTheme.typography.bodySmall,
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

    if (showAddDialog) {
        PinjamanFormDialog(
            karyawanList = karyawanList,
            onDismiss = { showAddDialog = false },
            onSave = { k, pokok, bunga, tenor, ket ->
                onSave(k, pokok, bunga, tenor, ket)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PinjamanFormDialog(
    karyawanList: List<KaryawanEntity>,
    onDismiss: () -> Unit,
    onSave: (KaryawanEntity, Long, Double, Int, String) -> Unit
) {
    var selectedKaryawan by remember { mutableStateOf(karyawanList.firstOrNull()) }
    var nominalText by remember { mutableStateOf("") }
    var bungaText by remember { mutableStateOf("0") }
    var tenorText by remember { mutableStateOf("12") }
    var keterangan by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pinjaman Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KaryawanDropdownField(
                    karyawanList = karyawanList,
                    selectedKaryawan = selectedKaryawan,
                    onSelect = { selectedKaryawan = it }
                )
                OutlinedTextField(
                    value = nominalText,
                    onValueChange = { nominalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal Pokok (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pinjaman_nominal_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bungaText,
                        onValueChange = { bungaText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Bunga (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tenorText,
                        onValueChange = { tenorText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Tenor (Bln)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    label = { Text("Keperluan (opsional)") },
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
                    val pokok = parseDigitsToLong(nominalText)
                    val bunga = bungaText.toDoubleOrNull() ?: 0.0
                    val tenor = tenorText.toIntOrNull() ?: 0
                    when {
                        emp == null -> errorMsg = "Pilih karyawan terlebih dahulu."
                        pokok <= 0L -> errorMsg = "Nominal pokok harus lebih dari 0."
                        tenor <= 0 -> errorMsg = "Tenor minimal 1 bulan."
                        else -> onSave(emp, pokok, bunga, tenor, keterangan.trim())
                    }
                },
                modifier = Modifier.testTag("save_pinjaman_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Preview(name = "Pinjaman - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Pinjaman - Light", showBackground = true)
@Composable
private fun PinjamanScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        PinjamanScreen(
            pinjamanList = PreviewFixtures.pinjamanList,
            karyawanList = PreviewFixtures.karyawanList,
            onSave = { _, _, _, _, _ -> },
            onDelete = {},
            onBack = {}
        )
    }
}

