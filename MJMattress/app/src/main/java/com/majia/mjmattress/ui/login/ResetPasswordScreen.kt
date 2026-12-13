package com.majia.mjmattress.ui.login

import android.widget.Toast
import com.majia.mjmattress.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.ui.MjTextField
import com.majia.mjmattress.ui.decimalDigits
import com.majia.mjmattress.ui.theme.MJMattressTheme
import com.majia.mjmattress.ui.login.ResetPasswordViewModel

@Composable
fun ResetPasswordScreen(
    viewModel: ResetPasswordViewModel = hiltViewModel(),
    onBackClick: () -> Unit = {}, ) {
    // 状态管理
    var phoneNumber by remember { mutableStateOf("") }
    var verifyCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    val sendCodeLabel = stringResource(R.string.send_code)
    val countdownLabel = stringResource(R.string.seconds_short, viewModel.getCodeTime)
    var getMessageBtnString by remember { mutableStateOf(sendCodeLabel) }

    val context = LocalContext.current
    // 🌟 核心监听：挂载生命周期，当且仅当 ViewModel 往管道塞入新事件时触发
    LaunchedEffect(viewModel.showTipToastString) {
        if(viewModel.showTipToastString.isNotEmpty()){
            Toast.makeText(context, viewModel.showTipToastString, Toast.LENGTH_SHORT).show()
            viewModel.clearTipMessage()
        }
    }

    LaunchedEffect(viewModel.getCodeTime, sendCodeLabel, countdownLabel) {
        getMessageBtnString = if (viewModel.getCodeTime == 0) sendCodeLabel else countdownLabel
    }
    LaunchedEffect(viewModel.resetPwdSuccess) {
        if (viewModel.resetPwdSuccess){
            onBackClick()
        }

    }

    // 颜色常量 (同步你之前的 UI 规范)
    val bgColor = Color.Black
    val inputBg = Color(0xFF1C1C1E)
    val secondaryText = Color(0xFF8E8E93)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .imePadding()
            .padding(horizontal = 24.dp)
    ) {
        LoginBackRow(
            text = stringResource(R.string.back_to_login),
            onClick = onBackClick,
        )
        ImeScrollColumn(
            modifier = Modifier.weight(1f),
            centerVertically = false,
            horizontalAlignment = Alignment.Start,
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // 3. 标题部分
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info, // 或者是自定义的感叹号图标
                    contentDescription = "Info",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = stringResource(R.string.reset_password),
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.verify_to_reset_password),
                        color = secondaryText,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            // 4. 输入表单
            // 手机号输入框
            MjTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = decimalDigits(it, 11) },
                placeholder = stringResource(R.string.phone),
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.login_pw_phone),
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier.size(22.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 验证码输入框 (带发送按钮)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MjTextField(
                    value = verifyCode,
                    onValueChange = { verifyCode = decimalDigits(it, 6) },
                    placeholder = stringResource(R.string.verify_code),
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.register_virfe_code),
                            contentDescription = null,
                            tint = Color(0xFF8E8E93),
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )

                Spacer(modifier = Modifier.width(12.dp))

                // 发送验证码按钮
                Box(
                    modifier = Modifier
                        .height(56.dp)
                        .width(120.dp)
                        .background(inputBg, RoundedCornerShape(16.dp))
                        .clickable ( viewModel.getCodeTime ==0){ viewModel.performGetMessageCode(phoneNumber) }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = getMessageBtnString,
                        color = secondaryText,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            MjTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                placeholder = stringResource(R.string.new_password),
                password = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.login_pw_icon),
                        contentDescription = null,
                        tint = Color(0xFF8E8E93),
                        modifier = Modifier.size(22.dp)
                    )
                },
            )

            Spacer(modifier = Modifier.height(48.dp))

            // 5. 确认重置按钮
            Button(
                onClick = { viewModel.performRestPwd(phoneNumber,newPassword,verifyCode)},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.confirm_reset),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ResetPasswordPreview() {
    MJMattressTheme {
        ResetPasswordScreen()
    }
}
