package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FirmwareImageInfo
import com.example.model.ServerRuntimeState
import com.example.ui.OntFlashUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirmwareServerScreen(
    uiState: OntFlashUiState,
    serverState: ServerRuntimeState,
    onFirmwareSelected: (Uri) -> Unit,
    onClearFirmware: () -> Unit,
    onRefreshLan: () -> Unit,
    onHttpPortChange: (String) -> Unit,
    onTftpPortChange: (String) -> Unit,
    onToggleHttpServer: () -> Unit,
    onToggleTftpServer: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onFirmwareSelected(uri)
        }
    }

    val primaryLanIp = uiState.lanAddresses.firstOrNull()?.ipAddress ?: "192.168.1.x"

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HeroSchematicHeader(
                    firmwareLoaded = uiState.firmwareInfo != null,
                    httpRunning = serverState.httpRunning,
                    tftpRunning = serverState.tftpRunning
                )
            }

            item {
                FirmwareInspectorCard(
                    isLoading = uiState.isInspectingFirmware,
                    firmwareInfo = uiState.firmwareInfo,
                    errorText = uiState.firmwareError,
                    onPickFile = { documentPicker.launch(arrayOf("*/*")) },
                    onClearFile = onClearFirmware,
                    onCopyHash = { label, value ->
                        copyToClipboard(context, label, value)
                    }
                )
            }

            item {
                LanServerControlCard(
                    uiState = uiState,
                    serverState = serverState,
                    primaryLanIp = primaryLanIp,
                    onRefreshLan = onRefreshLan,
                    onHttpPortChange = onHttpPortChange,
                    onTftpPortChange = onTftpPortChange,
                    onToggleHttpServer = onToggleHttpServer,
                    onToggleTftpServer = onToggleTftpServer,
                    onCopyCommand = { label, cmd -> copyToClipboard(context, label, cmd) }
                )
            }

            item {
                ServerLogCard(
                    serverState = serverState,
                    onClearLogs = onClearLogs
                )
            }
        }
    }
}

