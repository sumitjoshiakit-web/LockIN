package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.service.LockInEnforcementService
import com.example.ui.LockInViewModel
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.diagnostics.DiagnosticsScreen
import com.example.ui.onboarding.OnboardingWizardScreen
import com.example.ui.onboarding.PermissionsHelper
import com.example.ui.setup.SetupScreen
import com.example.ui.theme.CyberBlack
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.MyApplicationTheme

enum class LockInTab(val title: String) {
    DASHBOARD("Dashboard"),
    SETUP("Setup"),
    DIAGNOSTICS("Diagnostics"),
    SECURITY("Security")
}

class MainActivity : ComponentActivity() {

    private val viewModel: LockInViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Start enforcement service
        LockInEnforcementService.start(this)

        setContent {
            MyApplicationTheme {
                LockInApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        LockInEnforcementService.start(this)
    }
}

@Composable
fun LockInApp(viewModel: LockInViewModel) {
    val context = LocalContext.current
    var hasCompletedOnboarding by remember {
        mutableStateOf(PermissionsHelper.areAllGranted(context))
    }
    var currentTab by remember { mutableStateOf(LockInTab.DASHBOARD) }

    BackHandler(enabled = currentTab != LockInTab.DASHBOARD) {
        currentTab = LockInTab.DASHBOARD
    }

    if (!hasCompletedOnboarding) {
        OnboardingWizardScreen(
            onAllGrantedProceed = {
                hasCompletedOnboarding = true
                currentTab = LockInTab.DASHBOARD
            }
        )
    } else {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("main_app_scaffold"),
            bottomBar = {
                NavigationBar(
                    containerColor = CyberSurface,
                    contentColor = Color.White,
                    tonalElevation = 8.dp
                ) {
                    val items = listOf(
                        Triple(LockInTab.DASHBOARD, "Dashboard", Icons.Default.Dashboard),
                        Triple(LockInTab.SETUP, "Commit", Icons.Default.Lock),
                        Triple(LockInTab.DIAGNOSTICS, "Lab", Icons.Default.BugReport),
                        Triple(LockInTab.SECURITY, "Security", Icons.Default.Security)
                    )

                    items.forEach { (tab, label, icon) ->
                        val isSelected = currentTab == tab
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label
                                )
                            },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CyberBlack,
                                selectedTextColor = CyberCyan,
                                indicatorColor = CyberCyan,
                                unselectedIconColor = Color(0xFF94A3B8),
                                unselectedTextColor = Color(0xFF94A3B8)
                            ),
                            modifier = Modifier.testTag("nav_item_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CyberBlack)
                    .padding(innerPadding)
            ) {
                Crossfade(targetState = currentTab, label = "tabTransition") { tab ->
                    when (tab) {
                        LockInTab.DASHBOARD -> DashboardScreen(
                            viewModel = viewModel,
                            onNavigateToSetup = { currentTab = LockInTab.SETUP }
                        )
                        LockInTab.SETUP -> SetupScreen(
                            viewModel = viewModel,
                            onCycleStarted = { currentTab = LockInTab.DASHBOARD }
                        )
                        LockInTab.DIAGNOSTICS -> DiagnosticsScreen(
                            viewModel = viewModel
                        )
                        LockInTab.SECURITY -> OnboardingWizardScreen(
                            onAllGrantedProceed = { currentTab = LockInTab.DASHBOARD }
                        )
                    }
                }
            }
        }
    }
}
