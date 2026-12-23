package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Hg6245dReferenceData
import com.example.model.OntBackupProfile

@Composable
fun VaultGuideScreen(
    backupProfile: OntBackupProfile,
    selectedGuideId: String,
    statusMessage: String?,
    onToggleChecklist: (String, Boolean) -> Unit,
    onSaveProfile: (OntBackupProfile) -> Unit,
    onSelectGuide: (String) -> Unit,
    buildExportText: (OntBackupProfile) -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var ponSerial by remember(backupProfile.ponSerial) { mutableStateOf(backupProfile.ponSerial) }
    var loid by remember(backupProfile.loid) { mutableStateOf(backupProfile.loid) }
    var ploamPassword by remember(backupProfile.ploamPassword) { mutableStateOf(backupProfile.ploamPassword) }
    var wanVlanId by remember(backupProfile.wanVlanId) { mutableStateOf(backupProfile.wanVlanId) }
    var macAddress by remember(backupProfile.macAddress) { mutableStateOf(backupProfile.macAddress) }
    var superAdminUser by remember(backupProfile.superAdminUser) { mutableStateOf(backupProfile.superAdminUser) }
    var notes by remember(backupProfile.notes) { mutableStateOf(backupProfile.notes) }

    val currentDraft = OntBackupProfile(
        ponSerial = ponSerial.trim(),
        loid = loid.trim(),
        ploamPassword = ploamPassword.trim(),
        wanVlanId = wanVlanId.trim(),
        macAddress = macAddress.trim(),
        superAdminUser = superAdminUser.trim(),
        notes = notes.trim(),
        targetRouterIp = backupProfile.targetRouterIp,
        httpPort = backupProfile.httpPort,
        tftpPort = backupProfile.tftpPort,
        completedChecklistIds = backupProfile.completedChecklistIds
    )

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(buildExportText(currentDraft).toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (statusMessage != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            item {
                PreFlashChecklistCard(
                    completedIds = backupProfile.completedChecklistIds,
                    onToggleChecklist = onToggleChecklist
                )
            }

            item {
                GponBackupVaultCard(
                    ponSerial = ponSerial,
                    onPonSerialChange = { ponSerial = it },
                    loid = loid,
                    onLoidChange = { loid = it },
                    ploamPassword = ploamPassword,
                    onPloamChange = { ploamPassword = it },
                    wanVlanId = wanVlanId,
                    onWanVlanChange = { wanVlanId = it },
                    macAddress = macAddress,
                    onMacChange = { macAddress = it },
                    superAdminUser = superAdminUser,
                    onSuperAdminChange = { superAdminUser = it },
                    notes = notes,
                    onNotesChange = { notes = it },
                    onSave = { onSaveProfile(currentDraft) },
                    onExport = {
                        onSaveProfile(currentDraft)
                        exportDocumentLauncher.launch("hg6245d_pldt_backup.txt")
                    },
                    onShare = {
                        onSaveProfile(currentDraft)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "HG6245D PLDT Backup Vault")
                            putExtra(Intent.EXTRA_TEXT, buildExportText(currentDraft))
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share HG6245D Backup"))
                    }
                )
            }

            item {
                FlashGuideSwitcherCard(
                    selectedGuideId = selectedGuideId,
                    onSelectGuide = onSelectGuide
                )
            }
        }
    }
}

@Composable
private fun PreFlashChecklistCard(
    completedIds: Set<String>,
    onToggleChecklist: (String, Boolean) -> Unit
) {
    val items = Hg6245dReferenceData.preFlashChecklist
    val doneCount = items.count { it.id in completedIds }
    val progress = if (items.isEmpty()) 0f else doneCount.toFloat() / items.size.toFloat()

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Pre-Flash Safety Checklist",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Text(
                    text = "$doneCount/${items.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )

            items.forEach { item ->
                val checked = item.id in completedIds
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleChecklist(item.id, !checked) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleChecklist(item.id, it) }
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 6.dp, end = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = item.detail,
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

@Composable
private fun GponBackupVaultCard(
    ponSerial: String,
    onPonSerialChange: (String) -> Unit,
    loid: String,
    onLoidChange: (String) -> Unit,
    ploamPassword: String,
    onPloamChange: (String) -> Unit,
    wanVlanId: String,
    onWanVlanChange: (String) -> Unit,
    macAddress: String,
    onMacChange: (String) -> Unit,
    superAdminUser: String,
    onSuperAdminChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    onSave: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit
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
            Text(
                text = "PLDT GPON / LOID Backup Vault",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Save your original PLDT fiber registration parameters offline before cross-flashing to Brazilian firmware.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = ponSerial,
                onValueChange = onPonSerialChange,
                label = { Text("GPON Serial Number (e.g. FHTTxxxxxxxx)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pon_serial_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = loid,
                    onValueChange = onLoidChange,
                    label = { Text("LOID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = wanVlanId,
                    onValueChange = onWanVlanChange,
                    label = { Text("WAN VLAN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = ploamPassword,
                    onValueChange = onPloamChange,
                    label = { Text("PLOAM Password") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = macAddress,
                    onValueChange = onMacChange,
                    label = { Text("Base MAC") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = superAdminUser,
                onValueChange = onSuperAdminChange,
                label = { Text("SuperAdmin Username / Reference") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = onNotesChange,
                label = { Text("MTD / Hardware Notes (e.g. PCB rev, PPPoE)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_vault_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save")
                }
                OutlinedButton(
                    onClick = onExport,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_vault_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.export_backup_button))
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("share_vault_button")
                ) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = stringResource(R.string.share_backup_button),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlashGuideSwitcherCard(
    selectedGuideId: String,
    onSelectGuide: (String) -> Unit
) {
    val guides = Hg6245dReferenceData.methodGuides
    val activeGuide = guides.firstOrNull { it.id == selectedGuideId } ?: guides.first()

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "PLDT → Brazilian Flashing Paths",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                guides.forEach { guide ->
                    FilterChip(
                        selected = guide.id == activeGuide.id,
                        onClick = { onSelectGuide(guide.id) },
                        label = { Text(guide.title.substringBefore(" ·")) }
                    )
                }
            }

            Text(
                text = activeGuide.title,
                style = MaterialTheme.typography.titleMedium
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = activeGuide.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Text(
                text = activeGuide.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(text = "Prerequisites", style = MaterialTheme.typography.labelLarge)
            activeGuide.prerequisites.forEach { req ->
                Text(
                    text = "• $req",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(text = "Steps", style = MaterialTheme.typography.labelLarge)
            activeGuide.steps.forEachIndexed { idx, step ->
                Text(
                    text = "${idx + 1}. $step",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = activeGuide.caution,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}
