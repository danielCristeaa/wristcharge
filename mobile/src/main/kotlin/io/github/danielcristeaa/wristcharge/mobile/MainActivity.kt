package io.github.danielcristeaa.wristcharge.mobile

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        setContent {
            val mobileState by MobilePreferences.stateFlow(this)
                .collectAsState(initial = MobileState())
            WristChargeTheme(themeMode = mobileState.themeMode) {
                MobileHomeScreen(mobileState = mobileState)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileHomeScreen(mobileState: MobileState) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var permissionsHealth by remember {
        mutableStateOf(PermissionsHealthChecker.check(context))
    }
    var hasRequestedNotifPermission by remember { mutableStateOf(false) }
    var connectedNodes by remember { mutableStateOf<List<Node>>(emptyList()) }
    var nodeError by remember { mutableStateOf<String?>(null) }
    var checkingNodes by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        hasRequestedNotifPermission = true
        permissionsHealth = PermissionsHealthChecker.check(context)
    }

    suspend fun refreshNodes() {
        checkingNodes = true
        nodeError = null
        try {
            connectedNodes = Wearable.getNodeClient(context).connectedNodes.await()
        } catch (e: Exception) {
            nodeError = e.message ?: "Unable to query connected watches"
        } finally {
            checkingNodes = false
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            hasRequestedNotifPermission = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        refreshNodes()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionsHealth = PermissionsHealthChecker.check(context)
                NotificationHelper.ensureChannel(context)
                scope.launch { refreshNodes() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("WristCharge") })
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Watch Connection",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    when {
                        nodeError != null -> Text(
                            text = "Error: $nodeError",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        connectedNodes.isEmpty() -> Text(
                            text = if (checkingNodes) "Checking paired watches…" else "No paired watch connected",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        else -> connectedNodes.forEach { node ->
                            val nearby = if (node.isNearby) "Nearby" else "Cloud / Wi-Fi"
                            Text(
                                text = "Connected: ${node.displayName} ($nearby)",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        enabled = !checkingNodes,
                        onClick = { scope.launch { refreshNodes() } },
                    ) {
                        Text(if (checkingNodes) "Refreshing…" else "Refresh")
                    }
                }
            }

            PermissionsHealthCard(
                health = permissionsHealth,
                lowBatteryThresholds = mobileState.lowBatteryThresholds,
                onFixNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationHelper.hasNotificationPermission(context)
                    ) {
                        val activity = context as? Activity
                        if (!hasRequestedNotifPermission ||
                            (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                                activity,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ))
                        ) {
                            hasRequestedNotifPermission = true
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            PermissionsDeepLinks.openNotificationSettings(context)
                        }
                    } else {
                        PermissionsDeepLinks.openNotificationSettings(context)
                    }
                },
                onOpenBatterySettings = { PermissionsDeepLinks.openBatterySettings(context) },
                onOpenDndSettings = { PermissionsDeepLinks.openDndAccessSettings(context) },
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Last Received Alert",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val ts = mobileState.lastAlertTimestampMs
                    if (ts == null) {
                        Text(
                            text = "No alerts received yet. Tap \"Send Test Alert\" on your watch to verify.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        val formatted = DateFormat.getDateTimeInstance(
                            DateFormat.MEDIUM,
                            DateFormat.SHORT,
                        ).format(Date(ts))
                        val kind = when (mobileState.lastAlertType) {
                            AlertProtocol.AlertType.TEST -> "Test Alert"
                            AlertProtocol.AlertType.HIGH_CHARGE -> "Charged ${mobileState.lastAlertThreshold}%"
                            AlertProtocol.AlertType.LOW_BATTERY -> "Threshold ${mobileState.lastAlertThreshold}%"
                        }
                        Text(
                            text = "$kind · Watch at ${mobileState.lastAlertPercent}%",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Alerts",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LowBatteryThresholdsSection(
                        thresholds = mobileState.lowBatteryThresholds,
                        onUpdateThresholds = { updated ->
                            scope.launch {
                                val normalized = AlertProtocol.normalizeThresholds(updated)
                                MobilePreferences.setLowBatteryThresholds(context, normalized)
                                runCatching {
                                    MobileSettingsSync.pushLowBatteryThresholds(context, normalized)
                                }
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = "80% Charge Alert",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = "Notify when watch reaches 80% while charging",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(
                            checked = mobileState.highChargeAlertEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    MobilePreferences.setHighChargeAlertEnabled(context, enabled)
                                    runCatching {
                                        MobileSettingsSync.pushHighChargeAlertEnabled(context, enabled)
                                    }
                                }
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = "Bypass DND for critical alerts (≤ ${NotificationHelper.CRITICAL_THRESHOLD_PERCENT}%)",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            val missingDndAccess =
                                mobileState.criticalDndBypassEnabled && !permissionsHealth.dndAccessGranted
                            Text(
                                text = if (missingDndAccess) {
                                    "Requires Do Not Disturb access — using normal alerts until granted"
                                } else {
                                    "Break through Do Not Disturb when watch battery is critically low"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (missingDndAccess) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Switch(
                            checked = mobileState.criticalDndBypassEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    MobilePreferences.setCriticalDndBypassEnabled(context, enabled)
                                }
                                if (enabled) {
                                    if (permissionsHealth.dndAccessGranted) {
                                        NotificationHelper.ensureChannel(context)
                                    } else {
                                        PermissionsDeepLinks.openDndAccessSettings(context)
                                    }
                                }
                            },
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val modes = ThemeMode.entries
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = mobileState.themeMode == mode,
                                onClick = {
                                    scope.launch {
                                        MobilePreferences.setThemeMode(context, mode)
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = modes.size,
                                ),
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }
        }
    }
}
