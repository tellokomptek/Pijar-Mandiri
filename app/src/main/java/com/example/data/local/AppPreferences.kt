package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.KnockProtocol
import com.example.data.remote.PortKnocker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pijarDataStore: DataStore<Preferences> by preferencesDataStore(name = "pijar_settings")

enum class ConnectionMode(val label: String) {
    ONLINE("Online"),
    LOKAL("Lokal")
}

enum class ServerProtocol(val label: String) {
    MYSQL("MySQL"),
    HTTP("HTTP API")
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("Sistem")
}

data class ConnectionSettings(
    val connectionMode: ConnectionMode = ConnectionMode.ONLINE,
    val serverProtocol: ServerProtocol = ServerProtocol.MYSQL,
    val onlineHost: String = DEFAULT_ONLINE_HOST,
    val onlinePort: String = DEFAULT_ONLINE_PORT,
    val localHost: String = DEFAULT_LOCAL_HOST,
    val localPort: String = DEFAULT_LOCAL_PORT,
    val dbUser: String = DEFAULT_DB_USER,
    val dbPassword: String = DEFAULT_DB_PASS,
    val basePath: String = "",
    val useHttps: Boolean = false,
    val knockEnabled: Boolean = true,
    val knockPorts: String = DEFAULT_KNOCK_PORTS,
    val knockProtocol: KnockProtocol = KnockProtocol.TCP,
    val knockDelayMs: Int = DEFAULT_KNOCK_DELAY_MS,
    val lastWanKnockEpochMs: Long = 0L,
    val loginEndpoint: String = DEFAULT_LOGIN_ENDPOINT,
    val databaseName: String = BddhrdDatabase.DATABASE_NAME,
    val autoSyncEnabled: Boolean = true,
    val syncIntervalMinutes: Int = 15,
    val lastSyncAt: Long = 0L,
    val lastSyncMessage: String = "Belum pernah disinkronkan",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val rememberUsername: String = ""
) {
    val isDarkTheme: Boolean
        get() = themeMode == ThemeMode.DARK
    val activeHost: String
        get() = (if (connectionMode == ConnectionMode.ONLINE) onlineHost else localHost)
            .trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")

    val activePort: String
        get() = (if (connectionMode == ConnectionMode.ONLINE) onlinePort else localPort)
            .trim()
            .filter { it.isDigit() }

    val serverBaseUrl: String
        get() {
            val host = activeHost
            if (host.isBlank()) return ""
            val scheme = if (useHttps) "https" else "http"
            val portPart = if (activePort.isNotBlank()) ":$activePort" else ""
            val cleanPath = basePath.trim().trim('/')
            return if (cleanPath.isNotBlank()) {
                "$scheme://$host$portPart/$cleanPath/"
            } else {
                "$scheme://$host$portPart/"
            }
        }

    val isServerConfigured: Boolean
        get() = activeHost.isNotBlank()

    val shouldKnockBeforeConnect: Boolean
        get() = connectionMode == ConnectionMode.ONLINE && knockEnabled && knockPorts.isNotBlank()

    val isKnockTicketValid: Boolean
        get() {
            if (lastWanKnockEpochMs <= 0L) return false
            val elapsed = System.currentTimeMillis() - lastWanKnockEpochMs
            return elapsed in 0L until PortKnocker.KNOCK_RENEWAL_THRESHOLD_MS
        }

    val displayAddress: String
        get() = if (activeHost.isBlank()) "Belum diatur"
        else if (activePort.isNotBlank()) "$activeHost:$activePort" else activeHost

    companion object {
        const val DEFAULT_ONLINE_HOST = "210.87.88.182"
        const val DEFAULT_ONLINE_PORT = "12321"
        const val DEFAULT_LOCAL_HOST = "192.168.0.52"
        const val DEFAULT_LOCAL_PORT = "3307"
        const val DEFAULT_DB_USER = "a1"
        const val DEFAULT_DB_PASS = "lorelab"
        const val DEFAULT_KNOCK_PORTS = "7000,8000,9000"
        const val DEFAULT_KNOCK_DELAY_MS = 150
        const val DEFAULT_LOGIN_ENDPOINT = "login_app.mlebu"
    }
}

