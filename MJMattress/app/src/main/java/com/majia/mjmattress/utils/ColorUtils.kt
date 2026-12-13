package com.majia.mjmattress.utils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

object ColorUtils{

    fun colorForValueShortcut(v: Int): Color {
        val progress = (v / 100.0f).coerceIn(0.0f, 1.0f)

        val startColor = Color(0xFF22C55E).toArgb()
        val midColor = Color(0xFFFACC15).toArgb()
        val endColor = Color(0xFFEF4444).toArgb()

        val blendedArgb = if (progress <= 0.5f) {
            // 绿色 到 黄色 区间插值
            androidx.core.graphics.ColorUtils.blendARGB(startColor, midColor, progress / 0.5f)
        } else {
            // 黄色 到 红色 区间插值
            androidx.core.graphics.ColorUtils.blendARGB(midColor, endColor, (progress - 0.5f) / 0.5f)
        }

        return Color(blendedArgb)
    }
}