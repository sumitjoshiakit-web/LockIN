package com.example.ui.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TrackedApp
import com.example.guard.DistractionPresets
import com.example.service.LockInAccessibilityService
import com.example.service.LockInEnforcementService
import com.example.ui.LockInViewModel
import com.example.ui.onboarding.PermissionsHelper
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.CyberBlack
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.EmeraldSuccess
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    viewModel: LockInViewModel,
    onNavigateToSetup: () -> Unit
) {
    val context = LocalContext.current
    val cycle by viewModel.cycle.collectAsState()
    val trackedApps by viewModel.trackedApps.collectAsState()
    val updateRejectionAlert by viewModel.updateRejectionAlert.collectAsState()

    var showUninstallDialog by remember { mutableStateOf(false) }
    var uninstallDialogText by remember { mutableStateOf("") }
    var isCycleCurrentlyActive by remember { mutableStateOf(false) }

    val isActive = cycle?.isActive == true

    // Live second tickers for both Timer 1 and Timer 3
    var cycleRemainingSecs by remember { mutableLongStateOf(0L) }
    var programRemainingSecs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(cycle) {
        while (true) {
            val c = cycle
            if (c != null && c.isActive) {
                cycleRemainingSecs = c.cycleRemainingSeconds
                programRemainingSecs = c.programRemainingSeconds
            } else {
                cycleRemainingSecs = 0L
                programRemainingSecs = 0L
            }
            delay(1000L)
        }
    }

    // Timer 3 breakdown (Total Program)
    val progDays = programRemainingSecs / 86400
    val progHours = (programRemainingSecs % 86400) / 3600
    val progMins = (programRemainingSecs % 3600) / 60
    val progSecs = programRemainingSecs % 60

    // Timer 1 breakdown (Current Reset Window)
    val cycleHours = cycleRemainingSecs / 3600
    val cycleMins = (cycleRemainingSecs % 3600) / 60
    val cycleSecs = cycleRemainingSecs % 60

    val blockedCount = trackedApps.count { it.isBlocked || it.isQuotaExceeded }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        color = CyberBlack
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            item {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "LOCKIN DISCIPLINE ENGINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "Commitment Dashboard",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    val badgeBg = if (!isActive) EmeraldSuccess.copy(alpha = 0.2f) else CrimsonRed.copy(alpha = 0.2f)
                    val badgeBorder = if (!isActive) EmeraldSuccess else CrimsonRed
                    val badgeText = if (!isActive) "EDIT OPEN" else "LOCKED"
                    val badgeColor = if (!isActive) EmeraldSuccess else CrimsonRed
                    val badgeIcon = if (!isActive) Icons.Default.LockOpen else Icons.Default.Lock

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(badgeBg)
                            .border(1.dp, badgeBorder, RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = badgeColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // ==========================================
                // STRICT UPDATE & ANTI-TAMPER SHIELD BANNER
                // ==========================================
                if (isActive) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF160B10)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CrimsonRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Anti-Tamper Shield",
                                tint = CrimsonRed,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "ANTI-UPDATE & TAMPER LOCK ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = CrimsonRed,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "App updates, timer edits, and usage resets are strictly rejected until your commitment finishes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1),
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }

                // ==========================================
                // TIMER 3 HERO CARD: OVERALL PROGRAM VALIDITY
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) Color(0xFF1B0F15) else CyberSurface
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isActive) CrimsonRed.copy(alpha = 0.5f) else CyberBorder,
                            RoundedCornerShape(16.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = if (isActive) CrimsonRed else CyberCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isActive) "TIMER 3: TOTAL COMMITMENT CONTRACT" else "NO ACTIVE CONTRACT",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) CrimsonRed else CyberCyan,
                                letterSpacing = 1.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (isActive) {
                            Text(
                                text = "${progDays}d ${progHours}h ${progMins}m ${progSecs}s",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { cycle?.programProgressFraction ?: 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = CrimsonRed,
                                trackColor = CyberSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            val totalProgDays = (cycle?.totalProgramDurationSeconds ?: 0L) / 86400L
                            Text(
                                text = "Contract Length: $totalProgDays Days • Zero edits • Zero uninstalls",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        } else {
                            Text(
                                text = "Ready to Commit",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Set your 3 timers: Cycle reset, app quota, and total program duration.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onNavigateToSetup,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyberCyan,
                                    contentColor = CyberBlack
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("dashboard_start_setup_button")
                            ) {
                                Text("Configure & Lock In", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // ==========================================
                // TIMER 1 CARD: CURRENT CYCLE RESET WINDOW
                // ==========================================
                if (isActive) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CyberSurface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AmberWarning.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Repeat,
                                        contentDescription = null,
                                        tint = AmberWarning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "TIMER 1: QUOTA RESETS IN",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberWarning
                                    )
                                }

                                Text(
                                    text = "Cycle #${cycle?.currentCycleNumber ?: 1} of ${cycle?.totalEstimatedCycles ?: 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = String.format("%02dh : %02dm : %02ds", cycleHours, cycleMins, cycleSecs),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "When this timer hits 00:00:00, all app quotas reset to 0m for the next day.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Stats Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CyberSurface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Tracked Apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${trackedApps.size}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = CyberSurface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Blocked in Cycle",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$blockedCount",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (blockedCount > 0) CrimsonRed else EmeraldSuccess
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "TIMER 2: MONITORED APPS & DAILY QUOTAS",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF64748B),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (trackedApps.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CyberSurface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No Apps Tracked",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Select any installed apps from your phone in the Commit tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            } else {
                items(trackedApps) { app ->
                    TrackedAppCard(app = app)
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))

                // Unlock & Uninstall section
                OutlinedButton(
                    onClick = {
                        viewModel.unlockAndUninstall(
                            onSuccess = {
                                isCycleCurrentlyActive = false
                                uninstallDialogText = "Commitment program completed! Device Admin has been deactivated. You can now safely uninstall LockIn if you wish."
                                showUninstallDialog = true
                            },
                            onBlocked = { remDays, remHours, remMins ->
                                isCycleCurrentlyActive = true
                                uninstallDialogText = "LOCKED. $remDays days, $remHours hours, $remMins minutes left in active commitment contract! Uninstallation and Device Admin deactivation are blocked until the contract ends."
                                showUninstallDialog = true
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("unlock_uninstall_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isActive) CrimsonRed else Color(0xFF94A3B8)
                    ),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(
                            if (isActive) CrimsonRed.copy(alpha = 0.5f) else CyberBorder
                        )
                    )
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Default.Lock else Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isActive) "Unlock & Uninstall (Locked)" else "Unlock & Deactivate Admin",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (updateRejectionAlert != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdateRejectionAlert() },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Update Rejected",
                    tint = CrimsonRed,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "UPDATE REJECTED",
                    fontWeight = FontWeight.Black,
                    color = CrimsonRed
                )
            },
            text = {
                Text(
                    text = updateRejectionAlert ?: "",
                    color = Color(0xFFE2E8F0),
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissUpdateRejectionAlert() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonRed,
                        contentColor = Color.White
                    )
                ) {
                    Text("Understood", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = CyberSurface,
            shape = RoundedCornerShape(16.dp)
        )
    }

    if (showUninstallDialog) {
        AlertDialog(
            onDismissRequest = { showUninstallDialog = false },
            title = {
                Text(
                    text = if (isCycleCurrentlyActive) "UNINSTALL BLOCKED" else "UNLOCKED",
                    fontWeight = FontWeight.Bold,
                    color = if (isCycleCurrentlyActive) CrimsonRed else EmeraldSuccess
                )
            },
            text = {
                Text(
                    text = uninstallDialogText,
                    color = Color(0xFFE2E8F0)
                )
            },
            confirmButton = {
                Button(
                    onClick = { showUninstallDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCycleCurrentlyActive) CrimsonRed else CyberCyan,
                        contentColor = CyberBlack
                    )
                ) {
                    Text("Understood", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = CyberSurface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
fun TrackedAppCard(app: TrackedApp) {
    val isOver = app.isQuotaExceeded || app.isBlocked
    val progress = app.progressFraction

    val barColor by animateColorAsState(
        targetValue = when {
            isOver -> CrimsonRed
            progress >= 0.75f -> AmberWarning
            else -> CyberCyan
        },
        label = "progressBarColor"
    )

    val isWebGuard = app.packageName == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT

    Card(
        colors = CardDefaults.cardColors(
            containerColor = when {
                isOver -> Color(0xFF1E0B10)
                isWebGuard -> Color(0xFF131D27)
                else -> CyberSurface
            }
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .border(
                1.dp,
                when {
                    isOver -> CrimsonRed.copy(alpha = 0.4f)
                    isWebGuard -> CyberCyan.copy(alpha = 0.5f)
                    else -> CyberBorder
                },
                RoundedCornerShape(12.dp)
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (isWebGuard) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CyberCyan.copy(alpha = 0.2f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "WEB GUARD",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CyberCyan
                                )
                            }
                        }
                    }
                    Text(
                        text = if (isWebGuard) "Web Games & Movies Filter (Study links safe)" else app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B),
                        fontSize = 11.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                isOver -> CrimsonRed.copy(alpha = 0.2f)
                                progress >= 0.75f -> AmberWarning.copy(alpha = 0.2f)
                                else -> CyberCyan.copy(alpha = 0.15f)
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when {
                            isOver -> "BLOCKED"
                            progress >= 0.75f -> "WARNING"
                            else -> "ACTIVE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = barColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = barColor,
                trackColor = CyberSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${app.formattedUsed} used in current cycle",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
                Text(
                    text = "Quota: ${app.formattedQuota}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE2E8F0)
                )
            }
        }
    }
}
