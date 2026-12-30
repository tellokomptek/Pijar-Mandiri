package com.example.ui.screens.modules

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.repository.DashboardSummary
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.PijarCard
import com.example.ui.components.PijarModuleTopBar
import com.example.ui.theme.PijarTheme
import com.example.ui.util.formatDateTime
import com.example.ui.util.formatRupiah
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.preview.PreviewFixtures
import com.example.ui.theme.PijarMandiriTheme

@Composable
fun LaporanScreen(
    summary: DashboardSummary,
    simpananPokok: Long,
    simpananWajib: Long,
    simpananSukarela: Long,
    databaseName: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    fun shareReport() {
        val reportText = buildString {
            appendLine("=== LAPORAN PIJAR MANDIRI ===")
            appendLine("Database: $databaseName")
            appendLine("Waktu: ${formatDateTime(System.currentTimeMillis())}")
            appendLine()
            appendLine("Karyawan Aktif: ${summary.activeEmployees}")
            appendLine("Total Simpanan: ${formatRupiah(summary.totalSimpanan)}")
            appendLine("  - Pokok: ${formatRupiah(simpananPokok)}")
            appendLine("  - Wajib: ${formatRupiah(simpananWajib)}")
            appendLine("  - Sukarela: ${formatRupiah(simpananSukarela)}")
            appendLine("Total Pengambilan: ${formatRupiah(summary.totalPengambilan)}")
            appendLine("Saldo Simpanan Bersih: ${formatRupiah(summary.saldoSimpananBersih)}")
            appendLine()
            appendLine("Total Pinjaman Pokok: ${formatRupiah(summary.totalPinjamanPokok)}")
            appendLine("Sisa Pinjaman Aktif: ${formatRupiah(summary.totalSisaPinjaman)}")
            appendLine("Total Angsuran Masuk: ${formatRupiah(summary.totalAngsuran)}")
            appendLine("Antrean Belum Sinkron: ${summary.pendingSyncCount} data")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Pijar Mandiri ($databaseName)")
            putExtra(Intent.EXTRA_TEXT, reportText)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Laporan"))
    }

    Scaffold(
        topBar = {
            PijarModuleTopBar(
                title = "Laporan",
                subtitle = "Rekapitulasi real-time $databaseName",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { shareReport() },
                        modifier = Modifier.testTag("share_report_top_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "Bagikan Laporan")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    val accents = PijarTheme.accents
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricMiniTile(
                            label = "Karyawan Aktif",
                            value = "${summary.activeEmployees}",
                            accentColor = accents.teal,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = "Saldo Bersih",
                            value = formatRupiah(summary.saldoSimpananBersih),
                            accentColor = accents.sage,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    val accents = PijarTheme.accents
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricMiniTile(
                            label = "Sisa Pinjaman",
                            value = formatRupiah(summary.totalSisaPinjaman),
                            accentColor = accents.gold,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = "Total Angsuran",
                            value = formatRupiah(summary.totalAngsuran),
                            accentColor = accents.blue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Savings Composition Chart
                item {
                    val accents = PijarTheme.accents
                    PijarCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Komposisi Simpanan",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val maxVal = maxOf(simpananPokok, simpananWajib, simpananSukarela, 1L)
                            ReportBarRow("Pokok", simpananPokok, maxVal, accents.teal)
                            ReportBarRow("Wajib", simpananWajib, maxVal, accents.sage)
                            ReportBarRow("Sukarela", simpananSukarela, maxVal, accents.gold)
                        }
                    }
                }

                // Cashflow Comparison Chart
                item {
                    val accents = PijarTheme.accents
                    PijarCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Ringkasan Arus Kas Koperasi",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val maxFlow = maxOf(
                                summary.totalSimpanan,
                                summary.totalPengambilan,
                                summary.totalPinjamanPokok,
                                summary.totalAngsuran,
                                1L
                            )
                            ReportBarRow("Simpanan Masuk", summary.totalSimpanan, maxFlow, accents.sage)
                            ReportBarRow("Angsuran Masuk", summary.totalAngsuran, maxFlow, accents.blue)
                            ReportBarRow("Pinjaman Keluar", summary.totalPinjamanPokok, maxFlow, accents.gold)
                            ReportBarRow("Pengambilan", summary.totalPengambilan, maxFlow, accents.coral)
                        }
                    }
                }

                item {
                    Button(
                        onClick = { shareReport() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("export_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Bagikan",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bagikan Ringkasan Laporan")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportBarRow(
    label: String,
    value: Long,
    maxValue: Long,
    barColor: Color
) {
    val ratio = if (maxValue > 0L) (value.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f) else 0f
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatRupiah(value),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
            if (ratio > 0f) {
                drawRoundRect(
                    color = barColor,
                    size = Size(width = (size.width * ratio).coerceAtLeast(size.height), height = size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
            }
        }
    }
}

@Preview(name = "Laporan - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Laporan - Light", showBackground = true)
@Composable
private fun LaporanScreenPreview() {
    PijarMandiriTheme(darkTheme = isSystemInDarkTheme()) {
        LaporanScreen(
            summary = PreviewFixtures.summary,
            simpananPokok = 45_000_000L,
            simpananWajib = 80_500_000L,
            simpananSukarela = 60_000_000L,
            databaseName = "bddhrd",
            onBack = {}
        )
    }
}

