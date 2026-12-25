package com.example.ui.diagnostics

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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.example.ui.LockInViewModel
import com.example.ui.block.BlockActivity
import com.example.ui.gate.AccessibilityGateActivity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.CyberBlack
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.EmeraldSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(viewModel: LockInViewModel) {
    val context = LocalContext.current
    val tamperLogs by viewModel.tamperLogs.collectAsState()
    val cycle by viewModel.cycle.collectAsState()
    val updateRejectionAlert by viewModel.updateRejectionAlert.collectAsState()
    val isTimerActive = cycle?.isActive == true

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("diagnostics_screen"),
        color = CyberBlack
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CyberCyan.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = null,
                            tint = CyberCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "ANTI-TAMPER VERIFICATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "Test & Diagnostics Lab",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Execute live verification simulations for each of the Section 6 test cases to ensure the anti-bypass engine is operating correctly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF94A3B8)
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Test Checklist Section
                Text(
                    text = "SECTION 6 TEST BENCH",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyberCyan,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Test 1: YouTube 1-Min Quota Setup
                TestBenchCard(
                    title = "Test 1 & 2: YouTube Quota & Browser URL Test",
                    description = if (isTimerActive) {
                        "LOCKED while timer is active. Attempting to modify quotas during an active commitment will be strictly rejected."
                    } else {
                        "Configures YouTube with a 1-minute test quota so you can verify that both the app and Chrome browser (youtube.com) trigger the lock screen."
                    },
                    buttonText = if (isTimerActive) "Set 1-Min Quota (Locked)" else "Set 1-Min YouTube Quota",
                    testTag = "test_youtube_1min_button",
                    isWarning = isTimerActive,
                    onClick = { viewModel.testSetYouTube1MinQuota() }
                )

                // Test 2: Preview Full-screen Block Screen
                TestBenchCard(
                    title = "Test 3: Preview Non-Dismissible Block Screen",
                    description = "Launches BlockActivity directly to inspect real-time countdown, strict discipline UI, and Home screen redirection.",
                    buttonText = "Trigger Block Screen Now",
                    testTag = "test_block_screen_button",
                    onClick = {
                        BlockActivity.launch(
                            context = context,
                            appName = "YouTube (Verification Preview)",
                            packageName = "com.google.android.youtube",
                            reason = "Simulated verification: 1 minute quota reached."
                        )
                    }
                )

                // Test 3: Preview Accessibility Gate
                TestBenchCard(
                    title = "Test 7: Accessibility Watchdog Gate",
                    description = "Tests the full-screen barrier displayed if the user disables Accessibility during an active commitment cycle.",
                    buttonText = "Trigger Accessibility Gate",
                    testTag = "test_gate_screen_button",
                    onClick = {
                        AccessibilityGateActivity.launch(context)
                    }
                )

                // Test 4: Simulate 24h Quota Reset (Timer 1)
                TestBenchCard(
                    title = "Test: Simulate Daily Quota Reset (Timer 1)",
                    description = if (isTimerActive) {
                        "LOCKED during active timer! Resetting app usage quotas while a commitment is running is strictly rejected."
                    } else {
                        "Only available when no active commitment timer is locked."
                    },
                    buttonText = if (isTimerActive) "Simulate 24h Reset (Rejected)" else "Simulate 24h Reset Now",
                    testTag = "test_daily_reset_button",
                    isWarning = true,
                    onClick = { viewModel.simulateDailyResetDebug() }
                )

                // Test 5: Fast-forward / Finish Program (Locked during active timer)
                TestBenchCard(
                    title = "Test 8 & 9: Complete Full Program (Anti-Tamper Protected)",
                    description = if (isTimerActive) {
                        "LOCKED during active timer! Active timers cannot be force-ended or bypassed early."
                    } else {
                        "Confirms edit window and admin unlock behavior when no commitment timer is active."
                    },
                    buttonText = if (isTimerActive) "Force Finish (Rejected)" else "Simulate Full Program Completion",
                    testTag = "test_complete_cycle_button",
                    isWarning = true,
                    onClick = { viewModel.forceFinishCycleDebug() }
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Tamper Audit Log Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AUDIT & TAMPER EVENT LOGS",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF64748B),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "${tamperLogs.size} Events",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (tamperLogs.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CyberSurface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No tamper events recorded. System integrity pristine.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(tamperLogs) { log ->
                    TamperLogCard(log = log)
                }
            }

            item {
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
}

@Composable
fun TestBenchCard(
    title: String,
    description: String,
    buttonText: String,
    testTag: String,
    isWarning: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .border(1.dp, CyberBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF94A3B8),
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isWarning) AmberWarning else CyberCyan,
                    contentColor = CyberBlack
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun TamperLogCard(log: com.example.data.model.TamperLog) {
    val formatter = SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault())
    val formattedTime = formatter.format(Date(log.timestamp))

    val isAlert = log.eventType.contains("BLOCKED") ||
            log.eventType.contains("TAMPER") ||
            log.eventType.contains("REJECTED") ||
            log.eventType.contains("GATE")

    Card(
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(
                1.dp,
                if (isAlert) CrimsonRed.copy(alpha = 0.3f) else CyberBorder,
                RoundedCornerShape(10.dp)
            )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isAlert) CrimsonRed else EmeraldSuccess)
                    .padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = log.eventType,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isAlert) CrimsonRed else CyberCyan
                    )
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF64748B)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = log.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
                if (log.actionTaken.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Action: ${log.actionTaken}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8),
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                }
            }
        }
    }
}
