package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class LoginRequest(
    @Json(name = "user") val user: String,
    @Json(name = "password") val password: String,
    @Json(name = "database") val database: String = "bddhrd"
)

@JsonClass(generateAdapter = true)
data class LoginResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "success") val success: Boolean? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "pesan") val pesan: String? = null,
    @Json(name = "token") val token: String? = null,
    @Json(name = "nama") val nama: String? = null,
    @Json(name = "jabatan") val jabatan: String? = null,
    @Json(name = "role") val role: String? = null,
    @Json(name = "data") val data: LoginUserData? = null
) {
    val isSuccessfulLogin: Boolean
        get() = success == true ||
            status.equals("ok", ignoreCase = true) ||
            status.equals("success", ignoreCase = true) ||
            status.equals("true", ignoreCase = true) ||
            status == "1" ||
            status == "200"

    val displayMessage: String
        get() = message ?: pesan ?: if (isSuccessfulLogin) "Login berhasil" else "Login gagal. Periksa user dan password."
}

@JsonClass(generateAdapter = true)
data class LoginUserData(
    @Json(name = "user") val user: String? = null,
    @Json(name = "username") val username: String? = null,
    @Json(name = "nama") val nama: String? = null,
    @Json(name = "nama_lengkap") val namaLengkap: String? = null,
    @Json(name = "role") val role: String? = null,
    @Json(name = "jabatan") val jabatan: String? = null,
    @Json(name = "token") val token: String? = null
)

@JsonClass(generateAdapter = true)
data class SyncRecordPayload(
    @Json(name = "local_id") val localId: Long,
    @Json(name = "remote_id") val remoteId: String? = null,
    @Json(name = "updated_at") val updatedAt: Long,
    @Json(name = "fields") val fields: Map<String, String>
)

@JsonClass(generateAdapter = true)
data class SyncBatchRequest(
    @Json(name = "database") val database: String = "bddhrd",
    @Json(name = "karyawan") val karyawan: List<SyncRecordPayload> = emptyList(),
    @Json(name = "simpanan") val simpanan: List<SyncRecordPayload> = emptyList(),
    @Json(name = "pinjaman") val pinjaman: List<SyncRecordPayload> = emptyList(),
    @Json(name = "angsuran") val angsuran: List<SyncRecordPayload> = emptyList(),
    @Json(name = "pengambilan") val pengambilan: List<SyncRecordPayload> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SyncBatchResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "success") val success: Boolean? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "synced_count") val syncedCount: Int? = null,
    @Json(name = "downloaded_count") val downloadedCount: Int? = null
) {
    val isOk: Boolean
        get() = success == true ||
            status.equals("ok", ignoreCase = true) ||
            status.equals("success", ignoreCase = true) ||
            status == "1"
}
