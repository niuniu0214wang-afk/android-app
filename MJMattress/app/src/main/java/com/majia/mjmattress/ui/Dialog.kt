package com.majia.mjmattress.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.majia.mjmattress.ui.discover.PairingLoadingSpinner
import kotlinx.coroutines.delay

/**
 * 问题提示 加菊花
 */
@Composable
fun TipDialog(tipString : String,onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(Unit) {
        delay(3000)
        onDismiss()
    }


    Dialog(
        onDismissRequest = { onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = false,    // 配对过程中禁止按返回键取消，保证稳固连接
            dismissOnClickOutside = false, // 禁止点击弹窗外部取消
            usePlatformDefaultWidth = false // 允许我们完全自定义弹窗的宽高比例
        )
    ) {
        // 弹窗本体卡片样式
        Column(
            modifier = Modifier
                .width(280.dp)
                .background(Color(0xFF0E0E10), RoundedCornerShape(28.dp)) // 原图的高级圆角大卡片
                .border(0.5.dp, Color(0xFF1C1C1E), RoundedCornerShape(28.dp))
                .padding(vertical = 32.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // 顶部的经典蓝色科技花瓣式旋转加载动画
            PairingLoadingSpinner()
            Spacer(modifier = Modifier.height(24.dp))

            // tip text
            Text(
                text = tipString,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Normal
            )

        }
    }
}