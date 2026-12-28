package com.francis.fuelalert

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.francis.fuelalert.data.ThemeMode
import com.francis.fuelalert.monitor.FuelNotificationManager
import com.francis.fuelalert.ui.FuelViewModel
import com.francis.fuelalert.ui.screens.FuelHomeScreen
import com.francis.fuelalert.ui.theme.YouxiFuelTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val vm: FuelViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val resolvedDark = when (state.settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(resolvedDark) {
                val style = if (resolvedDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            var hasPermission by remember {
                mutableStateOf(FuelNotificationManager.hasNotificationPermission(this))
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasPermission = granted
            }

            YouxiFuelTheme(themeMode = state.settings.themeMode) {
                FuelHomeScreen(
                    state = state,
                    hasNotificationPermission = hasPermission,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            hasPermission = true
                        }
                    },
                    onRefresh = { vm.refresh(userInitiated = true) },
                    onSelectGrade = { vm.selectGrade(it) },
                    onSelectProvince = { vm.selectProvince(it) },
                    onUpdateSettings = { vm.updateSettings(it) },
                    onSendTestAlert = { vm.sendTestNotification() },
                    onConsumeToast = { vm.consumeToast() }
                )
            }
        }
    }
}
