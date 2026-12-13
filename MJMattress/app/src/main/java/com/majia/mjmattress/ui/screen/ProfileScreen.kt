package com.majia.mjmattress.ui.screen

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.AppDialog
import com.majia.mjmattress.app.AppLanguage
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.ui.MjTextField
import com.majia.mjmattress.ui.mjTextFieldColors
import com.majia.mjmattress.ui.theme.MJMattressTheme

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
    onLoginOutAPP: () -> Unit = {},
    onAutoModelSettingClick: () -> Unit = {},
    onEditProfileClick: () -> Unit = {},
    onHelpSupportClick: () -> Unit = {},
    onAboutUsClick: () -> Unit = {},
    onLanguageClick: () -> Unit = {},
    ) {

    var selectedMode by remember { mutableIntStateOf(0) } // 0:标准 1:轻柔 2:加强
    var isDoNotDisturb by remember { mutableStateOf(false) } // 勿扰模式开关
    var selectedBedSide by remember { mutableIntStateOf(0) } // 0:左床 1:右床

    var showUnLoginDialog by remember { mutableStateOf(false) }
    val user by UserManager.profile.collectAsState()
    val context = LocalContext.current
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    val deletedMsg = stringResource(R.string.delete_account_success)
    val deleteFailedMsg = stringResource(R.string.delete_account_failed)

    LaunchedEffect(Unit) {
        viewModel.uiEventFlow.collect { event ->
            when (event) {
                is ProfileViewModel.ProfileUiEvent.DeleteAccountResult -> {
                    Toast.makeText(
                        context,
                        if (event.success) deletedMsg else deleteFailedMsg,
                        Toast.LENGTH_SHORT
                    ).show()
                    if (event.success) onLoginOutAPP()
                }
                ProfileViewModel.ProfileUiEvent.LogUploaded,
                ProfileViewModel.ProfileUiEvent.LogEmpty,
                is ProfileViewModel.ProfileUiEvent.LogFailed,
                ProfileViewModel.ProfileUiEvent.UpdateUpToDate,
                is ProfileViewModel.ProfileUiEvent.UpdateAvailable,
                is ProfileViewModel.ProfileUiEvent.UpdateFailed,
                is ProfileViewModel.ProfileUiEvent.UpdateDownloaded,
                ProfileViewModel.ProfileUiEvent.DownloadFailed -> Unit
            }
        }
    }

    if (showDeleteAccountDialog) {
        DeleteAccountDialog(
            onDismiss = { showDeleteAccountDialog = false },
            onConfirm = { pwd ->
                showDeleteAccountDialog = false
                viewModel.deleteAccount(pwd)
            }
        )
    }
    val cardBackground = Color(0xFF0E0E10)
    val cardBorder = Color(0xFF1C1C1E)
    val secondaryText = Color(0xFF8E8E93)
    val textSecondary = Color(0xFF8E8E93)
    val unbindRed = Color(0xFFFF453A)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 顶部标题栏
        item {
            Text(
                text = stringResource(R.string.profile),
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // 2. 用户信息卡片
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBackground, RoundedCornerShape(24.dp))
                    .border(0.5.dp, cardBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color(0xFF1C1C1E), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = "Avatar", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(text = user.displayName.ifEmpty { stringResource(R.string.user) }, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(text = user.account, color = secondaryText, fontSize = 14.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 身体参数标签行
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tags = buildList {
                        if (user.height > 0) add("${user.height}cm")
                        if (user.weight > 0) add("${user.weight}kg")
                        if (user.age > 0) add(stringResource(R.string.age_years, user.age))
                        add(stringResource(if (user.gender == 1) R.string.female else R.string.male))
                        add(stringResource(when (user.sleepStyle) {
                            1 -> R.string.back
                            2 -> R.string.mixed
                            else -> R.string.side
                        }))
                    }
                    tags.forEach { tag ->
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF1C1C1E), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(text = tag, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.edit_profile) + " →",
                    color = Color(0xFF00B2FF),
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { onEditProfileClick() }
                )
            }
        }

        item {
            Column {
                SectionTitle(text = stringResource(R.string.system))
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardBackground, RoundedCornerShape(24.dp))
                        .border(0.5.dp, cardBorder, RoundedCornerShape(24.dp))
                ) {
                    SystemListItem(onAboutUsClick, R.drawable.profile_3, stringResource(R.string.about_us), stringResource(R.string.legal_info), "")
                    HorizontalDivider(color = cardBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    val selectedLanguage = AppLanguage.current(context)
                    val languageLabel = if (selectedLanguage != null) {
                        stringResource(selectedLanguage.labelRes)
                    } else {
                        val locale = LocalConfiguration.current.locales[0]
                        locale.getDisplayLanguage(locale)
                    }
                    SystemListItem(
                        onLanguageClick,
                        R.drawable.ic_language,
                        stringResource(R.string.language),
                        languageLabel,
                        ""
                    )
                    HorizontalDivider(color = cardBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    SystemListItem(onHelpSupportClick, R.drawable.profile_4, stringResource(R.string.help_support), stringResource(R.string.connection_report_guide), "")
                    HorizontalDivider(color = cardBorder, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    SystemListItem({ showDeleteAccountDialog = true }, R.drawable.profile_5, stringResource(R.string.delete_account), stringResource(R.string.delete_all_data), "")
                }
            }
        }

        item {
            Button(
                onClick = { showUnLoginDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A0D0D), contentColor = Color(0xFFFF453A)),
                border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFF3A1C1C))
            ) {
                Text(text = stringResource(R.string.sign_out), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
    }

    // 解绑二次确认 Dialog
    if (showUnLoginDialog) {
        AppDialog(
            title = stringResource(R.string.confirm_exit),
            onDismissRequest = { showUnLoginDialog = false },
            confirmText = stringResource(R.string.exit),
            onConfirm = {
                showUnLoginDialog = false
                onLoginOutAPP()
            },
            dismissText = stringResource(R.string.cancel),
            confirmColor = unbindRed,
            dismissColor = Color(0xFF007AFF),
        ) {
            Text(text = stringResource(R.string.sign_out_tip), color = textSecondary, fontSize = 14.sp)
        }
    }
}

// 模块公用小标题
@Composable
fun SectionTitle(text: String) {
    Text(text = text, color = Color(0xFF636366), fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
}

// 模式微调单项卡片（带横向色彩进度条）
@Composable
fun ModeRowCard(
    title: String,
    desc: String,
    progress: Float,
    progressColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0E10), RoundedCornerShape(16.dp))
            .border(0.5.dp, Color(0xFF1C1C1E), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(text = desc, color = Color(0xFF8E8E93), fontSize = 12.sp)
            Spacer(modifier = Modifier.height(12.dp))
            // 炫彩进度条
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = progressColor,
                trackColor = Color(0xFF1C1C1E),
                strokeCap = StrokeCap.Round
            )
        }
        Spacer(modifier = Modifier.width(20.dp))
        Icon(
            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.Person,
            contentDescription = "Select State",
            tint = if (isSelected) Color.White else Color(0xFF2C2C2E),
            modifier = Modifier.size(24.dp)
        )
    }
}

