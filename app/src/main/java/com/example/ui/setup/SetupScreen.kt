package com.example.ui.setup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.guard.DistractionPresets
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TrackedApp
import com.example.ui.InstalledAppInfo
import com.example.ui.LockInViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.CyberBlack
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceVariant
import com.example.ui.theme.EmeraldSuccess

@Composable
fun SetupScreen(
    viewModel: LockInViewModel,
    onCycleStarted: () -> Unit
) {
    val cycle by viewModel.cycle.collectAsState()
    val isCycleActive = cycle?.isActive == true
    val updateRejectionAlert by viewModel.updateRejectionAlert.collectAsState()

    val configuredApps by viewModel.configuredApps.collectAsState()
    val allInstalledApps by viewModel.filteredInstalledApps.collectAsState()
    val searchQuery by viewModel.appSearchQuery.collectAsState()

    // Timer 1: Cycle Reset Window
    var t1Days by remember { mutableStateOf("1") }
    var t1Hours by remember { mutableStateOf("0") }
    var t1Mins by remember { mutableStateOf("0") }

    // Timer 3: Total Program Duration
    var t3Days by remember { mutableStateOf("7") }
    var t3Hours by remember { mutableStateOf("0") }
    var t3Mins by remember { mutableStateOf("0") }

    var showAppPickerModal by remember { mutableStateOf(false) }
    var showCustomPackageDialog by remember { mutableStateOf(false) }
    var customPackageInput by remember { mutableStateOf("") }
    var customAppNameInput by remember { mutableStateOf("") }

    var showConfirmDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("setup_screen"),
        color = CyberBlack
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "3-TIMER COMMITMENT CONTRACT",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = if (isCycleActive) "Commitment Locked" else "Configure 3 Timers",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    if (isCycleActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CrimsonRed.copy(alpha = 0.2f))
                                .border(1.dp, CrimsonRed, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = CrimsonRed,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "READ-ONLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = CrimsonRed
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isCycleActive) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF22080D)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CrimsonRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Commitment Locked",
                                tint = CrimsonRed,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Commitment timer is active! All timer edits, quota changes, and app updates are strictly rejected until your contract finishes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFF1F5F9),
                                lineHeight = 18.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }

                // ==========================================
                // TIMER 3: OVERALL PROGRAM DURATION
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyberBorder, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = CyberCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "TIMER 3: TOTAL PROGRAM VALIDITY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberCyan,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "How long this entire discipline contract runs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (!isCycleActive) {
                            // Presets for Timer 3
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(7 to "7 Days", 14 to "14 Days", 30 to "30 Days", 90 to "90 Days").forEach { (d, label) ->
                                    val isSel = t3Days == d.toString() && t3Hours == "0" && t3Mins == "0"
                                    FilterChip(
                                        selected = isSel,
                                        onClick = {
                                            t3Days = d.toString()
                                            t3Hours = "0"
                                            t3Mins = "0"
                                        },
                                        label = { Text(label, fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CyberCyan.copy(alpha = 0.2f),
                                            selectedLabelColor = CyberCyan,
                                            containerColor = CyberSurfaceVariant,
                                            labelColor = Color(0xFFCBD5E1)
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Custom Input for Timer 3
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CustomDurationInput(
                                    label = "Days",
                                    value = t3Days,
                                    onValueChange = { t3Days = it },
                                    modifier = Modifier.weight(1f)
                                )
                                CustomDurationInput(
                                    label = "Hours",
                                    value = t3Hours,
                                    onValueChange = { t3Hours = it },
                                    modifier = Modifier.weight(1f)
                                )
                                CustomDurationInput(
                                    label = "Minutes",
                                    value = t3Mins,
                                    onValueChange = { t3Mins = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            val totalDays = (cycle?.totalProgramDurationSeconds ?: 0L) / 86400L
                            Text(
                                text = "Contract Active: $totalDays Days Total Duration",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ==========================================
                // TIMER 1: CYCLE RESET INTERVAL
                // ==========================================
                Card(
                    colors = CardDefaults.cardColors(containerColor = CyberSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyberBorder, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Repeat,
                                contentDescription = null,
                                tint = AmberWarning,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "TIMER 1: CYCLE RESET WINDOW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberWarning,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Quota resets to 0 every cycle (e.g. 24h for fresh daily quota)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (!isCycleActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Triple("1", "0", "0") to "24 Hours (Daily)",
                                    Triple("0", "12", "0") to "12 Hours",
                                    Triple("2", "0", "0") to "48 Hours"
                                ).forEach { (time, label) ->
                                    val isSel = t1Days == time.first && t1Hours == time.second && t1Mins == time.third
                                    FilterChip(
                                        selected = isSel,
                                        onClick = {
                                            t1Days = time.first
                                            t1Hours = time.second
                                            t1Mins = time.third
                                        },
                                        label = { Text(label, fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberWarning.copy(alpha = 0.2f),
                                            selectedLabelColor = AmberWarning,
                                            containerColor = CyberSurfaceVariant,
                                            labelColor = Color(0xFFCBD5E1)
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Custom Input for Timer 1
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CustomDurationInput(
                                    label = "Days",
                                    value = t1Days,
                                    onValueChange = { t1Days = it },
                                    modifier = Modifier.weight(1f)
                                )
                                CustomDurationInput(
                                    label = "Hours",
                                    value = t1Hours,
                                    onValueChange = { t1Hours = it },
                                    modifier = Modifier.weight(1f)
                                )
                                CustomDurationInput(
                                    label = "Minutes",
                                    value = t1Mins,
                                    onValueChange = { t1Mins = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            val resetHrs = (cycle?.cycleResetIntervalSeconds ?: 86400L) / 3600L
                            Text(
                                text = "Quota Resets Every: $resetHrs Hours",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ==========================================
                // 1-CLICK CHROME WEB ENTERTAINMENT GUARD
                // ==========================================
                val isWebGuardActive = configuredApps.any { it.packageName == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT }
                val webGuardApp = configuredApps.find { it.packageName == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isWebGuardActive) Color(0xFF141E28) else CyberSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isWebGuardActive) CyberCyan else CyberBorder,
                            RoundedCornerShape(14.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isWebGuardActive) CyberCyan.copy(alpha = 0.2f) else CyberSurfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = null,
                                        tint = if (isWebGuardActive) CyberCyan else Color(0xFF94A3B8),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "CHROME ENTERTAINMENT GUARD",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isWebGuardActive) CyberCyan else Color(0xFF94A3B8),
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (isWebGuardActive) EmeraldSuccess.copy(alpha = 0.2f) else Color.Transparent)
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (isWebGuardActive) "ON" else "OFF",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isWebGuardActive) EmeraldSuccess else Color(0xFF64748B)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Web Games & Movies (Chrome)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            if (!isCycleActive) {
                                Switch(
                                    checked = isWebGuardActive,
                                    onCheckedChange = { enabled ->
                                        viewModel.toggleWebEntertainmentGuard(enabled, defaultQuotaMinutes = 0)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = CyberBlack,
                                        checkedTrackColor = CyberCyan,
                                        uncheckedThumbColor = Color(0xFF64748B),
                                        uncheckedTrackColor = CyberSurfaceVariant
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "1-Click control for online games (Poki, CrazyGames, etc.) and streaming movies (Hotstar, JioCinema, Netflix, anime, reels). Study links (Wikipedia, Khan Academy, GeeksforGeeks, Google Docs) remain 100% accessible.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                            lineHeight = 17.sp
                        )

                        if (isWebGuardActive) {
                            Spacer(modifier = Modifier.height(12.dp))
                            val currentQuota = webGuardApp?.quotaMinutes ?: 0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (currentQuota == 0) "Strict Block (0m allowed)" else "Allowed Quota: ${currentQuota}m",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentQuota == 0) CrimsonRed else CyberCyan
                                )

                                if (!isCycleActive) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(0 to "Block (0m)", 15 to "15m", 30 to "30m", 60 to "1h").forEach { (m, label) ->
                                            val isSelected = currentQuota == m
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (isSelected) CyberCyan.copy(alpha = 0.25f)
                                                        else CyberSurfaceVariant
                                                    )
                                                    .clickable {
                                                        viewModel.updateConfiguredAppQuota(
                                                            DistractionPresets.PACKAGE_WEB_ENTERTAINMENT,
                                                            m
                                                        )
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelected) CyberCyan else Color(0xFF94A3B8),
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // ==========================================
                // TIMER 2: PER-APP QUOTAS & APP SELECTOR
                // ==========================================
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TIMER 2: PER-APP TIME QUOTAS",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Selected Apps (${configuredApps.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    if (!isCycleActive) {
                        Button(
                            onClick = { showAppPickerModal = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyberCyan,
                                contentColor = CyberBlack
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("open_all_apps_picker")
                        ) {
                            Icon(imageVector = Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick from Phone", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // List of selected tracked apps with custom hours/minutes quota inputs
            if (configuredApps.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CyberSurface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No Apps Selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap 'Pick from Phone' to select any installed apps to discipline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            } else {
                items(configuredApps) { app ->
                    ConfiguredAppQuotaCard(
                        app = app,
                        isEditable = !isCycleActive,
                        onQuotaChanged = { totalMinutes ->
                            viewModel.updateConfiguredAppQuota(app.packageName, totalMinutes)
                        },
                        onRemove = {
                            viewModel.removeConfiguredApp(app.packageName)
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))

                if (!isCycleActive) {
                    val timer1Secs = calculateSeconds(t1Days, t1Hours, t1Mins).coerceAtLeast(60L)
                    val timer3Secs = calculateSeconds(t3Days, t3Hours, t3Mins).coerceAtLeast(timer1Secs)

                    Button(
                        onClick = { showConfirmDialog = true },
                        enabled = configuredApps.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyberCyan,
                            contentColor = CyberBlack,
                            disabledContainerColor = CyberSurfaceVariant,
                            disabledContentColor = Color(0xFF64748B)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("lock_it_in_button")
                    ) {
                        Icon(imageVector = Icons.Default.Lock, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "LOCK IT IN (${timer3Secs / 86400} DAYS PROGRAM)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }

    // ==========================================
    // ALL APPS SEARCH & SELECT MODAL
    // ==========================================
    if (showAppPickerModal) {
        AlertDialog(
            onDismissRequest = { showAppPickerModal = false },
            title = {
                Column {
                    Text(
                        text = "All Apps on Your Phone",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.appSearchQuery.value = it },
                        placeholder = { Text("Search by name or package...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = CyberCyan
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.appSearchQuery.value = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear",
                                        tint = Color(0xFF94A3B8)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CyberBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            text = {
                Box(modifier = Modifier.height(380.dp)) {
                    if (allInstalledApps.isEmpty()) {
                        Text(
                            text = "Loading apps or no matching apps found...",
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(allInstalledApps) { appInfo ->
                                val isSelected = configuredApps.any { it.packageName == appInfo.packageName }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isSelected) {
                                                viewModel.removeConfiguredApp(appInfo.packageName)
                                            } else {
                                                viewModel.addOrUpdateConfiguredApp(
                                                    packageName = appInfo.packageName,
                                                    appName = appInfo.appName,
                                                    quotaHours = 0,
                                                    quotaMinutesPart = 30
                                                )
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isSelected) CyberCyan.copy(alpha = 0.2f)
                                                else CyberSurfaceVariant
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = CyberCyan,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Text(
                                                text = appInfo.appName.take(1).uppercase(),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = appInfo.appName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) CyberCyan else Color.White
                                        )
                                        Text(
                                            text = appInfo.packageName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF64748B),
                                            fontSize = 11.sp
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isSelected) CyberCyan else CyberSurfaceVariant
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (isSelected) "ADDED" else "+ ADD",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) CyberBlack else Color(0xFFCBD5E1)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showAppPickerModal = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberCyan,
                        contentColor = CyberBlack
                    )
                ) {
                    Text("Done Selecting (${configuredApps.size})", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = CyberSurface,
            shape = RoundedCornerShape(16.dp)
        )
    }

    // ==========================================
    // CONFIRMATION CONTRACT DIALOG
    // ==========================================
    if (showConfirmDialog) {
        val timer1Secs = calculateSeconds(t1Days, t1Hours, t1Mins).coerceAtLeast(60L)
        val timer3Secs = calculateSeconds(t3Days, t3Hours, t3Mins).coerceAtLeast(timer1Secs)
        val resetHrs = timer1Secs / 3600
        val resetMins = (timer1Secs % 3600) / 60
        val totalDays = timer3Secs / 86400
        val totalHrs = (timer3Secs % 86400) / 3600

        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = CrimsonRed,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "CONFIRM 3-TIMER CONTRACT",
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            },
            text = {
                Column {
                    Text(
                        text = "1. Program Duration (Timer 3): $totalDays Days, $totalHrs Hours.\n" +
                                "2. Reset Interval (Timer 1): Every $resetHrs Hours, $resetMins Mins all quotas reset to 0.\n" +
                                "3. Apps & Quotas (Timer 2): ${configuredApps.size} apps tracked.\n\n" +
                                "During these $totalDays days, ALL LIMITS ARE PERMANENTLY FROZEN. You cannot edit limits, pause, or uninstall until the program ends.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 20.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        viewModel.startCycleWithThreeTimers(
                            timer1ResetSeconds = timer1Secs,
                            timer3ProgramSeconds = timer3Secs
                        )
                        onCycleStarted()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonRed,
                        contentColor = Color.White
                    )
                ) {
                    Text("I COMMIT - LOCK IT IN", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showConfirmDialog = false },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF94A3B8))
                ) {
                    Text("Cancel")
                }
            },
            containerColor = CyberSurface,
            shape = RoundedCornerShape(16.dp)
        )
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
fun CustomDurationInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            val filtered = input.filter { it.isDigit() }
            onValueChange(filtered.ifBlank { "0" })
        },
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CyberCyan,
            unfocusedBorderColor = CyberBorder
        )
    )
}

@Composable
fun ConfiguredAppQuotaCard(
    app: TrackedApp,
    isEditable: Boolean,
    onQuotaChanged: (Int) -> Unit,
    onRemove: () -> Unit
) {
    var hoursInput by remember(app.quotaMinutes) { mutableStateOf(app.quotaHours.toString()) }
    var minsInput by remember(app.quotaMinutes) { mutableStateOf(app.quotaRemainingMinutesPart.toString()) }

    val isWebGuard = app.packageName == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT
    val minAllowed = if (isWebGuard) 0 else 1

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isWebGuard) Color(0xFF131D27) else CyberSurface
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .border(
                1.dp,
                if (isWebGuard) CyberCyan.copy(alpha = 0.5f) else CyberBorder,
                RoundedCornerShape(12.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                        text = if (isWebGuard) "Web Games & OTT Movies Filter (Study links safe)" else app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B),
                        fontSize = 11.sp
                    )
                }

                if (isEditable) {
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Quota: ${app.formattedQuota} / cycle window",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (app.quotaMinutes == 0 && isWebGuard) CrimsonRed else CyberCyan
            )

            if (isEditable) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hoursInput,
                        onValueChange = {
                            val h = it.filter { ch -> ch.isDigit() }
                            hoursInput = h.ifBlank { "0" }
                            val totalM = ((hoursInput.toIntOrNull() ?: 0) * 60) + (minsInput.toIntOrNull() ?: 0)
                            onQuotaChanged(totalM.coerceAtLeast(minAllowed))
                        },
                        label = { Text("Hours") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CyberBorder
                        )
                    )

                    OutlinedTextField(
                        value = minsInput,
                        onValueChange = {
                            val m = it.filter { ch -> ch.isDigit() }
                            minsInput = m.ifBlank { "0" }
                            val totalM = ((hoursInput.toIntOrNull() ?: 0) * 60) + (minsInput.toIntOrNull() ?: 0)
                            onQuotaChanged(totalM.coerceAtLeast(minAllowed))
                        },
                        label = { Text("Minutes") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CyberBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick chips
                val chipOptions = if (isWebGuard) {
                    listOf(0 to "Block (0m)", 15 to "15m", 30 to "30m", 60 to "1h", 90 to "1.5h")
                } else {
                    listOf(15 to "15m", 30 to "30m", 45 to "45m", 60 to "1h", 90 to "1.5h")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chipOptions.forEach { (mins, chipLabel) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (app.quotaMinutes == mins) CyberCyan.copy(alpha = 0.25f)
                                    else CyberSurfaceVariant
                                )
                                .clickable {
                                    hoursInput = (mins / 60).toString()
                                    minsInput = (mins % 60).toString()
                                    onQuotaChanged(mins)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (app.quotaMinutes == mins) CyberCyan else Color(0xFF94A3B8),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun calculateSeconds(daysStr: String, hoursStr: String, minsStr: String): Long {
    val d = daysStr.toLongOrNull() ?: 0L
    val h = hoursStr.toLongOrNull() ?: 0L
    val m = minsStr.toLongOrNull() ?: 0L
    return (d * 86400L) + (h * 3600L) + (m * 60L)
}