@Composable
private fun HeroSchematicHeader(
    firmwareLoaded: Boolean,
    httpRunning: Boolean,
    tftpRunning: Boolean
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hg6245d_banner_1798006686596),
                contentDescription = "HG6245D GPON schematic hardware illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.25f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = if (firmwareLoaded) "IMAGE READY" else "NO .BIN",
                        active = firmwareLoaded
                    )
                    StatusPill(
                        label = if (httpRunning) "HTTP LIVE" else "HTTP OFF",
                        active = httpRunning
                    )
                    StatusPill(
                        label = if (tftpRunning) "TFTP LIVE" else "TFTP OFF",
                        active = tftpRunning
                    )
                }
                Text(
                    text = "HG6245D Firmware Bench",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.hero_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, active: Boolean) {
    val container = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = container,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FirmwareInspectorCard(
    isLoading: Boolean,
    firmwareInfo: FirmwareImageInfo?,
    errorText: String?,
    onPickFile: () -> Unit,
    onClearFile: () -> Unit,
    onCopyHash: (String, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (firmwareInfo?.apkMetadata != null) {
                            Icons.Default.Android
                        } else {
                            Icons.Default.Memory
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (firmwareInfo?.apkMetadata != null) {
                            "APK & Package Inspector"
                        } else {
                            ".bin / .apk Inspector"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                if (firmwareInfo != null) {
                    IconButton(
                        onClick = onClearFile,
                        modifier = Modifier.testTag("clear_firmware_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.clear_bin_button)
                        )
                    }
                }
            }

            if (errorText != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text(
                        text = "Computing SHA-256, MD5 & parsing binary header...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (firmwareInfo == null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.no_firmware_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.no_firmware_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = firmwareInfo.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatBytes(firmwareInfo.sizeBytes)} · ${firmwareInfo.detectedFormat}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = if (firmwareInfo.warnings.isEmpty()) {
                                Icons.Default.Verified
                            } else {
                                Icons.Default.WarningAmber
                            },
                            contentDescription = "Firmware status",
                            tint = if (firmwareInfo.warnings.isEmpty()) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        )
                    }

                    if (firmwareInfo.detectedSignatures.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            firmwareInfo.detectedSignatures.forEach { sig ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = sig,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    HashRow(
                        label = "SHA-256",
                        value = firmwareInfo.sha256,
                        onCopy = { onCopyHash("SHA-256", firmwareInfo.sha256) }
                    )
                    HashRow(
                        label = "MD5",
                        value = firmwareInfo.md5,
                        onCopy = { onCopyHash("MD5", firmwareInfo.md5) }
                    )

                    val apkMeta = firmwareInfo.apkMetadata
                    if (apkMeta != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "APK ARCHIVE DETAILS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "${apkMeta.appLabel} (${apkMeta.packageName})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Version ${apkMeta.versionName} (${apkMeta.versionCode}) · Min SDK ${apkMeta.minSdk ?: "?"} · Target SDK ${apkMeta.targetSdk}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                val permSummary = if (apkMeta.requestedPermissions.isEmpty()) {
                                    "Permissions: None requested"
                                } else {
                                    "Permissions (${apkMeta.requestedPermissions.size}): " +
                                        apkMeta.requestedPermissions.take(4)
                                            .joinToString(", ") { it.substringAfterLast('.') } +
                                        if (apkMeta.requestedPermissions.size > 4) "…" else ""
                                }
                                Text(
                                    text = permSummary,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "HEADER MAGIC (FIRST 64 BYTES)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = firmwareInfo.magicHexPreview,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "ASCII: ${firmwareInfo.asciiHeaderPreview}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedVisibility(visible = firmwareInfo.warnings.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                firmwareInfo.warnings.forEach { warn ->
                                    Text(
                                        text = "• $warn",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onPickFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("select_bin_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.pick_bin_button))
            }
        }
    }
}

@Composable
private fun HashRow(label: String, value: String, onCopy: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy $label",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LanServerControlCard(
    uiState: OntFlashUiState,
    serverState: ServerRuntimeState,
    primaryLanIp: String,
    onRefreshLan: () -> Unit,
    onHttpPortChange: (String) -> Unit,
    onTftpPortChange: (String) -> Unit,
    onToggleHttpServer: () -> Unit,
    onToggleTftpServer: () -> Unit,
    onCopyCommand: (String, String) -> Unit
) {
    val fileName = uiState.firmwareInfo?.fileName ?: "brazil_fw.bin"
    val httpCmd = "wget http://$primaryLanIp:${uiState.httpPortInput.ifBlank { "8080" }}/$fileName -O /tmp/fw.bin"
    val tftpCmd = "tftp -g -r $fileName -l /tmp/fw.bin $primaryLanIp ${uiState.tftpPortInput.ifBlank { "6969" }}"

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "LAN Firmware Server",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                IconButton(
                    onClick = onRefreshLan,
                    modifier = Modifier.testTag("refresh_lan_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh LAN IP addresses"
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Router,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Phone LAN Interfaces",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (uiState.lanAddresses.isEmpty()) {
                        Text(
                            text = "No active Wi-Fi/LAN IPv4 found. Connect to the HG6245D Wi-Fi or LAN first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    } else {
                        uiState.lanAddresses.forEach { addr ->
                            Text(
                                text = "${addr.interfaceName}: ${addr.ipAddress}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.httpPortInput,
                        onValueChange = onHttpPortChange,
                        label = { Text("HTTP Port") },
                        singleLine = true,
                        enabled = !serverState.httpRunning,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("http_port_input")
                    )
                    FilledTonalButton(
                        onClick = onToggleHttpServer,
                        enabled = uiState.firmwareInfo != null || serverState.httpRunning,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (serverState.httpRunning) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (serverState.httpRunning) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_http_button")
                    ) {
                        Icon(
                            imageVector = if (serverState.httpRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (serverState.httpRunning) {
                                stringResource(R.string.stop_http_server)
                            } else {
                                stringResource(R.string.start_http_server)
                            }
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.tftpPortInput,
                        onValueChange = onTftpPortChange,
                        label = { Text("TFTP UDP") },
                        singleLine = true,
                        enabled = !serverState.tftpRunning,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tftp_port_input")
                    )
                    FilledTonalButton(
                        onClick = onToggleTftpServer,
                        enabled = uiState.firmwareInfo != null || serverState.tftpRunning,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (serverState.tftpRunning) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (serverState.tftpRunning) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_tftp_button")
                    ) {
                        Icon(
                            imageVector = if (serverState.tftpRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (serverState.tftpRunning) {
                                stringResource(R.string.stop_tftp_server)
                            } else {
                                stringResource(R.string.start_tftp_server)
                            }
                        )
                    }
                }
            }

            Text(
                text = "Served: HTTP ${serverState.httpDownloads}x (${formatBytes(serverState.httpBytesServed)}) · TFTP ${serverState.tftpTransfers}x (${serverState.tftpBlocksSent} blocks)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            val isApkLoaded = uiState.firmwareInfo?.apkMetadata != null
            if (isApkLoaded) {
                val httpPortVal = uiState.httpPortInput.ifBlank { "8080" }
                val localUrl = "http://127.0.0.1:$httpPortVal/$fileName"
                val lanUrl = "http://$primaryLanIp:$httpPortVal/$fileName"
                val context = LocalContext.current
                CommandCopyBox(
                    title = "LAN Device Browser URL (Open to Install APK)",
                    command = lanUrl,
                    onCopy = { onCopyCommand("APK LAN URL", lanUrl) }
                )
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(localUrl)))
                        }
                    },
                    enabled = serverState.httpRunning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_apk_browser_button")
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (serverState.httpRunning) "Open APK URL in Browser" else "Start HTTP Server to Open in Browser")
                }
            } else {
                CommandCopyBox(
                    title = "Router Shell (HTTP wget)",
                    command = httpCmd,
                    onCopy = { onCopyCommand("HTTP wget command", httpCmd) }
                )
                CommandCopyBox(
                    title = "Router Shell (BusyBox TFTP)",
                    command = tftpCmd,
                    onCopy = { onCopyCommand("TFTP command", tftpCmd) }
                )
            }
        }
    }
}

@Composable
private fun CommandCopyBox(
    title: String,
    command: String,
    onCopy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = command,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy $title",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ServerLogCard(
    serverState: ServerRuntimeState,
    onClearLogs: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transfer & Socket Log",
                    style = MaterialTheme.typography.titleMedium
                )
                AssistChip(
                    onClick = onClearLogs,
                    label = { Text("Clear Log") }
                )
            }

            if (serverState.logs.isEmpty()) {
                Text(
                    text = "No requests yet. Start HTTP or TFTP server after loading a .bin file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    serverState.logs.take(15).forEach { log ->
                        val color = if (log.isError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                        Text(
                            text = "[${log.timestamp}] ${log.protocol}: ${log.message}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = color
                        )
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}
