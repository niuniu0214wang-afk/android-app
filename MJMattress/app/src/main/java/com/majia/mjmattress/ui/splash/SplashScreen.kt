package com.majia.mjmattress.ui.splash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.majia.mjmattress.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SmartRestSplashScreen() {
    // 1. 最外层全屏容器，设置纯黑背景
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black), // 纯黑背景
        contentAlignment = Alignment.Center
    ) {
        // 2. 居中排列内容的 Column
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // --- 图标部分 ---
            Image(
                painter = painterResource(id = R.drawable.splash_img),
                contentDescription = "Sleep System Icon",
                modifier = Modifier.size(240.dp),
            )

            // --- 文字部分 ---
            Spacer(modifier = Modifier.height(12.dp))

            // 5. 品牌大字
            Text(
                text = "SMARTREST",
                color = Color.White, // 文字颜色为白色
                fontSize = 36.sp, // 字体大小
                fontWeight = FontWeight.Bold, // 加粗
                letterSpacing = 2.sp // 字母间距（模仿原图的稀疏感）
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 6. 副标题小字
            Text(
                text = "ADAPTIVE SLEEP SYSTEM",
                color = Color(0xFF666666), // 深灰色，比白色淡，模仿原图
                fontSize = 12.sp, // 较小的字体
                fontWeight = FontWeight.Normal // 正常粗细
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun SplashScreenPreview() {
    SmartRestSplashScreen()
}