// 系统设置单项行
@Composable
fun SystemListItem(onClick: () -> Unit, resId: Int ,title: String,subTitle: String, value: String, hasRedDot: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {

        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painter = painterResource(id = resId),"" ,modifier = Modifier.size(25.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(text = title, color = Color.White, fontSize = 15.sp)
                Text(text = subTitle, color = Color.Gray, fontSize = 12.sp)
            }
            if (hasRedDot) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(modifier = Modifier.size(6.dp).background(Color(0xFFFF453A), CircleShape))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (value.isNotEmpty()) {
                Text(text = value, color = Color(0xFF636366), fontSize = 14.sp)
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}


// 辅助扩展：占满 Row 内部容器全高
private fun Modifier.fillGridHeight() = this.fillMaxHeight()

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ProfileScreenPreview() {
    MJMattressTheme {
        ProfileScreen()
    }
}


@Composable
fun DeleteAccountDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    AppDialog(
        title = stringResource(R.string.delete_account),
        onDismissRequest = onDismiss,
        confirmText = stringResource(R.string.ok),
        onConfirm = { onConfirm(password) },
        dismissText = stringResource(R.string.cancel),
        confirmColor = Color(0xFFFF453A),
        confirmEnabled = password.isNotEmpty(),
    ) {
            Column {
                Text(
                    text = stringResource(R.string.sign_out_deletes_all_data_enter_password),
                    color = Color(0xFF8E8E93),
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                MjTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = stringResource(R.string.enter_password),
                    placeholderColor = Color(0xFF6E6E73),
                    password = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = mjTextFieldColors(
                        container = Color(0xFF2C2C2E),
                        focusedBorder = Color(0xFF3C3C40),
                        unfocusedBorder = Color(0xFF3C3C40),
                        placeholder = Color(0xFF6E6E73),
                    ),
                )
            }
    }
}

