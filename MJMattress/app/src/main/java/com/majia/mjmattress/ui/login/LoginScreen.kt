package com.majia.mjmattress.ui.login

import com.majia.mjmattress.R
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.majia.mjmattress.ui.MjTextField
import com.majia.mjmattress.ui.decimalDigits
import com.majia.mjmattress.ui.TipDialog
import com.majia.mjmattress.ui.theme.MJMattressTheme
import com.majia.mjmattress.ui.login.LoginViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.app.AppSetting
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.ui.BluetoothPermissionDialog

@Composable
fun LoginScreen(showBluetoothDialog:Boolean ,
                onRegisterClick: () -> Unit = {},loginSuccess: () -> Unit = {},onRestPwdClick: () -> Unit = {},
                onDismissBluetooth: () -> Unit = {},
                viewModel: LoginViewModel = hiltViewModel(),
                ) {

    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var seenAccount by rememberSaveable { mutableStateOf("") }
    var credentialsLoaded by rememberSaveable { mutableStateOf(false) }
    var verifyCode by remember { mutableStateOf("") }
    var showCodeLoginView by remember { mutableStateOf(false)}
    val sendCodeLabel = stringResource(R.string.send_code)
    val countdownLabel = stringResource(R.string.seconds_short, viewModel.getCodeTime)
    var getMessageBtnString by remember { mutableStateOf(sendCodeLabel) }

    // 颜色常量 (同步你之前的 UI 规范)
    val bgColor = Color.Black
    val inputBg = Color(0xFF1C1C1E)
    val secondaryText = Color(0xFF8E8E93)

    val context = LocalContext.current
    val loginPrefs = context.getSharedPreferences(AppSetting.AppPrefsName, Context.MODE_PRIVATE)
    val seeded = seedLoginForm(
        account = phoneNumber,
        seenAccount = seenAccount,
        initialized = credentialsLoaded,
        savedAccount = loginPrefs.getString(AppSetting.loginAccount, "").orEmpty(),
    )
    if (phoneNumber != seeded.account) phoneNumber = seeded.account
    if (seenAccount != seeded.seenAccount) seenAccount = seeded.seenAccount
    if (credentialsLoaded != seeded.initialized) credentialsLoaded = seeded.initialized

    // 🌟 核心监听：挂载生命周期，当且仅当 ViewModel 往管道塞入新事件时触发
    LaunchedEffect(Unit) {
        viewModel.uiEventFlow.collect { event ->
            when (event) {
                is LoginViewModel.LoginUiEvent.ShowToast -> {
                    // 哪怕连续收到两条一模一样的文本，这里也会雷打不动地弹出两次 Toast
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                is LoginViewModel.LoginUiEvent.NavigateToHome -> {
                    loginSuccess()
                }
            }
        }
    }

    LaunchedEffect(viewModel.getCodeTime, sendCodeLabel, countdownLabel) {
        getMessageBtnString = if (viewModel.getCodeTime == 0) sendCodeLabel else countdownLabel
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .imePadding()
            .padding(horizontal = 24.dp)
    ) {
        ImeScrollColumn(modifier = Modifier.weight(1f)) {
            // 欢迎语
            Text(
                text = stringResource(id = R.string.welcome),
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 43.sp,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(id = R.string.sign_in_to_your_account),
                color = Color(0xFF8E8E93),
                fontSize = 16.sp,
                lineHeight = 24.sp,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(48.dp))

            MjTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = decimalDigits(it, 11) },
                placeholder = stringResource(id = R.string.phone),
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.login_pw_phone),
                        contentDescription = null,
                        tint = Color(0xFF8E8E93),
                        modifier = Modifier.size(22.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 密码输入框
            if (!showCodeLoginView){
                MjTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = stringResource(id = R.string.password),
                    password = true,
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.login_pw_icon),
                            contentDescription = null,
                            tint = Color(0xFF8E8E93),
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
            }else{
                // 验证码输入框 (带发送按钮)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MjTextField(
                        value = verifyCode,
                        onValueChange = { verifyCode = decimalDigits(it, 6) },
                        placeholder = stringResource(id = R.string.verify_code),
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
                            .clickable ( viewModel.getCodeTime ==0){
                                viewModel.performGetMessageCode(phoneNumber)
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = getMessageBtnString,
                            color = secondaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 忘记密码 & 使用验证码登录
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(id = R.string.forgot_password),
                    color = Color(0xFF8E8E93),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .clickable {
                            password = ""
                            verifyCode = ""
                            onRestPwdClick()
                        },
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = if (showCodeLoginView)  stringResource(id = R.string.password_login) else stringResource(id = R.string.sign_in_with_code),
                    color = Color(0xFFD1D1D6),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .clickable { showCodeLoginView = !showCodeLoginView },
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 登录按钮
            Button(
                onClick = { if (showCodeLoginView){
                    viewModel.performLoginCode(phoneNumber, verifyCode)
                }else{
                    viewModel.performLogin(phoneNumber, password)
                } },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(id = R.string.sign_in),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 24.sp,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(id = R.string.no_account_sign_up),
                color = Color(0xFF8E8E93),
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Text(
                text = stringResource(id = R.string.no_account_sign_up_1),
                color = Color(0xFFD1D1D6),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .wrapContentHeight(Alignment.CenterVertically)
                    .clickable {
                        password = ""
                        verifyCode = ""
                        onRegisterClick()
                    },
            )
        }
    }

    if(viewModel.isLoading){
        TipDialog(stringResource(R.string.signing_in)) {

        }
    }

    // 当需要触发蓝牙提示时将 showBluetoothDialog 设置为 true
    if (showBluetoothDialog) {
        BluetoothPermissionDialog(
            onDismiss = onDismissBluetooth
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun LoginScreenPreview() {
    MJMattressTheme {
        LoginScreen(showBluetoothDialog = false)
    }
}
