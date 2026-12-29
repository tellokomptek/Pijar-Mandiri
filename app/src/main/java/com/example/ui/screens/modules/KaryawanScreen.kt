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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.KaryawanEntity
import com.example.ui.components.PijarCard
import com.example.ui.components.PijarModuleTopBar
import com.example.ui.components.RecordSyncChip
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.pijarTextFieldColors
import com.example.ui.util.formatDateShort

@Composable
fun KaryawanScreen(
    karyawanList: List<KaryawanEntity>,
    onSave: (KaryawanEntity) -> Unit,
    onDelete: (KaryawanEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<KaryawanEntity?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }

    val filtered = remember(karyawanList, searchQuery) {
        if (searchQuery.isBlank()) karyawanList
        else karyawanList.filter {
            it.nama.contains(searchQuery, ignoreCase = true) ||
                it.nik.contains(searchQuery, ignoreCase = true) ||
                it.departemen.contains(searchQuery, ignoreCase = true) ||
                it.jabatan.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            PijarModuleTopBar(
                title = "Karyawan",
                subtitle = "${karyawanList.size} anggota terdaftar di bddhrd",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_karyawan_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah Karyawan")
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama, NIK, jabatan...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Cari") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = pijarTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .testTag("karyawan_search_input")
                )

                if (filtered.isEmpty()) {
                    SimpleEmptyState(
                        icon = Icons.Outlined.Badge,
                        title = if (searchQuery.isBlank()) "Belum Ada Data Karyawan" else "Tidak Ditemukan",
                        description = if (searchQuery.isBlank()) {
                            "Ketuk tombol + untuk menambah karyawan baru ke database bddhrd."
                        } else {
                            "Tidak ada karyawan yang cocok dengan kata kunci '$searchQuery'."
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
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = item.nama.take(2).uppercase(),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = item.nama,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            RecordSyncChip(item.syncStatus)
                                        }
                                        Text(
                                            text = "NIK: ${item.nik} • ${item.jabatan}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    text = item.departemen.ifBlank { "Umum" },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (item.statusAktif) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.errorContainer
                                                }
                                            ) {
                                                Text(
                                                    text = if (item.statusAktif) "Aktif" else "Nonaktif",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (item.statusAktif) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onErrorContainer
                                                    },
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = formatDateShort(item.tanggalMasuk),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.align(Alignment.CenterVertically)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            editingItem = item
                                            showFormDialog = true
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit ${item.nama}",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDelete(item) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus ${item.nama}",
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

    if (showFormDialog) {
        KaryawanFormDialog(
            initial = editingItem,
            onDismiss = { showFormDialog = false },
            onSave = {
                onSave(it)
                showFormDialog = false
            }
        )
    }
}

@Composable
private fun KaryawanFormDialog(
    initial: KaryawanEntity?,
    onDismiss: () -> Unit,
    onSave: (KaryawanEntity) -> Unit
) {
    var nik by remember { mutableStateOf(initial?.nik ?: "") }
    var nama by remember { mutableStateOf(initial?.nama ?: "") }
    var jabatan by remember { mutableStateOf(initial?.jabatan ?: "") }
    var departemen by remember { mutableStateOf(initial?.departemen ?: "") }
    var noHp by remember { mutableStateOf(initial?.noHp ?: "") }
    var statusAktif by remember { mutableStateOf(initial?.statusAktif ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Karyawan" else "Edit Karyawan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nik,
                    onValueChange = { nik = it },
                    label = { Text("NIK") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("karyawan_nik_input")
                )
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("karyawan_nama_input")
                )
                OutlinedTextField(
                    value = jabatan,
                    onValueChange = { jabatan = it },
                    label = { Text("Jabatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = departemen,
                    onValueChange = { departemen = it },
                    label = { Text("Departemen / Divisi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noHp,
                    onValueChange = { noHp = it },
                    label = { Text("No. HP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Status Aktif", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = statusAktif, onCheckedChange = { statusAktif = it })
                }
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
                    if (nik.isBlank() || nama.isBlank()) {
                        errorMsg = "NIK dan Nama wajib diisi."
                    } else {
                        onSave(
                            KaryawanEntity(
                                id = initial?.id ?: 0L,
                                nik = nik.trim(),
                                nama = nama.trim(),
                                jabatan = jabatan.trim().ifBlank { "Staf" },
                                departemen = departemen.trim().ifBlank { "Umum" },
                                noHp = noHp.trim(),
                                tanggalMasuk = initial?.tanggalMasuk ?: System.currentTimeMillis(),
                                statusAktif = statusAktif,
                                remoteId = initial?.remoteId
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_karyawan_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
