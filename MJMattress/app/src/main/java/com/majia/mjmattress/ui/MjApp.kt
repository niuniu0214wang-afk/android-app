package com.majia.mjmattress.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.BuildConfig
import com.majia.mjmattress.R
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.session.DeviceSession
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.majia.mjmattress.ui.splash.SplashRoute
import com.majia.mjmattress.ui.screen.AlarmScreen
import com.majia.mjmattress.ui.screen.AutoModeSettingsScreen
import com.majia.mjmattress.ui.discover.BleDiscoverRoute
import com.majia.mjmattress.ui.device.DeviceManagerScreen
import com.majia.mjmattress.ui.login.RegisterScreen
import com.majia.mjmattress.ui.login.ResetPasswordScreen
import com.majia.mjmattress.ui.device.DeviceControlRoute
import com.majia.mjmattress.ui.home.HomeRoute
import com.majia.mjmattress.ui.home.HomeViewModel
import com.majia.mjmattress.ui.login.LoginRoute
import com.majia.mjmattress.ui.screen.AboutUsScreen
import com.majia.mjmattress.ui.screen.AgreementScreen
import com.majia.mjmattress.ui.screen.ConnectionHelpScreen
import com.majia.mjmattress.ui.screen.EditProfileScreen
import com.majia.mjmattress.ui.screen.HelpSupportScreen
import com.majia.mjmattress.ui.screen.LanguageScreen
import com.majia.mjmattress.ui.screen.DeviceOtaScreen
import com.majia.mjmattress.ui.screen.ProfileScreen
import android.net.Uri
import com.majia.mjmattress.ui.screen.hasPendingInstall
import com.majia.mjmattress.ui.settings.DeviceSettingsRoute
import com.majia.mjmattress.ui.settings.WifiReprovisionRoute