class AppPreferences(private val context: Context) {
    private object Keys {
        val CONNECTION_MODE = stringPreferencesKey("connection_mode")
        val SERVER_PROTOCOL = stringPreferencesKey("server_protocol")
        val ONLINE_HOST = stringPreferencesKey("online_host")
        val ONLINE_PORT = stringPreferencesKey("online_port")
        val LOCAL_HOST = stringPreferencesKey("local_host")
        val LOCAL_PORT = stringPreferencesKey("local_port")
        val DB_USER = stringPreferencesKey("db_user")
        val DB_PASSWORD = stringPreferencesKey("db_password")
        val BASE_PATH = stringPreferencesKey("base_path")
        val USE_HTTPS = booleanPreferencesKey("use_https")
        val KNOCK_ENABLED = booleanPreferencesKey("knock_enabled")
        val KNOCK_PORTS = stringPreferencesKey("knock_ports")
        val KNOCK_PROTOCOL = stringPreferencesKey("knock_protocol")
        val KNOCK_DELAY_MS = intPreferencesKey("knock_delay_ms")
        val LAST_WAN_KNOCK_EPOCH_MS = longPreferencesKey("last_wan_knock_epoch_ms")
        val LOGIN_ENDPOINT = stringPreferencesKey("login_endpoint")
        val DATABASE_NAME = stringPreferencesKey("database_name")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val SYNC_INTERVAL_MINUTES = intPreferencesKey("sync_interval_minutes")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val LAST_SYNC_MESSAGE = stringPreferencesKey("last_sync_message")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val REMEMBER_USERNAME = stringPreferencesKey("remember_username")
    }

    val settingsFlow: Flow<ConnectionSettings> = context.pijarDataStore.data.map { prefs ->
        val mode = when (prefs[Keys.CONNECTION_MODE]) {
            ConnectionMode.LOKAL.name -> ConnectionMode.LOKAL
            else -> ConnectionMode.ONLINE
        }
        val srvProto = when (prefs[Keys.SERVER_PROTOCOL]) {
            ServerProtocol.HTTP.name -> ServerProtocol.HTTP
            else -> ServerProtocol.MYSQL
        }
        val knockProto = when (prefs[Keys.KNOCK_PROTOCOL]) {
            KnockProtocol.UDP.name -> KnockProtocol.UDP
            else -> KnockProtocol.TCP
        }
        val savedThemeMode = prefs[Keys.THEME_MODE]?.let { raw ->
            ThemeMode.entries.firstOrNull { it.name == raw }
        } ?: prefs[Keys.IS_DARK_THEME]?.let { legacyDark ->
            if (legacyDark) ThemeMode.DARK else ThemeMode.LIGHT
        } ?: ThemeMode.DARK

        ConnectionSettings(
            connectionMode = mode,
            serverProtocol = srvProto,
            onlineHost = prefs[Keys.ONLINE_HOST]?.ifBlank { ConnectionSettings.DEFAULT_ONLINE_HOST }
                ?: ConnectionSettings.DEFAULT_ONLINE_HOST,
            onlinePort = prefs[Keys.ONLINE_PORT]?.ifBlank { ConnectionSettings.DEFAULT_ONLINE_PORT }
                ?: ConnectionSettings.DEFAULT_ONLINE_PORT,
            localHost = prefs[Keys.LOCAL_HOST]?.ifBlank { ConnectionSettings.DEFAULT_LOCAL_HOST }
                ?: ConnectionSettings.DEFAULT_LOCAL_HOST,
            localPort = prefs[Keys.LOCAL_PORT]?.ifBlank { ConnectionSettings.DEFAULT_LOCAL_PORT }
                ?: ConnectionSettings.DEFAULT_LOCAL_PORT,
            dbUser = prefs[Keys.DB_USER]?.ifBlank { ConnectionSettings.DEFAULT_DB_USER }
                ?: ConnectionSettings.DEFAULT_DB_USER,
            dbPassword = prefs[Keys.DB_PASSWORD]?.ifBlank { ConnectionSettings.DEFAULT_DB_PASS }
                ?: ConnectionSettings.DEFAULT_DB_PASS,
            basePath = prefs[Keys.BASE_PATH] ?: "",
            useHttps = prefs[Keys.USE_HTTPS] ?: false,
            knockEnabled = prefs[Keys.KNOCK_ENABLED] ?: true,
            knockPorts = prefs[Keys.KNOCK_PORTS]?.ifBlank { ConnectionSettings.DEFAULT_KNOCK_PORTS }
                ?: ConnectionSettings.DEFAULT_KNOCK_PORTS,
            knockProtocol = knockProto,
            knockDelayMs = (prefs[Keys.KNOCK_DELAY_MS] ?: ConnectionSettings.DEFAULT_KNOCK_DELAY_MS).coerceIn(50, 2000),
            lastWanKnockEpochMs = prefs[Keys.LAST_WAN_KNOCK_EPOCH_MS] ?: 0L,
            loginEndpoint = prefs[Keys.LOGIN_ENDPOINT]?.ifBlank { ConnectionSettings.DEFAULT_LOGIN_ENDPOINT }
                ?: ConnectionSettings.DEFAULT_LOGIN_ENDPOINT,
            databaseName = prefs[Keys.DATABASE_NAME]?.ifBlank { BddhrdDatabase.DATABASE_NAME }
                ?: BddhrdDatabase.DATABASE_NAME,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            syncIntervalMinutes = (prefs[Keys.SYNC_INTERVAL_MINUTES] ?: 15).coerceIn(1, 240),
            lastSyncAt = prefs[Keys.LAST_SYNC_AT] ?: 0L,
            lastSyncMessage = prefs[Keys.LAST_SYNC_MESSAGE] ?: "Belum pernah disinkronkan",
            themeMode = savedThemeMode,
            rememberUsername = prefs[Keys.REMEMBER_USERNAME] ?: ""
        )
    }

