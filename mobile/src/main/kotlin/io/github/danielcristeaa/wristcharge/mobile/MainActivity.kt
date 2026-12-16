package io.github.danielcristeaa.wristcharge.mobile

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import io.github.danielcristeaa.wristcharge.shared.WatchStalenessEvaluator
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : ComponentActivity() {
    private val expandPermissionsFromIntent = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        WatchHealthPingWorker.schedule(applicationContext)
        expandPermissionsFromIntent.value =
            intent?.getBooleanExtra(NotificationHelper.EXTRA_EXPAND_PERMISSIONS, false) == true
        setContent {
            val mobileStateFlow = remember { MobilePreferences.stateFlow(applicationContext) }
            val mobileState by mobileStateFlow.collectAsState(initial = MobileState())
            WristChargeTheme(themeMode = mobileState.themeMode) {
                MobileHomeScreen(
                    mobileState = mobileState,
                    forceExpandPermissions = expandPermissionsFromIntent.value,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_EXPAND_PERMISSIONS, false)) {
            expandPermissionsFromIntent.value = true
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileHomeScreen(
    mobileState: MobileState,
    forceExpandPermissions: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val semantic = WristChargeTheme.semanticColors

    var permissionsHealth by remember {
        mutableStateOf(PermissionsHealthChecker.check(context))
    }
    var hasRequestedNotifPermission by remember { mutableStateOf(false) }
    var connectedNodes by remember { mutableStateOf<List<Node>>(emptyList()) }
    var nodeError by remember { mutableStateOf<String?>(null) }
    var checkingNodes by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }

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
            connectedNodes = Wearable.getCapabilityClient(context)
                .getCapability(
                    AlertProtocol.CAPABILITY_WEAR_APP,
                    CapabilityClient.FILTER_REACHABLE,
                )
                .await()
                .nodes
                .sortedByDescending { it.isNearby }
        } catch (e: Exception) {
            nodeError = e.message ?: "Unable to query connected watches"
        } finally {
            checkingNodes = false
        }
        if (connectedNodes.isNotEmpty()) {
            runCatching { MobileSettingsSync.pingWatch(context) }
        }
        runCatching { MobileSettingsSync.syncWatchHealthFromDataLayer(context) }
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = WristChargeIcons.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "WristCharge",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                },
                actions = {
                    val themeIcon = when (mobileState.themeMode) {
                        ThemeMode.SYSTEM -> WristChargeIcons.ThemeSystem
                        ThemeMode.LIGHT -> WristChargeIcons.ThemeLight
                        ThemeMode.DARK -> WristChargeIcons.ThemeDark
                    }
                    Surface(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { showThemeSheet = true },
                        shape = RoundedCornerShape(11.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = themeIcon,
                                contentDescription = "Theme: ${mobileState.themeMode.label}",
                                tint = semantic.mintSoft,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroWatchStatusCard(
                connectedNodes = connectedNodes,
                nodeError = nodeError,
                checkingNodes = checkingNodes,
                mobileState = mobileState,
                onRefresh = { scope.launch { refreshNodes() } },
            )

            val staleness = remember(
                connectedNodes,
                mobileState.watchMonitoringEnabled,
                mobileState.watchLastCheckTimestampMs,
                mobileState.firstUnansweredPingAtMs,
                mobileState.lastStalenessNotifiedAtMs,
            ) {
                val effectiveLastCheck =
                    mobileState.watchLastCheckTimestampMs ?: mobileState.firstUnansweredPingAtMs
                WatchStalenessEvaluator.evaluate(
                    watchConnected = connectedNodes.isNotEmpty(),
                    watchMonitoringEnabled = mobileState.watchMonitoringEnabled,
                    watchLastCheckTimestampMs = effectiveLastCheck,
                    lastStalenessNotifiedAtMs = mobileState.lastStalenessNotifiedAtMs,
                    nowMs = System.currentTimeMillis(),
                )
            }
            val effectiveHealth = remember(
                permissionsHealth,
                mobileState.watchBatteryUnrestricted,
                mobileState.watchManufacturer,
                staleness.isStale,
            ) {
                permissionsHealth.copy(
                    watchBatteryUnrestricted = mobileState.watchBatteryUnrestricted,
                    isWatchStale = staleness.isStale,
                    watchManufacturer = mobileState.watchManufacturer,
                )
            }

            PermissionsHealthCard(
                health = effectiveHealth,
                criticalDndBypassEnabled = mobileState.criticalDndBypassEnabled,
                lowBatteryThresholds = mobileState.lowBatteryThresholds,
                forceExpanded = forceExpandPermissions,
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
                onCheckWatchHealth = { scope.launch { refreshNodes() } },
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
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
                    modifier = Modifier.padding(16.dp),
                )
            }

            AlertsSettingsCard(
                mobileState = mobileState,
                dndAccessGranted = permissionsHealth.dndAccessGranted,
                onToggleHighCharge = { enabled ->
                    scope.launch {
                        val updatedAt = System.currentTimeMillis()
                        MobilePreferences.setHighChargeAlertEnabled(context, enabled, updatedAtMs = updatedAt)
                        runCatching {
                            MobileSettingsSync.pushHighChargeAlertEnabled(context, enabled, updatedAtMs = updatedAt)
                        }
                    }
                },
                onToggleDndBypass = { enabled ->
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

    if (showThemeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(12.dp))
                ThemeMode.entries.forEach { mode ->
                    val selected = mobileState.themeMode == mode
                    val (icon, subtitle) = when (mode) {
                        ThemeMode.SYSTEM -> WristChargeIcons.ThemeSystem to "Follow device theme"
                        ThemeMode.LIGHT -> WristChargeIcons.ThemeLight to "Always light"
                        ThemeMode.DARK -> WristChargeIcons.ThemeDark to "Always dark"
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                scope.launch { MobilePreferences.setThemeMode(context, mode) }
                                showThemeSheet = false
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) semantic.goodContainer else Color.Transparent,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) semantic.good else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) semantic.onGood else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) {
                                            semantic.onGood.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                            if (selected) {
                                Icon(
                                    imageVector = WristChargeIcons.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = semantic.good,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroWatchStatusCard(
    connectedNodes: List<Node>,
    nodeError: String?,
    checkingNodes: Boolean,
    mobileState: MobileState,
    onRefresh: () -> Unit,
) {
    val semantic = WristChargeTheme.semanticColors
    val primaryNode = connectedNodes.firstOrNull()

    val dotColor = when {
        nodeError != null -> semantic.error
        primaryNode != null -> semantic.good
        else -> semantic.neutral
    }

    val titleText = when {
        nodeError != null -> "Connection check failed"
        primaryNode != null -> primaryNode.displayName
        checkingNodes -> "Checking paired watches…"
        else -> "No paired watch connected"
    }

    val connectionSegment = when {
        nodeError != null -> nodeError
        primaryNode != null -> {
            val link = if (primaryNode.isNearby) "Nearby" else "Cloud / Wi-Fi"
            if (connectedNodes.size > 1) "$link (+${connectedNodes.size - 1})" else link
        }
        else -> "Connect a watch with WristCharge installed"
    }

    val alertSegment = formatLastAlertSummary(mobileState)
    val subtitleText = if (primaryNode != null && alertSegment != null) {
        "$connectionSegment · $alertSegment"
    } else if (primaryNode != null) {
        "$connectionSegment · Tap Send Test Alert on watch"
    } else if (alertSegment != null) {
        alertSegment
    } else {
        connectionSegment
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            color = if (primaryNode != null) semantic.heroBorder else semantic.cardBorder,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = if (primaryNode != null) {
                            listOf(semantic.heroStart, semantic.heroEnd)
                        } else {
                            listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)
                        },
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Column {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !checkingNodes, onClick = onRefresh),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = WristChargeIcons.Refresh,
                            contentDescription = if (checkingNodes) "Refreshing…" else "Refresh watch connection",
                            tint = if (checkingNodes) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertsSettingsCard(
    mobileState: MobileState,
    dndAccessGranted: Boolean,
    onToggleHighCharge: (Boolean) -> Unit,
    onToggleDndBypass: (Boolean) -> Unit,
) {
    val semantic = WristChargeTheme.semanticColors
    val missingDndAccess = mobileState.criticalDndBypassEnabled && !dndAccessGranted

    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = MaterialTheme.colorScheme.primary,
        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
        uncheckedTrackColor = semantic.trackBackground,
        uncheckedBorderColor = Color.Transparent,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "ALERTS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = WristChargeIcons.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "80% Charge Alert",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "Notify when watch reaches 80% while charging",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = mobileState.highChargeAlertEnabled,
                    onCheckedChange = onToggleHighCharge,
                    colors = switchColors,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = semantic.cardBorder)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = WristChargeIcons.Bell,
                        contentDescription = null,
                        tint = if (missingDndAccess) {
                            semantic.error
                        } else if (mobileState.criticalDndBypassEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Critical DND Bypass (≤ ${NotificationHelper.CRITICAL_THRESHOLD_PERCENT}%)",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = if (missingDndAccess) {
                                "Requires Do Not Disturb access — normal alerts until granted"
                            } else {
                                "Break through Do Not Disturb when battery is critically low"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (missingDndAccess) {
                                semantic.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
                Switch(
                    checked = mobileState.criticalDndBypassEnabled,
                    onCheckedChange = onToggleDndBypass,
                    colors = switchColors,
                )
            }
        }
    }
}

private fun formatLastAlertSummary(mobileState: MobileState): String? {
    val ts = mobileState.lastAlertTimestampMs ?: return null
    val percent = mobileState.lastAlertPercent ?: return null
    val kind = when (mobileState.lastAlertType) {
        AlertProtocol.AlertType.TEST -> "Test $percent%"
        AlertProtocol.AlertType.HIGH_CHARGE -> "Charged $percent%"
        AlertProtocol.AlertType.LOW_BATTERY -> "$percent%"
    }
    val relative = DateUtils.getRelativeTimeSpanString(
        ts,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    )
    return "Last alert: $kind · $relative"
}
