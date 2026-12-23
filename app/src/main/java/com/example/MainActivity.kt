package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppTab
import com.example.ui.OntFlashViewModel
import com.example.ui.screens.ConsoleProbeScreen
import com.example.ui.screens.FirmwareServerScreen
import com.example.ui.screens.VaultGuideScreen
import com.example.ui.theme.OntFlashTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OntFlashTheme {
                OntFlashRootApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OntFlashRootApp(
    viewModel: OntFlashViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val telnetState by viewModel.telnetState.collectAsStateWithLifecycle()
    val backupProfile by viewModel.backupProfile.collectAsStateWithLifecycle()

    val context = LocalContext.current
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                viewModel.refreshUsbDevices()
            }
        }
        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    BackHandler(enabled = uiState.selectedTab != AppTab.FIRMWARE) {
        viewModel.selectTab(AppTab.FIRMWARE)
    }

    val navItems = listOf(
        Triple(
            AppTab.FIRMWARE,
            stringResource(R.string.nav_firmware),
            Icons.Filled.Memory to Icons.Outlined.Memory
        ),
        Triple(
            AppTab.CONSOLE,
            stringResource(R.string.nav_console),
            Icons.Filled.Terminal to Icons.Outlined.Terminal
        ),
        Triple(
            AppTab.VAULT,
            stringResource(R.string.nav_vault),
            Icons.Filled.Security to Icons.Outlined.Security
        )
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = uiState.selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = uiState.selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (uiState.selectedTab) {
                        AppTab.FIRMWARE -> FirmwareServerScreen(
                            uiState = uiState,
                            serverState = serverState,
                            onFirmwareSelected = viewModel::inspectFirmwareUri,
                            onClearFirmware = viewModel::clearFirmware,
                            onRefreshLan = viewModel::refreshNetworkInterfaces,
                            onHttpPortChange = viewModel::updateHttpPortInput,
                            onTftpPortChange = viewModel::updateTftpPortInput,
                            onToggleHttpServer = viewModel::toggleHttpServer,
                            onToggleTftpServer = viewModel::toggleTftpServer,
                            onClearLogs = viewModel::clearServerLogs
                        )

                        AppTab.CONSOLE -> ConsoleProbeScreen(
                            uiState = uiState,
                            telnetState = telnetState,
                            onTargetIpChange = viewModel::updateTargetRouterIp,
                            onTelnetPortChange = viewModel::updateTelnetPort,
                            onProbePorts = viewModel::probeRouterPorts,
                            onToggleTelnet = viewModel::toggleTelnetConnection,
                            onSendCommand = viewModel::sendTelnetCommand,
                            onClearTelnet = viewModel::clearTelnetOutput,
                            onScanUsb = viewModel::refreshUsbDevices
                        )

                        AppTab.VAULT -> VaultGuideScreen(
                            backupProfile = backupProfile,
                            selectedGuideId = uiState.selectedGuideId,
                            statusMessage = uiState.statusBannerMessage,
                            onToggleChecklist = viewModel::toggleChecklistItem,
                            onSaveProfile = viewModel::saveBackupProfile,
                            onSelectGuide = viewModel::selectGuide,
                            buildExportText = viewModel::formatBackupExportText
                        )
                    }
                }
            }
        }
    }
}
