package com.example.helpers

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.ContextCompat
import com.example.data.local.GalaranItemEntity
import com.example.data.local.GalaranPaletEntity
import com.example.data.local.KayuLogEntity
import com.example.data.local.KayuMasukEntity
import com.example.data.local.PenerimaanDetailEntity
import com.example.data.local.PenerimaanEntity
import com.example.data.local.PenjualanEntity
import com.example.data.local.PenjualanKayuLogDetailEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * ============================================================================
 * KATEGORI 2: HELPER NON-DATABASE
 * Kumpulan fungsi utilitas kalkulasi volume kayu, format angka tabular,
 * generator kode nota/log/barcode 13 digit, validasi isian wajib (*),
 * serta pencetakan Struk Thermal (58mm/80mm) dan Dokumen A4 PDF.
 * ============================================================================
 */
object AppHelpers {

    private val indonesianLocale = Locale("in", "ID")
    private val decimalSymbols = DecimalFormatSymbols(indonesianLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    val TIPE_LOG_OPTIONS: List<String> = (2..10).map { "A$it" }
    val JENIS_KAYU_OPTIONS: List<String> = listOf("Bayur", "Jati", "Galaran", "Mahoni", "Standart")
    val LAIN_KAYU_OPTIONS: List<String> = listOf("Galaran", "Mahoni", "Standart")
    val PAPAN_BASAH_KAYU_OPTIONS: List<String> = listOf("Bayur", "Mahoni", "Tebal", "Jati", "Oak KE", "Oak KA")
    val KATEGORI_KAYU_LOG_OPTIONS: List<String> = listOf("-", "Kempleng")
    val GUDANG_OPTIONS: List<String> = listOf("KARANG ANYAR", "KECAPI")

    /**
     * Rumus cadangan volume log bila kombinasi (D, P) tidak ditemukan di `produksi.kayu_cbm`:
     * cbm = (D * D * P) / 200000
     * Menjamin nilai CBM tetap positif (> 0) untuk perkalian harga selama P > 0 dan D > 0.
     *
     * @param panjangM Panjang kayu (P)
     * @param diameterCm Diameter kayu (D)
     * @return Volume CBM valid (> 0 untuk dimensi positif)
     */
    fun calculateCbmLog(panjangM: Double, diameterCm: Double): Double {
        if (panjangM <= 0.0 || diameterCm <= 0.0) return 0.0
        val raw = (diameterCm * diameterCm * panjangM) / 200_000.0
        val rounded4 = (raw * 10_000.0).roundToLong() / 10_000.0
        return if (rounded4 > 0.0) rounded4 else raw.coerceAtLeast(0.0001)
    }

    /**
     * Rumus volume log kategori "Kempleng":
     * cbm = (D * P * panjangKayu) / 1_000_000
     */
    fun calculateCbmLogKempleng(
        panjang: Double,
        diameter: Double,
        panjangKayu: Double
    ): Double {
        if (panjang <= 0.0 || diameter <= 0.0 || panjangKayu <= 0.0) return 0.0
        val raw = (diameter * panjang * panjangKayu) / 1_000_000.0
        val rounded4 = (raw * 10_000.0).roundToLong() / 10_000.0
        return if (rounded4 > 0.0) rounded4 else raw.coerceAtLeast(0.0001)
    }

    /**
     * Membulatkan nilai CBM ke atas (round up / ceiling) menjadi 2 digit di belakang koma.
     * Menggunakan `BigDecimal.valueOf` agar bebas bias floating-point IEEE-754
     * (contoh: `0.14` tetap `0.14`, `0.1401` menjadi `0.15`, `0.118` menjadi `0.12`).
     */
    fun roundUpCbm2(cbm: Double): Double {
        if (!cbm.isFinite() || cbm <= 0.0) return 0.0
        return BigDecimal.valueOf(cbm)
            .setScale(2, RoundingMode.CEILING)
            .toDouble()
    }

    /**
     * Menjumlahkan daftar nilai CBM dengan pembulatan ke atas 2 desimal per item
     * menggunakan `BigDecimal` agar bebas drift floating-point (mis. 0.1 + 0.2 = 0.30).
     */
    fun sumCbmRoundUp2(values: Iterable<Double>): Double {
        var total = BigDecimal.ZERO
        for (v in values) {
            if (v.isFinite() && v > 0.0) {
                total = total.add(BigDecimal.valueOf(v).setScale(2, RoundingMode.CEILING))
            }
        }
        return total.setScale(2, RoundingMode.CEILING).toDouble()
    }

    fun formatCbmId(cbm: Double): String {
        return formatDecimalId(roundUpCbm2(cbm), 2)
    }

    /**
     * Menghitung total harga beli / harga jual dari `cbm_log` (dibulatkan ke atas 2 desimal terlebih dahulu)
     * dikalikan `harga_master_per_m3` (`produksi.kayu_harga`).
     */
    fun calculateHargaFromCbm(cbmLog: Double, hargaPerM3: Double): Double {
        if (!cbmLog.isFinite() || !hargaPerM3.isFinite() || cbmLog <= 0.0 || hargaPerM3 <= 0.0) return 0.0
        val roundedCbm = BigDecimal.valueOf(cbmLog).setScale(2, RoundingMode.CEILING)
        return roundedCbm
            .multiply(BigDecimal.valueOf(hargaPerM3))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    /**
     * Memformat angka dengan pemisah ribuan (.) dan koma desimal (,) yang mudah dibedakan pada grid.
     */
    fun formatDecimalId(value: Double, decimals: Int = 3): String {
        val pattern = buildString {
            append("#,##0")
            if (decimals > 0) {
                append('.')
                repeat(decimals) { append('0') }
            }
        }
        return DecimalFormat(pattern, decimalSymbols).format(value)
    }

    /**
     * Memformat nilai integer dengan pemisah ribuan (.).
     */
    fun formatIntId(value: Int): String {
        return DecimalFormat("#,##0", decimalSymbols).format(value)
    }

    /**
     * Memformat nominal Rupiah dengan pemisah ribuan Indonesia.
     */
    fun formatRupiahId(value: Double): String {
        return "Rp ${DecimalFormat("#,##0", decimalSymbols).format(value.roundToLong())}"
    }

    /**
     * Mengonversi tanggal yyyy-MM-dd menjadi informasi minggu (w53), label hari ("dd/MM Hari"),
     * dan label bulan ("Oktober 2026") untuk pengelompokan HAS-Grid.
     */
    data class DateGroupingInfo(
        val weekNumber: Int,
        val hariLabel: String,
        val wulanLabel: String
    )

    fun deriveDateGrouping(isoDate: String): DateGroupingInfo {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(isoDate) ?: Date()
            val cal = Calendar.getInstance(indonesianLocale).apply { time = date }
            val week = cal.get(Calendar.WEEK_OF_YEAR)
            val ddMm = SimpleDateFormat("dd/MM", Locale.US).format(date)
            val hari = SimpleDateFormat("EEEE", indonesianLocale).format(date)
                .replaceFirstChar { it.uppercase(indonesianLocale) }
            val wulan = SimpleDateFormat("MMMM yyyy", indonesianLocale).format(date)
                .replaceFirstChar { it.uppercase(indonesianLocale) }
            DateGroupingInfo(weekNumber = week, hariLabel = "$ddMm $hari", wulanLabel = wulan)
        } catch (_: Exception) {
            DateGroupingInfo(weekNumber = 1, hariLabel = isoDate, wulanLabel = "Periode Aktif")
        }
    }

    fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentTwoDigitYear(): String = SimpleDateFormat("yy", Locale.US).format(Date())

    fun extractYearFromIsoDate(isoDate: String): Pair<Int, String> {
        val yearDigits = isoDate.trim().take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
        val yearInt = yearDigits?.toIntOrNull() ?: Calendar.getInstance(indonesianLocale).get(Calendar.YEAR)
        val yy = (yearInt % 100).toString().padStart(2, '0')
        return yearInt to yy
    }

    fun notaPrefixForKayu(kayu: String): String = when (kayu.trim().lowercase(Locale.ROOT)) {
        "bayur" -> "TB"
        "jati" -> "TJ"
        "mahoni" -> "TM"
        "galaran" -> "TG"
        "standart" -> "TS"
        else -> "TK"
    }

    fun extractNotaSequence(kodeNota: String): Int? {
        val dashIdx = kodeNota.lastIndexOf('-')
        if (dashIdx < 0 || dashIdx >= kodeNota.length - 1) return null
        return kodeNota.substring(dashIdx + 1).trim().toIntOrNull()
    }

    /**
     * Menghasilkan nomor nota format resmi:
     * Prefix (`TB`/`TJ`/`TM`/`TG`/`TS`/`TK`) + 2 digit tahun + 3 digit nomor supplier + "-" + 4 digit nomor urut.
     */
    fun buildNotaCode(
        yearTwoDigits: String,
        supplierThreeDigits: String,
        nextSequence: Int,
        prefix: String = "TK"
    ): String {
        val cleanPrefix = prefix.trim().uppercase(Locale.ROOT).ifBlank { "TK" }
        val yy = yearTwoDigits.filter { it.isDigit() }.padStart(2, '0').takeLast(2)
        val supPadded = supplierThreeDigits.filter { it.isDigit() }.padStart(3, '0').takeLast(3)
        val seqPadded = nextSequence.coerceAtLeast(1).toString().padStart(4, '0')
        return "$cleanPrefix$yy$supPadded-$seqPadded"
    }

    /**
     * Menghasilkan nomor dokumen Penerimaan MDF sesuai format resmi:
     * "MDF" + 2 digit tahun + 3 digit kode supplier (`bahan.suppliers.code_`) + "-" + nomor urut (min 3 digit).
     * Contoh: "MDF26787-040".
     */
    fun buildMdfDocCode(
        yearTwoDigits: String,
        supplierThreeDigits: String,
        nextSequence: Int
    ): String {
        val yy = yearTwoDigits.filter { it.isDigit() }.padStart(2, '0').takeLast(2)
        val sup3 = supplierThreeDigits.filter { it.isDigit() }.padStart(3, '0').takeLast(3)
        val seqPadded = nextSequence.coerceAtLeast(1).toString().padStart(3, '0')
        return "MDF$yy$sup3-$seqPadded"
    }

    /**
     * Mengekstrak nomor urut integer di bagian akhir kode dokumen MDF (setelah `-`).
     * Contoh: "MDF26000-039" -> 39, "MDF26787-040" -> 40.
     */
    fun extractMdfSequence(kodeDokumen: String, yearTwoDigits: String? = null): Int? {
        val trimmed = kodeDokumen.trim().uppercase(Locale.ROOT)
        if (!trimmed.startsWith("MDF")) return null
        if (!yearTwoDigits.isNullOrBlank()) {
            val yy = yearTwoDigits.filter { it.isDigit() }.padStart(2, '0').takeLast(2)
            if (!trimmed.startsWith("MDF$yy")) return null
        }
        val dashIdx = trimmed.lastIndexOf('-')
        if (dashIdx < 0 || dashIdx >= trimmed.lastIndex) return null
        return trimmed.substring(dashIdx + 1).toIntOrNull()
    }

    /**
     * Mengembalikan prefix otomatis kode palet berdasarkan jenis kayu:
     * - Bayur -> R
     * - Jati -> T
     * - Tebal -> H
     * - Mahoni -> MH
     * - Oak KE -> KE
     * - Oak KA -> KA
     * - Galaran -> G
     */
    fun papanPaletPrefixForKayu(kayu: String): String {
        return when (kayu.trim().lowercase(Locale.ROOT)) {
            "bayur" -> "R"
            "jati" -> "T"
            "tebal" -> "H"
            "mahoni" -> "MH"
            "oak ke" -> "KE"
            "oak ka" -> "KA"
            "galaran" -> "G"
            else -> "G"
        }
    }

    /**
     * Mengekstrak angka urut dari kode palet sesuai prefix tertentu secara ketat
     * (contoh: "MH12" dengan prefix "MH" -> 12; "MH12" dengan prefix "H" -> null).
     */
    fun extractPaletNumberByPrefix(kodePalet: String, prefix: String): Int? {
        val clean = kodePalet.trim().uppercase(Locale.ROOT)
        val p = prefix.trim().uppercase(Locale.ROOT)
        if (clean.isEmpty() || p.isEmpty()) return null
        val match = Regex("^${Regex.escape(p)}(\\d+)$").matchEntire(clean) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    /**
     * Menghasilkan kode palet baru sesuai jenis kayu dan nomor berikutnya
     * (contoh: Bayur + 1 -> "R1", Mahoni + 1 -> "MH1", Tebal + 1 -> "H1", Jati + 1 -> "T1", Galaran + 1 -> "G1").
     */
    fun buildPaletCodeForKayu(kayu: String, nextNumber: Int): String {
        return "${papanPaletPrefixForKayu(kayu)}${nextNumber.coerceAtLeast(1)}"
    }

    /**
     * Mengekstrak angka dari kode palet Galaran (menghapus karakter non-angka).
     * Contoh: "G218" -> 218.
     */
    fun extractGalaranNumber(kodePalet: String): Int? {
        val digits = kodePalet.replace(Regex("[^0-9]+"), "")
        return digits.toIntOrNull()
    }

    /**
     * Menghasilkan kode palet Galaran baru format "G" + nomor terakhir + 1 (contoh: "G219").
     */
    fun buildGalaranPaletCode(nextNumber: Int): String {
        return buildPaletCodeForKayu("Galaran", nextNumber)
    }

    data class GalaranJadiMetrics(
        val tValue: Double,
        val pJadi: Double,
        val lJadi: Double,
        val tJadi: Double,
        val volum: Double,
        val ukuran: String
    )

    fun roundCbm6(value: Double): Double {
        if (!value.isFinite() || value <= 0.0) return 0.0
        return BigDecimal.valueOf(value)
            .setScale(6, RoundingMode.HALF_UP)
            .toDouble()
    }

    /**
     * Daftar ukuran `T` standar tabel harga `Galaran`, berurutan naik:
     * `120, 130, 150, 160, 170, 180, 190, 200, 210, 250`.
     */
    val DEFAULT_GALARAN_T_TIERS: List<Double> = listOf(
        120.0, 130.0, 150.0, 160.0, 170.0, 180.0, 190.0, 200.0, 210.0, 250.0
    )

    /**
     * Menghitung nilai `T` untuk `Galaran` dari panjang papan `P` sesuai tabel:
     * - `0 < P <= 120` -> `120`
     * - `130 < P <= 145` -> `130`; `145 < P < 150` -> `150`
     * - `210 < P <= 245` -> `210`; `245 < P < 250` -> `250`
     * - Nilai lainnya: turun ke bawah ke tier tabel terbesar yang `<= P`.
     */
    fun calculateGalaranT(
        panjangPapan: Double,
        availableTiers: List<Double> = DEFAULT_GALARAN_T_TIERS
    ): Double {
        if (!panjangPapan.isFinite() || panjangPapan <= 0.0) return 0.0
        val tiers = availableTiers
            .filter { it.isFinite() && it > 0.0 }
            .distinct()
            .sorted()
            .ifEmpty { DEFAULT_GALARAN_T_TIERS }
        if (panjangPapan <= tiers.first() + 1e-9) return tiers.first()

        val has130 = tiers.any { kotlin.math.abs(it - 130.0) < 1e-6 }
        val has150 = tiers.any { kotlin.math.abs(it - 150.0) < 1e-6 }
        if (has130 && has150 && panjangPapan > 130.0 + 1e-9 && panjangPapan < 150.0 - 1e-9) {
            return if (panjangPapan <= 145.0 + 1e-9) 130.0 else 150.0
        }
        val has210 = tiers.any { kotlin.math.abs(it - 210.0) < 1e-6 }
        val has250 = tiers.any { kotlin.math.abs(it - 250.0) < 1e-6 }
        if (has210 && has250 && panjangPapan > 210.0 + 1e-9 && panjangPapan < 250.0 - 1e-9) {
            return if (panjangPapan <= 245.0 + 1e-9) 210.0 else 250.0
        }
        return tiers.lastOrNull { it <= panjangPapan + 1e-9 } ?: tiers.first()
    }

    /**
     * Daftar ukuran `T` standar tabel harga papan (selain `Galaran`), berurutan naik:
     * `2.3, 2.5, 3, 3.5, 4, 4.5, 5.5, 6, 6.5, 7.5, 8, 9, 10, 12`.
     */
    val DEFAULT_PAPAN_T_TIERS: List<Double> = listOf(
        2.3, 2.5, 3.0, 3.5, 4.0, 4.5, 5.5, 6.0, 6.5, 7.5, 8.0, 9.0, 10.0, 12.0
    )

    /**
     * Mengambil daftar nilai `T` numerik dari aturan `produksi.papan_harga` aktif untuk jenis `kayu`,
     * atau fallback ke [DEFAULT_GALARAN_T_TIERS] (untuk `Galaran`) / [DEFAULT_PAPAN_T_TIERS] (selain `Galaran`).
     */
    fun extractPapanTTiers(kayu: String, rules: List<PapanHargaRule>): List<Double> {
        val cleanKayu = kayu.trim()
        val fallback = if (cleanKayu.equals("Galaran", ignoreCase = true) || cleanKayu.isBlank()) {
            DEFAULT_GALARAN_T_TIERS
        } else {
            DEFAULT_PAPAN_T_TIERS
        }
        if (cleanKayu.isBlank() || cleanKayu.equals("Jati", ignoreCase = true)) {
            return fallback
        }
        val parsed = rules
            .asSequence()
            .filter { it.papan.trim().equals(cleanKayu, ignoreCase = true) && it.hargaPerM3 > 0.0 }
            .mapNotNull { it.tipe.trim().replace(",", ".").toDoubleOrNull() }
            .filter { it.isFinite() && it > 0.0 }
            .distinct()
            .sorted()
            .toList()
        return parsed.ifEmpty { fallback }
    }

    /**
     * Menghitung nilai `T` untuk papan selain `Galaran` berdasarkan `t_jadi` (turun ke bawah sesuai tabel):
     * - Jika tabel memiliki tier dasar `2.3, 2.5, 3.0`:
     *   - `0 < t_jadi <= 2.3` -> `2.3`
     *   - `2.3 < t_jadi < 3.0` -> `2.5`
     * - Untuk nilai lainnya: pilih nilai tier terbesar yang `<= t_jadi` (contoh Bayur: `4.7 -> 4.5`, `5.0 -> 4.5`, `7.2 -> 6.5`, `11.5 -> 10`).
     */
    fun calculatePapanTFromTJadi(
        tJadi: Double,
        availableTiers: List<Double> = DEFAULT_PAPAN_T_TIERS
    ): Double {
        if (!tJadi.isFinite() || tJadi <= 0.0) return 0.0
        val tiers = availableTiers
            .filter { it.isFinite() && it > 0.0 }
            .distinct()
            .sorted()
            .ifEmpty { DEFAULT_PAPAN_T_TIERS }
        val hasBaseSpecialTiers = tiers.any { kotlin.math.abs(it - 2.3) < 1e-6 } &&
            tiers.any { kotlin.math.abs(it - 2.5) < 1e-6 } &&
            tiers.any { kotlin.math.abs(it - 3.0) < 1e-6 }
        if (hasBaseSpecialTiers) {
            if (tJadi <= 2.3 + 1e-9) return 2.3
            if (tJadi < 3.0 - 1e-9) return 2.5
        }
        return tiers.lastOrNull { it <= tJadi + 1e-9 } ?: tiers.first()
    }

    /**
     * Menentukan nilai `T`:
     * - `Galaran`: dihitung dari panjang papan (`p_jadi`) sesuai tier tabel [calculateGalaranT]
     * - Selain `Galaran`: dihitung dari `t_jadi` turun ke bawah sesuai tier tabel [calculatePapanTFromTJadi]
     */
    fun calculatePapanT(
        kayu: String,
        panjangPapan: Double,
        tJadi: Double,
        availableTTiers: List<Double>? = null
    ): Double {
        return if (kayu.trim().equals("Galaran", ignoreCase = true) || kayu.isBlank()) {
            calculateGalaranT(panjangPapan, availableTTiers ?: DEFAULT_GALARAN_T_TIERS)
        } else {
            calculatePapanTFromTJadi(tJadi, availableTTiers ?: DEFAULT_PAPAN_T_TIERS)
        }
    }

    private fun trimGalaranDim(value: Double): String {
        if (!value.isFinite()) return "0"
        return BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    /**
     * Menghitung turunan detail papan:
     * - `T`: `Galaran` = dari `P` sesuai tabel `Galaran`; selain `Galaran` = dari `t_jadi`
     * - `p_jadi` = `P`
     * - `l_jadi` = `(LA + LB) / 2`
     * - `t_jadi` = `(TA + TB) / 2`
     * - `volum` = `round(p_jadi * l_jadi * t_jadi / 1_000_000, 6)`
     * - `ukuran` = `p_jadi×l_jadi×t_jadi`
     */
    fun calculateGalaranMetrics(
        panjangPapan: Double,
        la: Double,
        lb: Double,
        ta: Double,
        tb: Double,
        kayu: String = "Galaran",
        availableTTiers: List<Double>? = null
    ): GalaranJadiMetrics {
        val pClean = panjangPapan.coerceAtLeast(0.0)
        val laClean = la.coerceAtLeast(0.0)
        val lbClean = lb.coerceAtLeast(0.0)
        val taClean = ta.coerceAtLeast(0.0)
        val tbClean = tb.coerceAtLeast(0.0)
        val pJadi = pClean
        val lJadi = (laClean + lbClean) / 2.0
        val tJadi = (taClean + tbClean) / 2.0
        val tVal = calculatePapanT(
            kayu = kayu,
            panjangPapan = pClean,
            tJadi = tJadi,
            availableTTiers = availableTTiers
        )
        val rawVolum = if (pJadi > 0.0 && lJadi > 0.0 && tJadi > 0.0) {
            (pJadi * lJadi * tJadi) / 1_000_000.0
        } else {
            0.0
        }
        val volum = roundCbm6(rawVolum)
        val ukuran = "${trimGalaranDim(pJadi)}×${trimGalaranDim(lJadi)}×${trimGalaranDim(tJadi)}"
        return GalaranJadiMetrics(
            tValue = tVal,
            pJadi = pJadi,
            lJadi = lJadi,
            tJadi = tJadi,
            volum = volum,
            ukuran = ukuran
        )
    }

    fun buildGalaranKodePapan(urut: Int, kodePalet: String): String {
        val seq = urut.coerceAtLeast(1)
        return "$seq${kodePalet.trim()}"
    }

    fun formatIsoToDdMmYyyy(isoDate: String): String {
        val clean = isoDate.trim()
        if (clean.length >= 10 && clean[4] == '-' && clean[7] == '-') {
            val yyyy = clean.substring(0, 4)
            val mm = clean.substring(5, 7)
            val dd = clean.substring(8, 10)
            return "$dd/$mm/$yyyy"
        }
        return clean
    }

    /**
     * Menghasilkan kode_log 5 digit:
     * Inisial ("Y" = Bayur, "Z" = Mahoni, "J" = Jati) + 4 digit nomor urut.
     */
    fun kayuInitial(kayu: String): String = when (kayu.trim().lowercase(Locale.ROOT)) {
        "bayur" -> "Y"
        "mahoni" -> "Z"
        "jati" -> "J"
        "galaran" -> "G"
        "standart" -> "S"
        else -> "Y"
    }

    fun buildKodeLog(kayu: String, nextSeq: Int): String {
        val init = kayuInitial(kayu)
        val padded = nextSeq.coerceAtLeast(1).toString().padStart(4, '0')
        return "$init$padded"
    }

    data class ParsedKodeLog(
        val prefix: String,
        val number: Int,
        val digitWidth: Int
    )

    private val KODE_LOG_REGEX = Regex("""^(.*?)(\d+)$""")

    fun parseKodeLogParts(kodeLog: String): ParsedKodeLog? {
        val clean = kodeLog.trim()
        if (clean.isEmpty()) return null
        val match = KODE_LOG_REGEX.find(clean) ?: return null
        val prefix = match.groupValues[1]
        val digits = match.groupValues[2]
        val number = digits.toIntOrNull() ?: return null
        return ParsedKodeLog(prefix = prefix, number = number, digitWidth = digits.length)
    }

    fun pickHighestKodeLog(candidates: Iterable<String>): ParsedKodeLog? {
        var best: ParsedKodeLog? = null
        for (candidate in candidates) {
            val parsed = parseKodeLogParts(candidate) ?: continue
            if (best == null || parsed.number > best.number) {
                best = parsed
            }
        }
        return best
    }

    fun formatIncrementedKodeLog(parsed: ParsedKodeLog, increment: Int = 1): String {
        val nextNum = (parsed.number + increment).coerceAtLeast(1)
        val padded = nextNum.toString().padStart(parsed.digitWidth, '0')
        return "${parsed.prefix}$padded"
    }

    fun nextKodeLogFromCandidates(
        kayu: String,
        candidates: Iterable<String>,
        offset: Int = 0
    ): String {
        val best = pickHighestKodeLog(candidates)
        return if (best != null) {
            formatIncrementedKodeLog(best, increment = 1 + offset)
        } else {
            buildKodeLog(kayu, 1 + offset)
        }
    }

    /**
     * Menghasilkan nilai default kolom `fcode` pada tabel `kayu_log`:
     * `trim(leading "0" from nomer)`.
     */
    fun buildKayuLogFcode(nomer: String): String {
        return nomer.trim().trimStart('0')
    }

    /**
     * Menghitung nilai `fcode` untuk baris `kayu_log` dari hasil `LEFT OUTER JOIN produksi.papat`:
     * jika `papat.nomer` tersedia maka dipakai `trim(leading "0" from papat.nomer)`,
     * jika `LEFT OUTER` tidak menemukan baris (`papatNomer == null`) dan kolom `fcode` nullable
     * maka dikembalikan `null`, atau fallback unik dari barcode/ID bila kolom `NOT NULL`.
     */
    fun resolveKayuLogFcode(
        papatNomer: String?,
        fallbackBarcode: String,
        detailId: Long,
        isColumnNullable: Boolean
    ): String? {
        val fromPapat = papatNomer?.takeIf { it.isNotBlank() }?.let { buildKayuLogFcode(it) }
        return when {
            !fromPapat.isNullOrBlank() -> fromPapat
            papatNomer != null && isColumnNullable -> ""
            isColumnNullable -> null
            else -> buildKayuLogFcode(fallbackBarcode).ifBlank { detailId.toString() }
        }
    }

    /**
     * Menghasilkan nilai default kolom `kode` pada tabel `kayu_log`:
     * `concat("KB/", ID)`.
     */
    fun buildKayuLogKode(detailId: Long): String {
        return "KB/$detailId"
    }

    /**
     * Menghasilkan nilai kolom `nomer` pada tabel `kayu_log` dari ID baris `kayu_log`:
     * `concat("25", lpad(ID, 10, "0"), "0")`.
     */
    fun buildKayuLogNomer(detailId: Long): String {
        val paddedId = detailId.coerceAtLeast(0L).toString().padStart(10, '0')
        return "25${paddedId}0"
    }

    /**
     * Menghasilkan nilai default kolom `keterangan` pada tabel `kayu_log`:
     * ```
     * Fungsi: <nama_supplier>
     * Disimpan: <KARANG ANYAR / KECAPI>
     * Dibongkar: <lokasi>
     * Beli dari: <nama_supplier>
     * ```
     */
    fun buildKayuLogKeterangan(
        namaSupplier: String,
        gudang: String,
        lokasi: String
    ): String {
        val cleanSup = namaSupplier.trim()
        val cleanGudang = gudang.trim()
        val disimpan = if (cleanGudang.equals("GALARAN", ignoreCase = true) ||
            cleanGudang.equals("KARANG ANYAR", ignoreCase = true)
        ) {
            "KARANG ANYAR"
        } else {
            "KECAPI"
        }
        val cleanLokasi = lokasi.trim()
        return buildString {
            append("Fungsi: ").append(cleanSup)
            append("\nDisimpan: ").append(disimpan)
            append("\nDibongkar: ").append(cleanLokasi)
            append("\nBeli dari: ").append(cleanSup)
        }
    }

    /**
     * Menghasilkan barcode 13 digit numerik standar EAN-13 (contoh: 2500000500790)
     * menggunakan prefix 2 digit tahun + 10 digit sequence + 1 digit checksum EAN-13.
     */
    fun generateBarcode13Digit(yearTwoDigits: String, sequenceSeed: Long): String {
        val yy = yearTwoDigits.filter { it.isDigit() }.padStart(2, '0').takeLast(2)
        val body10 = (sequenceSeed.coerceAtLeast(1L) % 10_000_000_000L).toString().padStart(10, '0')
        val first12 = "$yy$body10"
        var sum = 0
        first12.forEachIndexed { idx, ch ->
            val digit = ch.digitToInt()
            sum += if (idx % 2 == 0) digit else digit * 3
        }
        val checkDigit = (10 - (sum % 10)) % 10
        return "$first12$checkDigit"
    }

    /**
     * Memvalidasi apakah seluruh field bertanda bintang (*) pada nota sudah lengkap.
     * Jika tidak lengkap, nota hanya disimpan di SQLite lokal dan tidak boleh disetor ke MySQL.
     */
    data class NotaValidationResult(
        val isCompleteForServer: Boolean,
        val missingFields: List<String>
    )

    fun validateNotaMandatoryFields(
        nota: KayuMasukEntity,
        logs: List<KayuLogEntity>
    ): NotaValidationResult {
        val missing = mutableListOf<String>()
        if (nota.idSup <= 0 || nota.namaSup.isBlank()) missing.add("Supplier (*)")
        if (nota.lokasi.isBlank()) missing.add("Lokasi (*)")
        if (nota.gudang.isBlank()) missing.add("Penerima / Gudang (*)")
        if (nota.tgl.isBlank()) missing.add("Tanggal (*)")
        if (nota.asal.isBlank()) missing.add("Asal Kayu (*)")
        if (logs.isEmpty()) missing.add("Minimal 1 Detail Kayu Log (*)")
        val invalidLog = logs.any {
            it.kayu.isBlank() ||
                it.kodeLog.isBlank() ||
                it.nomerBarcode.isBlank() ||
                it.tipeLog.isBlank() ||
                it.panjang <= 0.0 ||
                it.diameter <= 0.0 ||
                it.cbmLog <= 0.0
        }
        if (invalidLog) missing.add("Kelengkapan detail log (kayu, kode, barcode, P, D, CBM, Tipe) (*)")
        return NotaValidationResult(
            isCompleteForServer = missing.isEmpty(),
            missingFields = missing
        )
    }

    /**
     * Memformat sisa masa berlaku tiket Port Knocking WAN (8 jam) menjadi teks ramah pengguna.
     */
    fun formatRemainingTicket(remainingMs: Long): String {
        if (remainingMs <= 0L) return "Menunggu koneksi"
        val totalMinutes = remainingMs / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return "${hours}j ${minutes}m"
    }

    private fun statusLabel(syncStatus: com.example.data.local.SyncStatus): String = when (syncStatus) {
        com.example.data.local.SyncStatus.SYNCED_LOCKED -> "Terkunci"
        com.example.data.local.SyncStatus.READY_TO_SYNC -> "Siap Kirim"
        com.example.data.local.SyncStatus.LOCAL_DRAFT -> "Draf"
    }

    /**
     * Menyusun teks struk thermal (58mm = 32 kolom atau 80mm = 48 kolom)
     * yang memuat nomor nota, teli, ringkasan pcs & volume, serta daftar nomor barcode batang.
     */
    fun buildThermalReceiptText(
        nota: KayuMasukEntity,
        logs: List<KayuLogEntity>,
        companyAddress: String,
        paperChars: Int = 32
    ): String {
        val line = "-".repeat(paperChars)
        return buildString {
            appendLine("PT PIJAR SUKMA")
            appendLine(companyAddress.take(paperChars))
            appendLine(line)
            appendLine("NOTA  : ${nota.kodeNota}")
            appendLine("TGL   : ${nota.tgl}")
            appendLine("SUP   : ${nota.namaSup.take(paperChars - 8)}")
            appendLine("GUDANG: ${nota.gudang}")
            appendLine("LOKASI: ${nota.lokasi}")
            appendLine("ASAL  : ${nota.asal}")
            appendLine("TELI  : ${nota.adminTeli.ifBlank { "-" }}")
            appendLine(line)
            appendLine("KODE  TIPE   P x D     CBM")
            logs.forEach { item ->
                val dim = "${formatDecimalId(item.panjang, 1)}x${formatDecimalId(item.diameter, 1)}"
                val cbm = formatCbmId(item.cbmLog)
                appendLine("${item.kodeLog.padEnd(5)} ${item.tipeLog.padEnd(4)} ${dim.padEnd(9)} $cbm")
                appendLine("  BC: ${item.nomerBarcode}")
            }
            appendLine(line)
            val totalCbmDisplay = if (logs.isNotEmpty()) sumCbmRoundUp2(logs.map { it.cbmLog }) else nota.totalCbm
            appendLine("TOTAL PCS : ${formatIntId(nota.jmlPcs)} btg")
            appendLine("TOTAL CBM : ${formatCbmId(totalCbmDisplay)} m3")
            appendLine("TOTAL RP  : ${formatRupiahId(nota.totalRp)}")
            appendLine(line)
            appendLine("Status: ${statusLabel(nota.syncStatus)}")
            appendLine("\n\n")
        }
    }

    /**
     * Mencetak dokumen arsip resmi A4 (PDF via Android PrintManager).
     */
    fun printA4NotaDocument(
        context: Context,
        nota: KayuMasukEntity,
        logs: List<KayuLogEntity>,
        companyAddress: String
    ) {
        val htmlRows = logs.mapIndexed { index, log ->
            """
            <tr>
              <td style="text-align:center;">${index + 1}</td>
              <td>${log.kodeLog}</td>
              <td style="font-family:monospace;">${log.nomerBarcode}</td>
              <td>${log.kayu}</td>
              <td style="text-align:center;">${log.tipeLog}</td>
              <td style="text-align:right;font-family:monospace;">${formatDecimalId(log.panjang, 2)}</td>
              <td style="text-align:right;font-family:monospace;">${formatDecimalId(log.diameter, 2)}</td>
              <td style="text-align:right;font-family:monospace;">${formatCbmId(log.cbmLog)}</td>
              <td style="text-align:right;font-family:monospace;">${formatRupiahId(log.rpBeli)}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: sans-serif; color: #1c1c1e; padding: 24px; font-size: 12px; }
                h1 { margin: 0 0 4px 0; font-size: 18px; color: #193B2A; }
                .sub { color: #555; margin-bottom: 16px; }
                .grid-meta { width: 100%; border-collapse: collapse; margin-bottom: 16px; }
                .grid-meta td { padding: 4px 8px; border: 1px solid #d1d1d6; }
                table.logs { width: 100%; border-collapse: collapse; }
                table.logs th { background: #193B2A; color: #fff; padding: 6px; text-align: left; }
                table.logs td { padding: 6px; border-bottom: 1px solid #e5e5ea; }
                .summary { margin-top: 16px; text-align: right; font-size: 13px; }
              </style>
            </head>
            <body>
              <h1>PT PIJAR SUKMA — BUKTI PENERIMAAN KAYU LOG (A4)</h1>
              <div class="sub">$companyAddress</div>
              <table class="grid-meta">
                <tr>
                  <td><b>No. Nota:</b> ${nota.kodeNota}</td>
                  <td><b>Tanggal:</b> ${nota.tgl}</td>
                  <td><b>Status Audit:</b> ${statusLabel(nota.syncStatus)}</td>
                </tr>
                <tr>
                  <td><b>Supplier:</b> ${nota.namaSup}</td>
                  <td><b>Gudang:</b> ${nota.gudang}</td>
                  <td><b>Lokasi / Asal:</b> ${nota.lokasi} / ${nota.asal}</td>
                </tr>
                <tr>
                  <td colspan="3"><b>Admin Teli:</b> ${nota.adminTeli.ifBlank { "-" }}</td>
                </tr>
              </table>
              <table class="logs">
                <thead>
                  <tr>
                    <th>No</th><th>Kode</th><th>Barcode</th><th>Kayu</th><th>Tipe</th>
                    <th style="text-align:right;">P</th><th style="text-align:right;">D</th>
                    <th style="text-align:right;">CBM</th><th style="text-align:right;">Harga</th>
                  </tr>
                </thead>
                <tbody>$htmlRows</tbody>
              </table>
              <div class="summary">
                <b>Total Batang:</b> ${formatIntId(nota.jmlPcs)} pcs &nbsp;|&nbsp;
                <b>Total Volume:</b> ${formatCbmId(if (logs.isNotEmpty()) sumCbmRoundUp2(logs.map { it.cbmLog }) else nota.totalCbm)} m³ &nbsp;|&nbsp;
                <b>Total Nilai:</b> ${formatRupiahId(nota.totalRp)}
              </div>
            </body>
            </html>
        """.trimIndent()

        triggerHtmlPrintJob(
            context = context,
            jobName = "Arsip_A4_${nota.kodeNota}",
            htmlContent = html,
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        )
    }

    /**
     * Mengubah tanggal ISO (`yyyy-MM-dd`) menjadi tampilan `dd/MM/yyyy`.
     */
    fun formatDateSlashId(isoDate: String): String {
        val trimmed = isoDate.trim()
        if (trimmed.length >= 10 && trimmed[4] == '-' && trimmed[7] == '-') {
            val yyyy = trimmed.substring(0, 4)
            val mm = trimmed.substring(5, 7)
            val dd = trimmed.substring(8, 10)
            return "$dd/$mm/$yyyy"
        }
        return trimmed.ifBlank { "-" }
    }

    /**
     * Menyusun ringkasan volume penjualan kayu log per `tipe_log`,
     * contoh: `16 A3 2,88 m³ | 3 A4 1,02 m³ | 2 A5 0,85 m³ | 1 A6 0,64 m³`.
     */
    fun buildPenjualanKayuTipeSummary(logs: List<PenjualanKayuLogDetailEntity>): String {
        if (logs.isEmpty()) return "-"
        return logs
            .groupBy { it.tipeLog.trim().uppercase(Locale.ROOT).ifBlank { "-" } }
            .entries
            .sortedBy { (tipe, _) ->
                tipe.filter(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE
            }
            .joinToString(" | ") { (tipe, groupLogs) ->
                val sumCbm = sumCbmRoundUp2(groupLogs.map { it.cbmLog })
                "${groupLogs.size} $tipe ${formatCbmId(sumCbm)} m³"
            }
    }

    /**
     * Menyusun ringkasan volume penerimaan kayu log per `tipe_log`,
     * contoh: `4 A2 0,55 m³ | 16 A3 3,86 m³ | 3 A4 1,08 m³`.
     */
    fun buildKayuMasukTipeSummary(logs: List<KayuLogEntity>): String {
        if (logs.isEmpty()) return "-"
        return logs
            .groupBy { it.tipeLog.trim().uppercase(Locale.ROOT).ifBlank { "-" } }
            .entries
            .sortedBy { (tipe, _) ->
                tipe.filter(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE
            }
            .joinToString(" | ") { (tipe, groupLogs) ->
                val sumCbm = sumCbmRoundUp2(groupLogs.map { it.cbmLog })
                "${groupLogs.size} $tipe ${formatCbmId(sumCbm)} m³"
            }
    }

    /**
     * Mencetak dokumen Penjualan Kayu Log format A4 (PDF via Android PrintManager).
     */
    fun printA4PenjualanKayuDocument(
        context: Context,
        master: PenjualanEntity,
        logs: List<PenjualanKayuLogDetailEntity>,
        companyAddress: String
    ) {
        val totalCbm = if (logs.isNotEmpty()) sumCbmRoundUp2(logs.map { it.cbmLog }) else roundUpCbm2(master.jumlah)
        val totalRp = if (logs.isNotEmpty()) logs.sumOf { it.rpJual } else master.nilaiRp
        val tipeSummary = buildPenjualanKayuTipeSummary(logs)
        val tglNotaSlash = formatDateSlashId(master.tanggal)
        val tglGrajiSlash = if (master.tglGraji.isNotBlank()) formatDateSlashId(master.tglGraji) else "-"
        val gudangLabel = master.gudang.ifBlank { "KARANG ANYAR" }.uppercase(Locale.ROOT)
        val pembeliUpper = master.pembeli.ifBlank { "-" }.uppercase(Locale.ROOT)
        val safeLokasi = master.lokasiGraji.ifBlank { "-" }
        val safeAdmin = master.operatorNama.ifBlank { "-" }

        fun esc(text: String): String = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        val htmlRows = logs.mapIndexed { idx, log ->
            val bg = if (idx % 2 == 0) "#e9efe9" else "#f4eedb"
            """
            <tr style="background:$bg;">
              <td>${esc(log.kodeLog)}</td>
              <td style="text-align:right;font-family:monospace;">${formatDecimalId(log.diameter, 0)}</td>
              <td style="text-align:right;font-family:monospace;">${formatDecimalId(log.panjang, 0)}</td>
              <td style="text-align:right;font-family:monospace;">${formatCbmId(log.cbmLog)}</td>
              <td style="text-align:center;">${esc(log.tipeLog)}</td>
              <td>${esc(log.kayu)}</td>
              <td style="text-align:right;font-family:monospace;">${formatIntId(log.rpJual.roundToLong().toInt())}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: sans-serif; color: #1c1c1e; padding: 18px; font-size: 11px; }
                .banner { background: #193B2A; color: #fff; padding: 8px 12px; display: flex; justify-content: space-between; font-weight: bold; }
                .sub { color: #555; font-size: 10px; margin: 6px 0 10px 0; }
                .meta { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
                .meta td { padding: 4px 8px; vertical-align: top; }
                .label { color: #666; font-size: 10px; width: 95px; }
                .val { font-size: 13px; font-weight: bold; }
                .kode { font-size: 16px; font-weight: bold; text-align: right; }
                .summary-row { padding: 6px 8px; margin-bottom: 6px; border-top: 1px solid #d1d1d6; border-bottom: 1px solid #d1d1d6; font-weight: bold; }
                .admin-row { text-align: right; color: #555; font-size: 10px; margin-bottom: 4px; }
                table.logs { width: 100%; border-collapse: collapse; }
                table.logs th { background: #4a5560; color: #fff; padding: 6px; text-align: left; font-size: 10px; }
                table.logs td { padding: 5px 6px; border-bottom: 1px solid #d8d8d8; }
              </style>
            </head>
            <body>
              <div class="banner">
                <span>KAYU LOG - ${esc(gudangLabel)}</span>
                <span>PENJUALAN KAYU LOG KEPADA ${esc(pembeliUpper)} TGL ${esc(tglNotaSlash)}</span>
              </div>
              <div class="sub">${esc(companyAddress)}</div>
              <table class="meta">
                <tr>
                  <td class="label">Tanggal Nota</td>
                  <td class="val">${esc(tglNotaSlash)}</td>
                  <td class="label">Pembeli</td>
                  <td class="val">${esc(master.pembeli)}</td>
                  <td class="kode">${esc(master.kodeDokumen)}</td>
                </tr>
                <tr>
                  <td class="label">Tanggal Graji</td>
                  <td class="val">${esc(tglGrajiSlash)}</td>
                  <td class="label">Total Log</td>
                  <td class="val">${formatCbmId(totalCbm)} m³ &nbsp; ${formatRupiahId(totalRp)}</td>
                  <td></td>
                </tr>
                <tr>
                  <td class="label">Lokasi Graji</td>
                  <td class="val">${esc(safeLokasi)}</td>
                  <td class="label">Jumlah</td>
                  <td class="val">${logs.size} Batang</td>
                  <td></td>
                </tr>
              </table>
              <div class="summary-row">Kayu Log: ${esc(tipeSummary)}</div>
              <div class="admin-row">Admin Teli: ${esc(safeAdmin)}</div>
              <table class="logs">
                <thead>
                  <tr>
                    <th>KODE</th>
                    <th style="text-align:right;">D</th>
                    <th style="text-align:right;">P</th>
                    <th style="text-align:right;">CBM</th>
                    <th style="text-align:center;">TIPE LOG</th>
                    <th>JENIS KAYU</th>
                    <th style="text-align:right;">HARGA</th>
                  </tr>
                </thead>
                <tbody>$htmlRows</tbody>
              </table>
            </body>
            </html>
        """.trimIndent()

        triggerHtmlPrintJob(
            context = context,
            jobName = "Penjualan_Kayu_Log_${master.kodeDokumen}",
            htmlContent = html,
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        )
    }

    /**
     * Menyusun ringkasan papan galaran berdasarkan ukuran (`p_jadi×l_jadi×t_jadi`),
     * contoh: `3× 120×12×2 | 2× 211×25.5×6.7`.
     */
    fun buildGalaranUkuranSummary(items: List<GalaranItemEntity>): String {
        if (items.isEmpty()) return "-"
        val grouped = items
            .groupBy { it.ukuran.trim().ifBlank { "-" } }
            .entries
            .sortedByDescending { it.value.size }
        val preview = grouped.take(3).joinToString(" | ") { (ukuran, groupItems) ->
            "${groupItems.size}× $ukuran"
        }
        return if (grouped.size > 3) "$preview | +${grouped.size - 3} ukuran" else preview
    }

    /**
     * Menyusun ringkasan papan berdasarkan ukuran (`p_jadi×l_jadi×t_jadi`),
     * contoh: `3× 200×20×2.5 | 2× 211×25.5×6.7`.
     */
    fun buildPapanUkuranSummary(items: List<com.example.data.local.PapanItemEntity>): String {
        if (items.isEmpty()) return "-"
        val grouped = items
            .groupBy { it.ukuran.trim().ifBlank { "-" } }
            .entries
            .sortedByDescending { it.value.size }
        val preview = grouped.take(3).joinToString(" | ") { (ukuran, groupItems) ->
            "${groupItems.size}× $ukuran"
        }
        return if (grouped.size > 3) "$preview | +${grouped.size - 3} ukuran" else preview
    }

    /**
     * Aturan harga per m³ dari tabel `produksi.papan_harga` (`aktif = 1`).
     */
    data class PapanHargaRule(
        val papan: String,
        val tipe: String,
        val hargaPerM3: Double
    )

    /**
     * Mengekstrak aturan harga dari baris hasil `SELECT * FROM produksi.papan_harga` secara aman
     * tanpa bergantung kaku pada satu nama kolom harga saja (mis. `harga`, `harga_papan`, `hrg`, `nominal`, `rp`).
     */
    fun parsePapanHargaRuleRow(
        row: Map<String, String>,
        fallbackKayu: String
    ): PapanHargaRule? {
        if (row.isEmpty()) return null
        val lowerMap = row.entries.associateBy({ it.key.trim().lowercase(Locale.ROOT) }, { it.value.trim() })

        fun pickFirstValue(candidates: List<String>): String? {
            for (name in candidates) {
                val v = lowerMap[name]
                if (!v.isNullOrBlank()) return v
            }
            return null
        }

        fun parseNumeric(raw: String?): Double {
            if (raw.isNullOrBlank()) return 0.0
            val cleaned = raw.replace("Rp", "", ignoreCase = true)
                .replace("rp", "", ignoreCase = true)
                .trim()
            val normalized = if (cleaned.contains('.') && cleaned.contains(',')) {
                cleaned.replace(".", "").replace(",", ".")
            } else if (cleaned.count { it == '.' } > 1) {
                cleaned.replace(".", "")
            } else {
                cleaned.replace(",", ".")
            }
            return normalized.toDoubleOrNull() ?: 0.0
        }

        val papan = pickFirstValue(listOf("papan", "kayu", "jenis", "jenis_kayu"))
            ?.ifBlank { fallbackKayu }
            ?: fallbackKayu
        val tipe = pickFirstValue(listOf("tipe", "type", "ukuran", "panjang", "t")).orEmpty()

        val jualSubsd1Raw = lowerMap["jual_subsd1"]
        var hargaVal = if (jualSubsd1Raw != null) {
            parseNumeric(jualSubsd1Raw)
        } else {
            val exactPriceCandidates = listOf(
                "jual_subsd1", "harga", "harga_papan", "harga_per_m3", "harga_m3", "harga_satuan", "harga_cbm",
                "hrg", "hrg_papan", "hrg_m3", "nominal", "tarif", "rp", "rp_m3", "rp_cbm",
                "nilai", "price", "biaya", "rate"
            )
            parseNumeric(pickFirstValue(exactPriceCandidates))
        }

        if (hargaVal <= 0.0 && jualSubsd1Raw == null) {
            val ignoredKeys = setOf("id", "id_harga", "id_papan", "papan", "kayu", "tipe", "type", "ukuran", "aktif", "active", "status", "tgl", "tanggal", "tahun", "year", "thn", "created_at", "updated_at", "user", "admin", "ket", "keterangan")
            val keywordEntry = lowerMap.entries.firstOrNull { (k, v) ->
                k !in ignoredKeys &&
                    (k.contains("harga") || k.contains("hrg") || k.contains("tarif") || k.contains("nominal") || k.contains("price") || k.contains("rp")) &&
                    parseNumeric(v) > 0.0
            }
            if (keywordEntry != null) {
                hargaVal = parseNumeric(keywordEntry.value)
            }
        }

        if (hargaVal <= 0.0 && jualSubsd1Raw == null) {
            val ignoredKeys = setOf("id", "id_harga", "id_papan", "papan", "kayu", "tipe", "type", "ukuran", "t", "aktif", "active", "status", "tgl", "tanggal", "tahun", "year", "thn", "created_at", "updated_at", "user", "admin", "ket", "keterangan")
            val fallbackEntry = lowerMap.entries.firstOrNull { (k, v) ->
                k !in ignoredKeys && !k.startsWith("id_") && !k.endsWith("_id") && parseNumeric(v) >= 1000.0
            }
            if (fallbackEntry != null) {
                hargaVal = parseNumeric(fallbackEntry.value)
            }
        }

        return if (hargaVal > 0.0) {
            PapanHargaRule(papan = papan, tipe = tipe, hargaPerM3 = hargaVal)
        } else {
            null
        }
    }

    /**
     * Mencari harga satuan per m³ dari daftar aturan `produksi.papan_harga` aktif:
     * - Khusus `Jati`: langsung ambil harga aktif pertama tanpa filter `tipe`.
     * - Selain `Jati` (termasuk `Galaran`, `Bayur`, `Mahoni`, `Tebal`): cocokkan `papan = kayu` dan `tipe = T`.
     */
    fun resolvePapanHargaPerM3(
        kayu: String,
        tValue: Double,
        rules: List<PapanHargaRule>
    ): Double {
        val cleanKayu = kayu.trim()
        if (cleanKayu.isBlank() || rules.isEmpty()) return 0.0
        val matchedKayu = rules.filter {
            it.papan.trim().equals(cleanKayu, ignoreCase = true) && it.hargaPerM3 > 0.0
        }
        if (matchedKayu.isEmpty()) return 0.0
        if (cleanKayu.equals("Jati", ignoreCase = true)) {
            return matchedKayu.first().hargaPerM3
        }
        if (!tValue.isFinite() || tValue <= 0.0) return 0.0
        val targetText = trimGalaranDim(tValue)
        val exact = matchedKayu.firstOrNull { rule ->
            val rawTipe = rule.tipe.trim()
            val parsedTipe = rawTipe.replace(",", ".").toDoubleOrNull()
            if (parsedTipe != null) {
                kotlin.math.abs(parsedTipe - tValue) < 1e-6
            } else {
                rawTipe.equals(targetText, ignoreCase = true)
            }
        }
        return exact?.hargaPerM3 ?: 0.0
    }

    /**
     * Menghitung harga item papan dalam satuan ribuan Rupiah (`Volume * hargaPerM3 / 1000.0`).
     * Saat disinkronkan ke MySQL (`hargaRibuan * 1000.0`), nilainya kembali tepat `Volume * hargaPerM3`.
     */
    fun calculatePapanHargaRibuan(volume: Double, hargaPerM3: Double): Double {
        if (volume <= 0.0 || hargaPerM3 <= 0.0) return 0.0
        return (volume * hargaPerM3) / 1000.0
    }

    /**
     * Mencetak dokumen Penerimaan Galaran format A4 (PDF via Android PrintManager).
     */
    fun printA4GalaranDocument(
        context: Context,
        palet: GalaranPaletEntity,
        items: List<GalaranItemEntity>,
        companyAddress: String,
        kayuLabel: String = "Galaran"
    ) {
        val effectiveKayu = kayuLabel.trim().ifBlank { "Galaran" }
        val effectiveTitle = if (effectiveKayu.equals("Galaran", ignoreCase = true)) {
            "PENERIMAAN GALARAN"
        } else {
            "PENERIMAAN PAPAN ${effectiveKayu.uppercase(Locale.ROOT)}"
        }
        val totalCbm = if (items.isNotEmpty()) items.sumOf { it.cbm } else palet.totalCbm
        val totalRp = items.sumOf { it.hargaRibuan * 1000.0 }
        val tglSlash = formatDateSlashId(palet.tglPalet)
        val ukuranSummary = buildGalaranUkuranSummary(items)

        fun fmtDim(v: Double): String {
            if (v == 0.0) return "0"
            val asInt = v.toInt()
            return if (v == asInt.toDouble()) asInt.toString() else formatDecimalId(v, 1)
        }

        val htmlRows = items.mapIndexed { idx, item ->
            val bg = if (idx % 2 == 0) "#e9efe9" else "#f4eedb"
            """
            <tr style="background:$bg;">
              <td style="text-align:center;">${idx + 1}</td>
              <td>${escapeHtml(item.kodePapan)}</td>
              <td>${escapeHtml(item.kodeLog.ifBlank { "-" })}</td>
              <td>${escapeHtml(item.ukuran.ifBlank { "-" })}</td>
              <td style="text-align:right;font-family:monospace;">${fmtDim(item.la)}/${fmtDim(item.lb)}</td>
              <td style="text-align:right;font-family:monospace;">${fmtDim(item.ta)}/${fmtDim(item.tb)}</td>
              <td style="text-align:right;font-family:monospace;">${formatDecimalId(item.cbm, 6)}</td>
              <td style="text-align:right;font-family:monospace;">${formatIntId((item.hargaRibuan * 1000.0).roundToLong().toInt())}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: sans-serif; color: #1c1c1e; padding: 18px; font-size: 11px; }
                .banner { background: #193B2A; color: #fff; padding: 8px 12px; display: flex; justify-content: space-between; font-weight: bold; }
                .sub { color: #555; font-size: 10px; margin: 6px 0 10px 0; }
                .meta { width: 100%; border-collapse: collapse; margin-bottom: 10px; }
                .meta td { padding: 4px 8px; vertical-align: top; }
                .label { color: #666; font-size: 10px; width: 95px; }
                .val { font-size: 12px; font-weight: bold; }
                .kode { font-size: 16px; font-weight: bold; text-align: right; }
                .summary-row { padding: 6px 8px; margin-bottom: 6px; border-top: 1px solid #d1d1d6; border-bottom: 1px solid #d1d1d6; font-weight: bold; }
                table.logs { width: 100%; border-collapse: collapse; }
                table.logs th { background: #4a5560; color: #fff; padding: 6px; text-align: left; font-size: 10px; }
                table.logs td { padding: 5px 6px; border-bottom: 1px solid #d8d8d8; }
                .total-row { margin-top: 12px; text-align: right; font-size: 12px; font-weight: bold; }
              </style>
            </head>
            <body>
              <div class="banner">
                <span>${escapeHtml(effectiveTitle)}</span>
                <span>PALET ${escapeHtml(palet.kodePalet.uppercase(Locale.ROOT))} • TGL ${escapeHtml(tglSlash)}</span>
              </div>
              <div class="sub">${escapeHtml(companyAddress)}</div>
              <table class="meta">
                <tr>
                  <td class="label">Tanggal Palet</td>
                  <td class="val">${escapeHtml(tglSlash)}</td>
                  <td class="label">Admin / Teli</td>
                  <td class="val">${escapeHtml(palet.admin.ifBlank { "-" })}</td>
                  <td class="kode">${escapeHtml(palet.kodePalet)}</td>
                </tr>
                <tr>
                  <td class="label">Jenis Kayu</td>
                  <td class="val">${escapeHtml(effectiveKayu)}</td>
                  <td class="label">Status</td>
                  <td class="val">${escapeHtml(statusLabel(palet.syncStatus))}</td>
                  <td></td>
                </tr>
              </table>
              <div class="summary-row">Ukuran: ${escapeHtml(ukuranSummary)}</div>
              <table class="logs">
                <thead>
                  <tr>
                    <th style="text-align:center;">NO</th>
                    <th>KODE PAPAN</th>
                    <th>KODE LOG</th>
                    <th>UKURAN</th>
                    <th style="text-align:right;">LA/LB</th>
                    <th style="text-align:right;">TA/TB</th>
                    <th style="text-align:right;">CBM</th>
                    <th style="text-align:right;">HARGA</th>
                  </tr>
                </thead>
                <tbody>$htmlRows</tbody>
              </table>
              <div class="total-row">
                Total Papan: ${formatIntId(items.size)} pcs &nbsp;|&nbsp;
                Total CBM: ${formatDecimalId(totalCbm, 6)} m³ &nbsp;|&nbsp;
                Total Nilai: ${formatRupiahId(totalRp)}
              </div>
            </body>
            </html>
        """.trimIndent()

        triggerHtmlPrintJob(
            context = context,
            jobName = "Penerimaan_${effectiveKayu}_${palet.kodePalet}",
            htmlContent = html,
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        )
    }

    /**
     * Mencetak struk thermal Penerimaan Galaran (58mm atau 80mm).
     */
    fun printGalaranThermalViaSystem(
        context: Context,
        palet: GalaranPaletEntity,
        items: List<GalaranItemEntity>,
        companyAddress: String,
        paperMm: Int,
        kayuLabel: String = "Galaran"
    ) {
        val effectiveKayu = kayuLabel.trim().ifBlank { "Galaran" }
        val effectiveTitle = if (effectiveKayu.equals("Galaran", ignoreCase = true)) {
            "PENERIMAAN GALARAN"
        } else {
            "PENERIMAAN PAPAN ${effectiveKayu.uppercase(Locale.ROOT)}"
        }
        val chars = if (paperMm >= 80) 48 else 32
        val line = "-".repeat(chars)
        val totalCbm = if (items.isNotEmpty()) items.sumOf { it.cbm } else palet.totalCbm
        val totalRp = items.sumOf { it.hargaRibuan * 1000.0 }
        val text = buildString {
            appendLine("PT PIJAR SUKMA")
            appendLine(effectiveTitle)
            if (companyAddress.isNotBlank()) appendLine(companyAddress.take(chars))
            appendLine(line)
            appendLine("PALET  : ${palet.kodePalet}")
            appendLine("TGL    : ${formatDateSlashId(palet.tglPalet)}")
            appendLine("ADMIN  : ${palet.admin.ifBlank { "-" }.take(chars - 9)}")
            appendLine(line)
            appendLine("KODE     UKURAN           CBM")
            items.forEach { item ->
                val kode = item.kodePapan.take(8).padEnd(8)
                val uk = item.ukuran.ifBlank { "-" }.take(14).padEnd(14)
                val cbm = formatDecimalId(item.cbm, 4).padStart(8)
                appendLine("$kode $uk $cbm")
            }
            appendLine(line)
            appendLine("TOTAL PCS : ${formatIntId(items.size)}")
            appendLine("TOTAL CBM : ${formatDecimalId(totalCbm, 6)} m³")
            if (totalRp > 0.0) appendLine("TOTAL RP  : ${formatRupiahId(totalRp)}")
            appendLine("Status    : ${statusLabel(palet.syncStatus)}")
            appendLine("\n\n")
        }
        val escaped = escapeHtml(text)
        val html = """
            <!DOCTYPE html>
            <html><body style="font-family:monospace;font-size:10px;white-space:pre;">$escaped</body></html>
        """.trimIndent()
        val media = if (paperMm >= 80) PrintAttributes.MediaSize.ISO_C7 else PrintAttributes.MediaSize.ISO_C8
        triggerHtmlPrintJob(
            context = context,
            jobName = "Struk_${effectiveKayu}_${paperMm}mm_${palet.kodePalet}",
            htmlContent = html,
            mediaSize = media
        )
    }

    /**
     * Mencetak versi struk thermal melalui layanan Print Android (PDF/Preview 58mm atau 80mm).
     */
    fun printThermalViaSystem(
        context: Context,
        nota: KayuMasukEntity,
        logs: List<KayuLogEntity>,
        companyAddress: String,
        paperMm: Int
    ) {
        val chars = if (paperMm >= 80) 48 else 32
        val text = buildThermalReceiptText(nota, logs, companyAddress, chars)
        val escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val html = """
            <!DOCTYPE html>
            <html><body style="font-family:monospace;font-size:10px;white-space:pre;">$escaped</body></html>
        """.trimIndent()
        val media = if (paperMm >= 80) {
            PrintAttributes.MediaSize.ISO_C7
        } else {
            PrintAttributes.MediaSize.ISO_C8
        }
        triggerHtmlPrintJob(
            context = context,
            jobName = "Struk_${paperMm}mm_${nota.kodeNota}",
            htmlContent = html,
            mediaSize = media
        )
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    /**
     * Menyusun teks struk thermal Penerimaan MDF (58mm = 32 kolom atau 80mm = 48 kolom).
     */
    fun buildMdfThermalReceiptText(
        master: PenerimaanEntity,
        details: List<PenerimaanDetailEntity>,
        companyAddress: String,
        paperChars: Int = 32
    ): String {
        val line = "-".repeat(paperChars)
        return buildString {
            appendLine("PT PIJAR SUKMA")
            appendLine("PENERIMAAN MDF - KARANG ANYAR")
            if (companyAddress.isNotBlank()) appendLine(companyAddress.take(paperChars))
            appendLine(line)
            appendLine("NO.DOC : ${master.kodeDokumen}")
            appendLine("TGL    : ${master.tanggal}")
            appendLine("SUP    : ${master.supplierAtauBagian.take(paperChars - 9)}")
            if (master.invoiceNo.isNotBlank()) appendLine("INVOICE: ${master.invoiceNo}")
            if (master.pinvNo.isNotBlank()) appendLine("PINV   : ${master.pinvNo}")
            if (master.shieldNo.isNotBlank()) appendLine("SHIELD : ${master.shieldNo}")
            if (master.merk.isNotBlank()) appendLine("MERK   : ${master.merk}")
            if (master.truckNo.isNotBlank()) appendLine("TRUK   : ${master.truckNo}")
            if (master.sopirNama.isNotBlank()) appendLine("SOPIR  : ${master.sopirNama}")
            appendLine(line)
            appendLine("NAMA MDF         JML     HARGA")
            details.forEach { d ->
                val qtyStr = if (d.qty == d.qty.toLong().toDouble()) {
                    d.qty.toLong().toString()
                } else {
                    formatDecimalId(d.qty, 2)
                }
                val hargaStr = formatDecimalId(d.harga, 0)
                appendLine("${d.namaBarang.take(15).padEnd(15)} ${qtyStr.padStart(5)} ${hargaStr.padStart(9)}")
            }
            appendLine(line)
            val totalQtyStr = if (master.jumlah == master.jumlah.toLong().toDouble()) {
                formatIntId(master.jumlah.toInt())
            } else {
                formatDecimalId(master.jumlah, 2)
            }
            appendLine("TOTAL MDF : $totalQtyStr ${master.satuan}")
            appendLine("TOTAL RP  : ${formatRupiahId(master.nilaiRp)}")
            appendLine(line)
            appendLine("Status: ${statusLabel(master.syncStatus)}")
            appendLine("\n\n")
        }
    }

    /**
     * Mencetak dokumen arsip resmi A4 Penerimaan MDF (PDF via Android PrintManager).
     */
    fun printMdfA4Document(
        context: Context,
        master: PenerimaanEntity,
        details: List<PenerimaanDetailEntity>,
        companyAddress: String
    ) {
        val htmlRows = details.mapIndexed { index, d ->
            val qtyStr = if (d.qty == d.qty.toLong().toDouble()) {
                formatIntId(d.qty.toInt())
            } else {
                formatDecimalId(d.qty, 2)
            }
            val sub = if (d.subtotal > 0.0) d.subtotal else (d.qty * d.harga)
            """
            <tr>
              <td style="text-align:center;">${index + 1}</td>
              <td>${escapeHtml(d.namaBarang)}</td>
              <td style="text-align:right;font-family:monospace;">$qtyStr</td>
              <td style="text-align:right;font-family:monospace;">${formatRupiahId(d.harga)}</td>
              <td style="text-align:right;font-family:monospace;">${formatRupiahId(sub)}</td>
            </tr>
            """.trimIndent()
        }.joinToString("\n")

        val totalQtyStr = if (master.jumlah == master.jumlah.toLong().toDouble()) {
            formatIntId(master.jumlah.toInt())
        } else {
            formatDecimalId(master.jumlah, 2)
        }

        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: sans-serif; color: #1c1c1e; padding: 24px; font-size: 12px; }
                .banner { background: #3D6B09; color: #fff; padding: 10px 14px; border-radius: 6px; margin-bottom: 12px; }
                .banner h1 { margin: 0; font-size: 16px; }
                .sub { color: #555; margin-bottom: 14px; font-size: 11px; }
                .grid-meta { width: 100%; border-collapse: collapse; margin-bottom: 16px; }
                .grid-meta td { padding: 6px 8px; border: 1px solid #d1d1d6; vertical-align: top; }
                table.items { width: 100%; border-collapse: collapse; }
                table.items th { background: #FCE081; color: #193B2A; padding: 7px 8px; border: 1px solid #d1d1d6; text-align: left; }
                table.items td { padding: 7px 8px; border: 1px solid #e5e5ea; }
                table.items tr:nth-child(odd) td { background: #f8f9fa; }
                .summary { margin-top: 16px; text-align: right; font-size: 14px; font-weight: bold; }
              </style>
            </head>
            <body>
              <div class="banner">
                <h1>PENERIMAAN MDF DARI ${escapeHtml(master.supplierAtauBagian.uppercase())} • TGL ${escapeHtml(master.tanggal)}</h1>
              </div>
              <div class="sub">MDF - KARANG ANYAR • ${escapeHtml(companyAddress)}</div>
              <table class="grid-meta">
                <tr>
                  <td><b>No. Dokumen:</b> ${escapeHtml(master.kodeDokumen)}</td>
                  <td><b>Tanggal Nota:</b> ${escapeHtml(master.tanggal)}</td>
                  <td><b>Status:</b> ${statusLabel(master.syncStatus)}</td>
                </tr>
                <tr>
                  <td><b>Supplier:</b> ${escapeHtml(master.supplierAtauBagian)}</td>
                  <td><b>Invoice:</b> ${escapeHtml(master.invoiceNo.ifBlank { "-" })}</td>
                  <td><b>PINV / Shield:</b> ${escapeHtml(master.pinvNo.ifBlank { "-" })} / ${escapeHtml(master.shieldNo.ifBlank { "-" })}</td>
                </tr>
                <tr>
                  <td><b>No. Kendaraan:</b> ${escapeHtml(master.truckNo.ifBlank { "-" })}</td>
                  <td><b>Supir:</b> ${escapeHtml(master.sopirNama.ifBlank { "-" })}</td>
                  <td><b>Merk:</b> ${escapeHtml(master.merk.ifBlank { "-" })}</td>
                </tr>
              </table>
              <table class="items">
                <thead>
                  <tr>
                    <th style="width:40px;text-align:center;">No</th>
                    <th>NAMA MDF</th>
                    <th style="text-align:right;">JUMLAH</th>
                    <th style="text-align:right;">HARGA</th>
                    <th style="text-align:right;">SUBTOTAL</th>
                  </tr>
                </thead>
                <tbody>$htmlRows</tbody>
              </table>
              <div class="summary">
                Total Jumlah: $totalQtyStr ${escapeHtml(master.satuan)} &nbsp;|&nbsp; Total Rupiah: ${formatRupiahId(master.nilaiRp)}
              </div>
            </body>
            </html>
        """.trimIndent()

        triggerHtmlPrintJob(
            context = context,
            jobName = "MDF_A4_${master.kodeDokumen}",
            htmlContent = html,
            mediaSize = PrintAttributes.MediaSize.ISO_A4
        )
    }

    /**
     * Mencetak struk thermal Penerimaan MDF melalui layanan Print Android (58mm atau 80mm).
     */
    fun printMdfThermalViaSystem(
        context: Context,
        master: PenerimaanEntity,
        details: List<PenerimaanDetailEntity>,
        companyAddress: String,
        paperMm: Int
    ) {
        val chars = if (paperMm >= 80) 48 else 32
        val text = buildMdfThermalReceiptText(master, details, companyAddress, chars)
        val escaped = escapeHtml(text)
        val html = """
            <!DOCTYPE html>
            <html><body style="font-family:monospace;font-size:10px;white-space:pre;">$escaped</body></html>
        """.trimIndent()
        val media = if (paperMm >= 80) {
            PrintAttributes.MediaSize.ISO_C7
        } else {
            PrintAttributes.MediaSize.ISO_C8
        }
        triggerHtmlPrintJob(
            context = context,
            jobName = "MDF_Struk_${paperMm}mm_${master.kodeDokumen}",
            htmlContent = html,
            mediaSize = media
        )
    }

    private fun triggerHtmlPrintJob(
        context: Context,
        jobName: String,
        htmlContent: String,
        mediaSize: PrintAttributes.MediaSize
    ) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                val adapter = webView.createPrintDocumentAdapter(jobName)
                val attrs = PrintAttributes.Builder().setMediaSize(mediaSize).build()
                printManager?.print(jobName, adapter, attrs)
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
    }

    /**
     * Mengirim perintah cetak ESC/POS langsung ke printer thermal Bluetooth terpasang.
     */
    @SuppressLint("MissingPermission")
    suspend fun sendEscPosBluetooth(
        context: Context,
        macAddress: String,
        receiptText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return@withContext Result.failure(SecurityException("Izin Bluetooth Connect diperlukan untuk printer thermal."))
            }
        }
        return@withContext try {
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter
                ?: return@withContext Result.failure(IllegalStateException("Perangkat tidak mendukung Bluetooth."))
            val device = adapter.getRemoteDevice(macAddress)
            val sppUuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
            device.createRfcommSocketToServiceRecord(sppUuid).use { socket ->
                socket.connect()
                val escInit = byteArrayOf(0x1B, 0x40)
                val cutPaper = byteArrayOf(0x1D, 0x56, 0x41, 0x10)
                socket.outputStream.write(escInit)
                socket.outputStream.write(receiptText.toByteArray(Charsets.UTF_8))
                socket.outputStream.write(cutPaper)
                socket.outputStream.flush()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
