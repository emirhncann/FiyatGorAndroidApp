package com.fiyatgor.mobile.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fiyatgor.mobile.data.LicenseLockManager
import com.fiyatgor.mobile.data.LicenseValidator
import com.fiyatgor.mobile.data.models.LicenseResult
import com.fiyatgor.mobile.ui.components.SettingsPasswordDialog
import com.fiyatgor.mobile.ui.screens.HomeScreen
import com.fiyatgor.mobile.ui.screens.LockScreen
import com.fiyatgor.mobile.ui.screens.SettingsScreen
import com.fiyatgor.mobile.ui.screens.VersionInfoScreen

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val VERSION_INFO = "version_info"
}

@Composable
fun AppNavigation(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val forceLock by LicenseLockManager.forceLock.collectAsState()

    var isStartupLoading by remember { mutableStateOf(true) }
    var showLock by remember { mutableStateOf(false) }
    var lockMessage by remember { mutableStateOf("") }
    var showSettingsPasswordDialog by remember { mutableStateOf(false) }

    fun requestSettingsAccess() {
        showSettingsPasswordDialog = true
    }

    LaunchedEffect(Unit) {
        LicenseLockManager.refreshFromPrefs(context)
        val result = LicenseValidator.checkOnStartup(context)
        when (result) {
            is LicenseResult.Valid, is LicenseResult.GraceValid -> {
                showLock = false
            }
            else -> {
                showLock = true
                lockMessage = LicenseValidator.messageFor(result)
            }
        }
        isStartupLoading = false
    }

    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    LaunchedEffect(forceLock, currentRoute) {
        if (forceLock && !isStartupLoading) {
            showLock = true
            lockMessage = LicenseLockManager.currentMessage(context)
            if (currentRoute != Routes.SETTINGS) {
                navController.popBackStack(Routes.HOME, inclusive = false)
            }
        }
    }

    if (isStartupLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = Routes.HOME) {
            composable(Routes.HOME) {
                HomeScreen(onNavigateToSettings = ::requestSettingsAccess)
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onNavigateToVersionInfo = { navController.navigate(Routes.VERSION_INFO) },
                )
            }
            composable(Routes.VERSION_INFO) {
                VersionInfoScreen(onBack = { navController.popBackStack() })
            }
        }

        if ((showLock || forceLock) && currentRoute != Routes.SETTINGS) {
            LockScreen(
                message = lockMessage,
                onNavigateToSettings = ::requestSettingsAccess,
                onUnlocked = {
                    showLock = false
                    LicenseLockManager.clearLock(context)
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        if (showSettingsPasswordDialog) {
            SettingsPasswordDialog(
                onDismiss = { showSettingsPasswordDialog = false },
                onSuccess = {
                    showSettingsPasswordDialog = false
                    navController.navigate(Routes.SETTINGS)
                },
            )
        }
    }
}