    suspend fun getSettings(): ConnectionSettings = settingsFlow.first()

    suspend fun updateConnection(
        mode: ConnectionMode,
        serverProtocol: ServerProtocol,
        onlineHost: String,
        onlinePort: String,
        localHost: String,
        localPort: String,
        dbUser: String,
        dbPassword: String,
        basePath: String,
        useHttps: Boolean,
        knockEnabled: Boolean,
        knockPorts: String,
        knockProtocol: KnockProtocol,
        knockDelayMs: Int,
        loginEndpoint: String,
        databaseName: String
    ) {
        fun cleanHost(raw: String): String = raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")

        context.pijarDataStore.edit { prefs ->
            prefs[Keys.CONNECTION_MODE] = mode.name
            prefs[Keys.SERVER_PROTOCOL] = serverProtocol.name
            prefs[Keys.ONLINE_HOST] = cleanHost(onlineHost).ifBlank { ConnectionSettings.DEFAULT_ONLINE_HOST }
            prefs[Keys.ONLINE_PORT] = onlinePort.trim().filter { it.isDigit() }.ifBlank { ConnectionSettings.DEFAULT_ONLINE_PORT }
            prefs[Keys.LOCAL_HOST] = cleanHost(localHost).ifBlank { ConnectionSettings.DEFAULT_LOCAL_HOST }
            prefs[Keys.LOCAL_PORT] = localPort.trim().filter { it.isDigit() }.ifBlank { ConnectionSettings.DEFAULT_LOCAL_PORT }
            prefs[Keys.DB_USER] = dbUser.trim()
            prefs[Keys.DB_PASSWORD] = dbPassword
            prefs[Keys.BASE_PATH] = basePath.trim().trim('/')
            prefs[Keys.USE_HTTPS] = useHttps
            prefs[Keys.KNOCK_ENABLED] = knockEnabled
            prefs[Keys.KNOCK_PORTS] = knockPorts.trim().ifBlank { ConnectionSettings.DEFAULT_KNOCK_PORTS }
            prefs[Keys.KNOCK_PROTOCOL] = knockProtocol.name
            prefs[Keys.KNOCK_DELAY_MS] = knockDelayMs.coerceIn(50, 2000)
            prefs[Keys.LOGIN_ENDPOINT] = loginEndpoint.trim()
                .removePrefix("/")
                .ifBlank { ConnectionSettings.DEFAULT_LOGIN_ENDPOINT }
            prefs[Keys.DATABASE_NAME] = databaseName.trim()
                .ifBlank { BddhrdDatabase.DATABASE_NAME }
        }
    }

    suspend fun updateAutoSync(enabled: Boolean, intervalMinutes: Int) {
        context.pijarDataStore.edit { prefs ->
            prefs[Keys.AUTO_SYNC_ENABLED] = enabled
            prefs[Keys.SYNC_INTERVAL_MINUTES] = intervalMinutes.coerceIn(1, 240)
        }
    }

    suspend fun updateLastSync(timestamp: Long, message: String) {
        context.pijarDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_AT] = timestamp
            prefs[Keys.LAST_SYNC_MESSAGE] = message
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.pijarDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
            prefs[Keys.IS_DARK_THEME] = mode == ThemeMode.DARK
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        setThemeMode(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    suspend fun updateLastWanKnock(timestamp: Long) {
        context.pijarDataStore.edit { prefs ->
            prefs[Keys.LAST_WAN_KNOCK_EPOCH_MS] = timestamp
        }
    }

    suspend fun setRememberUsername(username: String) {
        context.pijarDataStore.edit { prefs ->
            prefs[Keys.REMEMBER_USERNAME] = username.trim()
        }
    }
}
