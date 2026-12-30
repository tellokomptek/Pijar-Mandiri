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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Outbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.KaryawanEntity
import com.example.data.local.PengambilanEntity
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
fun PengambilanScreen(
    pengambilanList: List<PengambilanEntity>,
    karyawanList: List<KaryawanEntity>,
    getSaldoTersedia: suspend (Long) -> Long,
    onSave: (KaryawanEntity, String, Long, String) -> Unit,
    onDelete: (PengambilanEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showAddDialog by remember { mutableStateOf(false) }
    val totalAmbil = remember(pengambilanList) { pengambilanList.sumOf { it.nominal } }

    Scaffold(
        topBar = {
            PijarModuleTopBar(
                title = "Pengambilan",
                subtitle = "Total diambil: ${formatRupiah(totalAmbil)}",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_pengambilan_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Catat Pengambilan")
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
                val coralColor = PijarTheme.accents.coral
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = coralColor.copy(alpha = 0.14f),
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
                                text = "Total Pengambilan Simpanan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatRupiah(totalAmbil),
                                style = MaterialTheme.typography.headlineSmall,
                                color = coralColor
                            )
                        }
                        Text(
                            text = "${pengambilanList.size} transaksi",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (pengambilanList.isEmpty()) {
                    SimpleEmptyState(
                        icon = Icons.Outlined.Outbox,
                        title = "Belum Ada Pengambilan",
                        description = "Catat penarikan saldo simpanan karyawan. Sistem otomatis memeriksa saldo tersedia di bddhrd.",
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
                        items(pengambilanList, key = { it.id }) { item ->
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
                                        Text(
                                            text = "Dari ${item.jenisSimpanan} • ${formatDateShort(item.tanggal)}",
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
                                        text = "- ${formatRupiah(item.nominal)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PijarTheme.accents.coral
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
        PengambilanFormDialog(
            karyawanList = karyawanList,
            getSaldoTersedia = getSaldoTersedia,
            onDismiss = { showAddDialog = false },
            onSave = { emp, jenis, nom, ket ->
                onSave(emp, jenis, nom, ket)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PengambilanFormDialog(
    karyawanList: List<KaryawanEntity>,
    getSaldoTersedia: suspend (Long) -> Long,
    onDismiss: () -> Unit,
    onSave: (KaryawanEntity, String, Long, String) -> Unit
) {
    var selectedKaryawan by remember { mutableStateOf(karyawanList.firstOrNull()) }
    var selectedJenis by remember { mutableStateOf("Sukarela") }
    var nominalText by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("") }
    var availableSaldo by remember { mutableLongStateOf(0L) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedKaryawan) {
        availableSaldo = selectedKaryawan?.let { getSaldoTersedia(it.id) } ?: 0L
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pengambilan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KaryawanDropdownField(
                    karyawanList = karyawanList,
                    selectedKaryawan = selectedKaryawan,
                    onSelect = { selectedKaryawan = it }
                )
                if (selectedKaryawan != null) {
                    Text(
                        text = "Saldo simpanan tersedia: ${formatRupiah(availableSaldo)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Sukarela", "Wajib", "Pokok").forEach { jenis ->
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
                    label = { Text("Nominal Ambil (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pengambilan_nominal_input")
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
                    val nom = parseDigitsToLong(nominalText)
                    when {
                        emp == null -> errorMsg = "Pilih karyawan terlebih dahulu."
                        nom <= 0L -> errorMsg = "Nominal harus lebih dari 0."
                        nom > availableSaldo -> errorMsg = "Nominal melebihi saldo tersedia (${formatRupiah(availableSaldo)})."
                        else -> onSave(emp, selectedJenis, nom, keterangan.trim())
                    }
                },
                modifier = Modifier.testTag("save_pengambilan_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Preview(name = "Pengambilan - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Pengambilan - Light", showBackground = true)
@Composable
private fun PengambilanScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        PengambilanScreen(
            pengambilanList = PreviewFixtures.pengambilanList,
            karyawanList = PreviewFixtures.karyawanList,
            getSaldoTersedia = { 1_500_000L },
            onSave = { _, _, _, _ -> },
            onDelete = {},
            onBack = {}
        )
    }
}

