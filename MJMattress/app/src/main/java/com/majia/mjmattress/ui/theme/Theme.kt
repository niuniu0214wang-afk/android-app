package com.majia.mjmattress.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// 🌟 核心：强制定义纯黑科技风的 ColorScheme，拒绝任何浅色底
private val ForcedDarkColorScheme = darkColorScheme(
    primary = Color(0xFF00B2FF),       // 你的科技蓝/青色
    background = Color.Black,          // 强制全黑
    surface = Color(0xFF0E0E10),       // 卡片暗灰黑
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun MJMattressTheme(
    // 🌟 核心修复点 1：去掉跟随系统的 isSystemInDarkTheme()，强行传 true 或者不使用它
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    // 🌟 核心修复点 2：将 dynamicColor 彻底干掉，防止高版本手机自动提取壁纸浅色
    val colorScheme = ForcedDarkColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // 🌟 核心修复点 3：确保状态栏和底部导航栏在所有手机上也是纯黑底，且文字为高亮白
            window.statusBarColor = Color.Black.toArgb()
            window.navigationBarColor = Color.Black.toArgb()

            val windowInsetsController = WindowCompat.getInsetsController(window, view)
            // isAppearanceLightStatusBars = false 代表状态栏字是白色的（适用于黑底）
            windowInsetsController.isAppearanceLightStatusBars = false
            windowInsetsController.isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography, // 保持你原有的 Typography
        content = content
    )
}