package com.example.ui.screens.modules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AngsuranEntity
import com.example.data.local.PinjamanEntity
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
fun AngsuranScreen(
    angsuranList: List<AngsuranEntity>,
    activePinjamanList: List<PinjamanEntity>,
    onSave: (PinjamanEntity, Long, String) -> Unit,
    onDelete: (AngsuranEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showAddDialog by remember { mutableStateOf(false) }
    val totalAngsuran = remember(angsuranList) { angsuranList.sumOf { it.nominalBayar } }

    Scaffold(
        topBar = {
            PijarModuleTopBar(
                title = "Angsuran",
                subtitle = "Terkumpul: ${formatRupiah(totalAngsuran)}",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_angsuran_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Catat Angsuran")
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
                val blueColor = PijarTheme.accents.blue
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = blueColor.copy(alpha = 0.14f),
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
                                text = "Total Pembayaran Angsuran",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatRupiah(totalAngsuran),
                                style = MaterialTheme.typography.headlineSmall,
                                color = blueColor
                            )
                        }
                        Text(
                            text = "${angsuranList.size} cicilan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (angsuranList.isEmpty()) {
                    SimpleEmptyState(
                        icon = Icons.Outlined.Payments,
                        title = "Belum Ada Angsuran",
                        description = if (activePinjamanList.isEmpty()) {
                            "Tidak ada pinjaman aktif saat ini. Tambahkan pinjaman di menu Pinjaman terlebih dahulu."
                        } else {
                            "Ketuk tombol + untuk mencatat pembayaran angsuran karyawan."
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
                        items(angsuranList, key = { it.id }) { item ->
                            PijarCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = PijarTheme.accents.blue.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "#${item.angsuranKe}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PijarTheme.accents.blue,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 12.dp)
                                    ) {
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
                                            text = "Angsuran ke-${item.angsuranKe} • ${formatDateShort(item.tanggalBayar)}",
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
                                        text = formatRupiah(item.nominalBayar),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PijarTheme.accents.blue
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
        AngsuranFormDialog(
            activePinjamanList = activePinjamanList,
            onDismiss = { showAddDialog = false },
            onSave = { pinjaman, nominal, ket ->
                onSave(pinjaman, nominal, ket)
                showAddDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AngsuranFormDialog(
    activePinjamanList: List<PinjamanEntity>,
    onDismiss: () -> Unit,
    onSave: (PinjamanEntity, Long, String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedPinjaman by remember { mutableStateOf(activePinjamanList.firstOrNull()) }
    var nominalText by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Angsuran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedPinjaman?.let { "${it.namaKaryawan} (Sisa ${formatRupiah(it.sisaPinjaman)})" } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Pinjaman Aktif") },
                        placeholder = { Text(if (activePinjamanList.isEmpty()) "Tidak ada pinjaman aktif" else "Pilih...") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        activePinjamanList.forEach { p ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(p.namaKaryawan, fontWeight = FontWeight.SemiBold)
                                        Text("Sisa: ${formatRupiah(p.sisaPinjaman)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                },
                                onClick = {
                                    selectedPinjaman = p
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = nominalText,
                    onValueChange = { nominalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal Bayar (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("angsuran_nominal_input")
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
                    val p = selectedPinjaman
                    val bayar = parseDigitsToLong(nominalText)
                    when {
                        p == null -> errorMsg = "Pilih pinjaman aktif terlebih dahulu."
                        bayar <= 0L -> errorMsg = "Nominal angsuran harus lebih dari 0."
                        else -> onSave(p, bayar, keterangan.trim())
                    }
                },
                modifier = Modifier.testTag("save_angsuran_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Preview(name = "Angsuran - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Angsuran - Light", showBackground = true)
@Composable
private fun AngsuranScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        AngsuranScreen(
            angsuranList = PreviewFixtures.angsuranList,
            activePinjamanList = PreviewFixtures.pinjamanList.filter { it.status == "Aktif" },
            onSave = { _, _, _ -> },
            onDelete = {},
            onBack = {}
        )
    }
}

