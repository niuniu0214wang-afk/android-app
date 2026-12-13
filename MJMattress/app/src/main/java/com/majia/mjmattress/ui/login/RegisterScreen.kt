package com.majia.mjmattress.ui.login

import com.majia.mjmattress.R
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.app.AppSetting
import com.majia.mjmattress.ui.MjTextField
import com.majia.mjmattress.ui.decimalDigits
import com.majia.mjmattress.ui.TipDialog
import com.majia.mjmattress.ui.theme.MJMattressTheme
import com.majia.mjmattress.ui.login.RegisterViewModel

@Composable
fun RegisterScreen(
    viewModel: RegisterViewModel = hiltViewModel(),
    onTermsClick: () -> Unit = {},
    onPrivacyClick: () -> Unit = {},
    onBackClick: () -> Unit = {}) {
    // 状态管理
    var phoneNumber by remember { mutableStateOf("") }
    var verifyCode by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var hasAcceptedAgreements by rememberSaveable { mutableStateOf(false) }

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

    LaunchedEffect(viewModel.registerSuccess) {
        if (viewModel.registerSuccess){
            val sp = context.getSharedPreferences(AppSetting.AppPrefsName, android.content.Context.MODE_PRIVATE)
            sp.edit() { putString(AppSetting.loginAccount, phoneNumber) }
            onBackClick()

        }

    }

    val cornerShape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .imePadding()
            .padding(horizontal = 24.dp)
    ) {
        LoginBackRow(
            text = stringResource(R.string.have_account_sign_in),
            onClick = onBackClick,
        )
        ImeScrollColumn(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start,
        ) {
            // 标题
            Text(
                text = stringResource(R.string.create_account),
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.sign_up_subtitle),
                color = Color(0xFF8E8E93),
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(40.dp))

            MjTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = decimalDigits(it, 11) },
                placeholder = stringResource(R.string.phone),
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

            // 验证码横向组合布局
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp), // 左右间距
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 验证码输入框占满剩余权重的左边部分
                MjTextField(
                    value = verifyCode,
                    onValueChange = { verifyCode = decimalDigits(it, 6) },
                    placeholder = stringResource(R.string.verify_code),
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.register_virfe_code),
                            contentDescription = null,
                            tint = Color(0xFF8E8E93),
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )

                // “发送验证码”按钮卡片
                Box(
                    modifier = Modifier
                        .height(56.dp) // 保持和输入框同样的高度
                        .width(120.dp)
                        .background(Color(0xFF1C1C1E), cornerShape)
                        .clickable(viewModel.getCodeTime == 0) {
                            viewModel.performGetMessageCode(phoneNumber)
                        }
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = getMessageBtnString,
                        color = Color(0xFFC7C7CC),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            MjTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = stringResource(R.string.set_password),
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

            Spacer(modifier = Modifier.height(16.dp))

            MjTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                placeholder = stringResource(R.string.confirm_password),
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

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = hasAcceptedAgreements,
                    onCheckedChange = { hasAcceptedAgreements = it },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Color.White,
                        checkmarkColor = Color.Black,
                        uncheckedColor = Color(0xFF8E8E93),
                    ),
                )
                Text(
                    text = stringResource(R.string.register_agreement_prefix),
                    color = Color(0xFF8E8E93),
                    fontSize = 13.sp,
                )
                Text(
                    text = stringResource(R.string.terms),
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = onTermsClick),
                )
                Text(
                    text = stringResource(R.string.register_agreement_and),
                    color = Color(0xFF8E8E93),
                    fontSize = 13.sp,
                )
                Text(
                    text = stringResource(R.string.privacy_policy),
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = onPrivacyClick),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 立即注册按钮
            Button(
                onClick = { viewModel.performRegisterAccount(phoneNumber, pwd = password, pwd2 = confirmPassword,code =verifyCode) },
                enabled = hasAcceptedAgreements,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = cornerShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.sign_up),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Arrow Forward"
                    )
                }
            }
        }
    }

    if(viewModel.isLoading){
        TipDialog("...") {

        }
    }
}

@Composable
internal fun ImeScrollColumn(
    modifier: Modifier = Modifier,
    centerVertically: Boolean = true,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val minHeight = if (maxHeight == Dp.Infinity) 0.dp else maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .heightIn(min = minHeight),
            verticalArrangement = if (centerVertically) Arrangement.Center else Arrangement.Top,
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

@Composable
internal fun LoginBackRow(
    text: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(top = 16.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.go_back),
            tint = Color(0xFF8E8E93),
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            color = Color(0xFF8E8E93),
            fontSize = 14.sp,
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun RegisterScreenPreview() {
    MJMattressTheme {
        RegisterScreen()
    }
}
