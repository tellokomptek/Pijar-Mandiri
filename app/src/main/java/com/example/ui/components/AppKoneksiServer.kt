package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectionMode
import com.example.data.local.ConnectionSettings
import com.example.data.local.ServerProtocol
import com.example.data.remote.KnockProtocol
import com.example.data.remote.PortKnocker
import com.example.data.repository.ConnectionFormData

@Composable
fun KoneksiServerForm(
    settings: ConnectionSettings,
    isTesting: Boolean,
    connectionStatus: String?,
    onTest: (ConnectionFormData) -> Unit,
    onSaveAndSync: (ConnectionFormData) -> Unit,
    saveButtonLabel: String = "Simpan & Sinkron",
    modifier: Modifier = Modifier
) {
    var mode by remember(settings.connectionMode) { mutableStateOf(settings.connectionMode) }
    var serverProtocol by remember(settings.serverProtocol) { mutableStateOf(settings.serverProtocol) }
    var onlineHost by remember(settings.onlineHost) { mutableStateOf(settings.onlineHost) }
    var onlinePort by remember(settings.onlinePort) { mutableStateOf(settings.onlinePort) }
    var localHost by remember(settings.localHost) { mutableStateOf(settings.localHost) }
    var localPort by remember(settings.localPort) { mutableStateOf(settings.localPort) }
    var dbUser by remember(settings.dbUser) { mutableStateOf(settings.dbUser) }
    var dbPassword by remember(settings.dbPassword) { mutableStateOf(settings.dbPassword) }
    var showDbPassword by remember { mutableStateOf(false) }
    var basePath by remember(settings.basePath) { mutableStateOf(settings.basePath) }
    var useHttps by remember(settings.useHttps) { mutableStateOf(settings.useHttps) }
    var knockEnabled by remember(settings.knockEnabled) { mutableStateOf(settings.knockEnabled) }
    var knockPorts by remember(settings.knockPorts) { mutableStateOf(settings.knockPorts) }
    var knockProtocol by remember(settings.knockProtocol) { mutableStateOf(settings.knockProtocol) }
    var knockDelayText by remember(settings.knockDelayMs) { mutableStateOf(settings.knockDelayMs.toString()) }
    var endpoint by remember(settings.loginEndpoint) { mutableStateOf(settings.loginEndpoint) }
    var databaseName by remember(settings.databaseName) { mutableStateOf(settings.databaseName) }

    val displayedHost = if (mode == ConnectionMode.ONLINE) onlineHost else localHost
    val displayedPort = if (mode == ConnectionMode.ONLINE) onlinePort else localPort

    fun buildForm(): ConnectionFormData = ConnectionFormData(
        mode = mode,
        serverProtocol = serverProtocol,
        onlineHost = onlineHost,
        onlinePort = onlinePort,
        localHost = localHost,
        localPort = localPort,
        dbUser = dbUser,
        dbPassword = dbPassword,
        basePath = basePath,
        useHttps = useHttps,
        knockEnabled = knockEnabled,
        knockPorts = knockPorts,
        knockProtocol = knockProtocol,
        knockDelayMs = (knockDelayText.toIntOrNull() ?: ConnectionSettings.DEFAULT_KNOCK_DELAY_MS).coerceIn(50, 2000),
        loginEndpoint = endpoint,
        databaseName = databaseName
    )

    val knockPreview = remember(displayedHost, knockPorts) {
        val parsed = PortKnocker.parsePorts(knockPorts)
        if (parsed.isEmpty()) "Tidak ada port knock"
        else parsed.joinToString(" → ") { "$displayedHost:$it" }
    }

    val previewTarget = buildForm().let {
        val addr = if (it.activePort.isNotBlank()) "${it.activeHost}:${it.activePort}" else it.activeHost
        val db = databaseName.trim().ifBlank { "bddhrd" }
        val ep = endpoint.trim().removePrefix("/").ifBlank { ConnectionSettings.DEFAULT_LOGIN_ENDPOINT }
        if (it.activeHost.isBlank()) {
            "Alamat server belum lengkap"
        } else if (serverProtocol == ServerProtocol.MYSQL) {
            "jdbc:mysql://$addr/$db • Tabel: $ep"
        } else {
            val url = it.buildBaseUrl()
            "$addr ($url$ep)"
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Online / Lokal mode selector
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ConnectionMode.entries.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = mode == item,
                    onClick = { mode = item },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = ConnectionMode.entries.size),
                    icon = {
                        Icon(
                            imageVector = if (item == ConnectionMode.ONLINE) Icons.Outlined.Cloud else Icons.Outlined.Lan,
                            contentDescription = item.label,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag(if (item == ConnectionMode.ONLINE) "mode_online_button" else "mode_lokal_button")
                ) {
                    Text(item.label)
                }
            }
        }

        // IP / Host + Port (automatically defaults per mode)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = displayedHost,
                onValueChange = { value ->
                    if (mode == ConnectionMode.ONLINE) onlineHost = value else localHost = value
                },
                label = { Text(if (mode == ConnectionMode.ONLINE) "IP Publik" else "IP Lokal") },
                placeholder = {
                    Text(
                        if (mode == ConnectionMode.ONLINE) ConnectionSettings.DEFAULT_ONLINE_HOST
                        else ConnectionSettings.DEFAULT_LOCAL_HOST
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = pijarTextFieldColors(),
                modifier = Modifier
                    .weight(1.7f)
                    .testTag("server_host_input")
            )
            OutlinedTextField(
                value = displayedPort,
                onValueChange = { value ->
                    val digits = value.filter { it.isDigit() }.take(5)
                    if (mode == ConnectionMode.ONLINE) onlinePort = digits else localPort = digits
                },
                label = { Text("Port") },
                placeholder = {
                    Text(
                        if (mode == ConnectionMode.ONLINE) ConnectionSettings.DEFAULT_ONLINE_PORT
                        else ConnectionSettings.DEFAULT_LOCAL_PORT
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = pijarTextFieldColors(),
                modifier = Modifier
                    .weight(0.95f)
                    .testTag("server_port_input")
            )
        }

        // Protocol selector: MySQL direct vs HTTP API
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ServerProtocol.entries.forEachIndexed { index, proto ->
                SegmentedButton(
                    selected = serverProtocol == proto,
                    onClick = { serverProtocol = proto },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = ServerProtocol.entries.size),
                    icon = {
                        Icon(
                            imageVector = if (proto == ServerProtocol.MYSQL) Icons.Outlined.Storage else Icons.Outlined.Http,
                            contentDescription = proto.label,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag(
                        if (proto == ServerProtocol.MYSQL) "protocol_mysql_button" else "protocol_http_button"
                    )
                ) {
                    Text(proto.label)
                }
            }
        }

        // MySQL Database credentials (direct JDBC connection)
        AnimatedVisibility(
            visible = serverProtocol == ServerProtocol.MYSQL,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Kredensial Database MySQL",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Samakan User & Password DB dengan konfigurasi MySQL aplikasi Kayu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = dbUser,
                        onValueChange = { dbUser = it },
                        label = { Text("User Database (MySQL)") },
                        placeholder = { Text("Contoh: user_db") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Person, contentDescription = "User database")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = pijarTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("db_user_input")
                    )
                    OutlinedTextField(
                        value = dbPassword,
                        onValueChange = { dbPassword = it },
                        label = { Text("Password Database (MySQL)") },
                        placeholder = { Text("Password koneksi MySQL") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = "Password database")
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showDbPassword = !showDbPassword },
                                modifier = Modifier.testTag("toggle_db_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showDbPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showDbPassword) "Sembunyikan password database" else "Lihat password database"
                                )
                            }
                        },
                        visualTransformation = if (showDbPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = pijarTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("db_password_input")
                    )
                }
            }
        }

        // Optional Path + Protocol chips (only for HTTP API)
        AnimatedVisibility(
            visible = serverProtocol == ServerProtocol.HTTP,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = basePath,
                    onValueChange = { basePath = it },
                    label = { Text("Folder / Path (opsional)") },
                    placeholder = { Text("api") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = pijarTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !useHttps,
                        onClick = { useHttps = false },
                        label = { Text("HTTP") }
                    )
                    FilterChip(
                        selected = useHttps,
                        onClick = { useHttps = true },
                        label = { Text("HTTPS") }
                    )
                }
            }
        }

        // Knock configuration (only when Online mode is active)
        AnimatedVisibility(
            visible = mode == ConnectionMode.ONLINE,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Security,
                                contentDescription = "Port Knock",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Port Knock (Online)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = knockPreview,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Switch(
                            checked = knockEnabled,
                            onCheckedChange = { knockEnabled = it },
                            modifier = Modifier.testTag("knock_enabled_switch")
                        )
                    }

                    AnimatedVisibility(visible = knockEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = knockPorts,
                                onValueChange = { knockPorts = it },
                                label = { Text("Urutan Port Knock") },
                                placeholder = { Text(ConnectionSettings.DEFAULT_KNOCK_PORTS) },
                                supportingText = { Text("Default: 7000,8000,9000 lalu uji sampai konek ke $displayedHost:$displayedPort") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                colors = pijarTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("knock_ports_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                KnockProtocol.entries.forEach { proto ->
                                    FilterChip(
                                        selected = knockProtocol == proto,
                                        onClick = { knockProtocol = proto },
                                        label = { Text(proto.label) }
                                    )
                                }
                                OutlinedTextField(
                                    value = knockDelayText,
                                    onValueChange = { knockDelayText = it.filter { ch -> ch.isDigit() }.take(4) },
                                    label = { Text("Jeda (ms)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                colors = pijarTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Database & Login Endpoint (IP/Port sama dengan Kayu, Database beda)
        OutlinedTextField(
            value = databaseName,
            onValueChange = { databaseName = it },
            label = { Text("Nama Database (berbeda dari Kayu)") },
            placeholder = { Text("bddhrd") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
                colors = pijarTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("database_name_input")
        )

        OutlinedTextField(
            value = endpoint,
            onValueChange = { endpoint = it },
            label = { Text(if (serverProtocol == ServerProtocol.MYSQL) "Tabel Login" else "Endpoint Login") },
            placeholder = { Text("login_app.mlebu") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = pijarTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_endpoint_input")
        )

        // Target preview pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = "Target (${mode.label}) • DB: ${databaseName.ifBlank { "bddhrd" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = previewTarget,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Live test / knock / sync status
        if (!connectionStatus.isNullOrBlank()) {
            val isError = connectionStatus.startsWith("✗") || connectionStatus.contains("gagal", ignoreCase = true)
            val isOk = connectionStatus.startsWith("✓") || connectionStatus.contains("tersinkron", ignoreCase = true)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isError -> MaterialTheme.colorScheme.errorContainer
                    isOk -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = connectionStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isError -> MaterialTheme.colorScheme.onErrorContainer
                        isOk -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Test & Simpan buttons side-by-side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onTest(buildForm()) },
                enabled = !isTesting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("test_connection_button")
            ) {
                if (isTesting) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Menguji...")
                } else {
                    Text("Test")
                }
            }
            Button(
                onClick = { onSaveAndSync(buildForm()) },
                enabled = !isTesting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("save_server_config_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(saveButtonLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