@Composable
fun MjApp() {
    val nav = rememberNavController()
    val context = LocalContext.current
    val unauthorized by UserManager.unauthorized.collectAsState()
    LaunchedEffect(unauthorized) {
        if (!unauthorized) return@LaunchedEffect
        DeviceSession.disConnectAll()
        Toast.makeText(context, context.getString(R.string.login_expired), Toast.LENGTH_SHORT).show()
        val route = nav.currentDestination?.route
        if (route == AppRoute.Splash || route == AppRoute.Login ||
            route == AppRoute.Register || route == AppRoute.ResetPassword
        ) {
            return@LaunchedEffect
        }
        nav.navigate(AppRoute.Login) {
            popUpTo(nav.graph.id) { inclusive = true }
        }
    }
    // 允许安装会把进程杀掉再拉起。这时不要再播启动页（中间是大白图），直接回主页续装。
    val startDestination = remember {
        if (hasPendingInstall(context, BuildConfig.VERSION_CODE)) AppRoute.Home else AppRoute.Splash
    }
    NavHost(navController = nav, startDestination = startDestination) {
        composable(AppRoute.Splash) {
            SplashRoute(
                onLogin = {
                    nav.navigate(AppRoute.Login) { popUpTo(AppRoute.Splash) { inclusive = true } }
                },
                onHome = {
                    nav.navigate(AppRoute.Home) { popUpTo(AppRoute.Splash) { inclusive = true } }
                },
            )
        }
        composable(AppRoute.Login) {
            LoginRoute(
                onLoggedIn = {
                    nav.navigate(AppRoute.Home) { popUpTo(AppRoute.Login) { inclusive = true } }
                },
                onRegister = { nav.navigate(AppRoute.Register) },
                onResetPassword = { nav.navigate(AppRoute.ResetPassword) },
            )
        }
        composable(AppRoute.Register) {
            Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Black) { padding ->
                Box(modifier = Modifier.padding(padding)) {
                    RegisterScreen(
                        onTermsClick = { nav.navigate(AppRoute.agreement(AGREEMENT_TERMS)) },
                        onPrivacyClick = { nav.navigate(AppRoute.agreement(AGREEMENT_PRIVACY)) },
                        onBackClick = { nav.popBackStack() },
                    )
                }
            }
        }
        composable(AppRoute.ResetPassword) {
            Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Black) { padding ->
                Box(modifier = Modifier.padding(padding)) {
                    ResetPasswordScreen(onBackClick = { nav.popBackStack() })
                }
            }
        }
        composable(AppRoute.Home) {
            HomeRoute(
                onLoggedOut = {
                    nav.navigate(AppRoute.Login) { popUpTo(AppRoute.Home) { inclusive = true } }
                },
                onOpenControl = {
                    nav.navigate(AppRoute.Control) { launchSingleTop = true }
                },
                onAddDevice = { nav.navigate(AppRoute.Devices) },
            )
        }
        composable(AppRoute.Control) {
            val homeEntry = remember(it) { nav.getBackStackEntry(AppRoute.Home) }
            DeviceControlRoute(
                homeEntry = homeEntry,
                onBack = { nav.popBackStack(AppRoute.Control, inclusive = true) },
                onSettings = { side -> nav.navigate(AppRoute.settings(side)) },
                onConnectionHelp = {
                    nav.navigate(AppRoute.ConnectionHelp) { launchSingleTop = true }
                },
                profileContent = { onLogout ->
                    ProfileScreen(
                        onLoginOutAPP = onLogout,
                        onAutoModelSettingClick = { nav.navigate(AppRoute.autoMode(1)) },
                        onEditProfileClick = { nav.navigate(AppRoute.EditProfile) },
                        onHelpSupportClick = { nav.navigate(AppRoute.Help) },
                        onAboutUsClick = { nav.navigate(AppRoute.About) },
                        onLanguageClick = { nav.navigate(AppRoute.Language) },
                    )
                },
                onLoggedOut = {
                    nav.navigate(AppRoute.Login) { popUpTo(AppRoute.Home) { inclusive = true } }
                },
            )
        }
        composable(AppRoute.ConnectionHelp) {
            val homeEntry = remember(it) { nav.getBackStackEntry(AppRoute.Home) }
            val homeViewModel: HomeViewModel = hiltViewModel(homeEntry)
            LaunchedEffect(homeViewModel.sessionEnded) {
                if (!homeViewModel.sessionEnded) return@LaunchedEffect
                nav.navigate(AppRoute.Login) { popUpTo(AppRoute.Home) { inclusive = true } }
            }
            ConnectionHelpScreen(
                onBack = { nav.popBackStack() },
                onReconnect = {
                    if (homeViewModel.sessionEnded) return@ConnectionHelpScreen
                    homeViewModel.reconnectCurrentBle()
                    nav.popBackStack()
                },
            )
        }
        composable(AppRoute.EditProfile) {
            EditProfileScreen(
                onBackClick = { nav.popBackStack() },
                onConfirmClick = { nav.popBackStack() },
            )
        }
        composable(AppRoute.Help) {
            HelpSupportScreen(onBackClick = { nav.popBackStack() })
        }
        composable(AppRoute.Language) {
            LanguageScreen(onBackClick = { nav.popBackStack() })
        }
        composable(AppRoute.About) {
            AboutUsScreen(
                onBackClick = { nav.popBackStack() },
                onPrivacyClick = { nav.navigate(AppRoute.agreement(AGREEMENT_PRIVACY)) },
                onTermsClick = { nav.navigate(AppRoute.agreement(AGREEMENT_TERMS)) },
            )
        }
        composable(
            AppRoute.Agreement,
            arguments = listOf(navArgument("type") { type = NavType.IntType }),
        ) { entry ->
            AgreementScreen(
                type = entry.arguments?.getInt("type") ?: AGREEMENT_PRIVACY,
                onBackClick = { nav.popBackStack() },
            )
        }
        composable(AppRoute.Devices) {
            Scaffold { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    DeviceManagerScreen(
                        onDeviceCardClick = { type ->
                            nav.navigate(AppRoute.discover(type)) {
                                popUpTo(AppRoute.Devices) { inclusive = true }
                            }
                        },
                        onBackClick = { nav.popBackStack() },
                        isShowBackClick = true,
                    )
                }
            }
        }
        composable(
            AppRoute.Settings,
            arguments = listOf(navArgument("side") { type = NavType.IntType }),
        ) { entry ->
            DeviceSettingsRoute(
                side = entry.arguments?.getInt("side") ?: 1,
                onBack = { nav.popBackStack() },
                onAlarm = { side -> nav.navigate(AppRoute.alarm(side)) },
                onOta = { json -> nav.navigate("${AppRoute.Ota}?package=${Uri.encode(json)}") },
                onWifiProvision = { nav.navigate(AppRoute.WifiReprovision) },
            )
        }
        composable(AppRoute.WifiReprovision) {
            WifiReprovisionRoute(
                onBack = { nav.popBackStack() },
                onFinished = { nav.popBackStack() },
            )
        }
        composable(
            "${AppRoute.Ota}?package={package}",
            arguments = listOf(navArgument("package") { type = NavType.StringType; defaultValue = "" }),
        ) { entry ->
            DeviceOtaScreen(
                packageJson = entry.arguments?.getString("package").orEmpty(),
                onBack = { nav.popBackStack() },
            )
        }
        composable(AppRoute.Alarm, arguments = listOf(navArgument("side") { type = NavType.IntType })) { entry ->
            Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Black) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    AlarmScreen(bedSide = entry.arguments?.getInt("side") ?: 1, onBackClick = { nav.popBackStack() })
                }
            }
        }
        composable(AppRoute.AutoMode, arguments = listOf(navArgument("side") { type = NavType.IntType })) { entry ->
            Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Black) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    AutoModeSettingsScreen(bedSide = entry.arguments?.getInt("side") ?: 1, onBackClick = { nav.popBackStack() })
                }
            }
        }
        composable(
            AppRoute.Discover,
            arguments = listOf(navArgument("type") { type = NavType.StringType }),
        ) { entry ->
            BleDiscoverRoute(
                deviceType = entry.arguments?.getString("type").orEmpty(),
                onFinished = { nav.popBackStack() },
            )
        }
    }
}
