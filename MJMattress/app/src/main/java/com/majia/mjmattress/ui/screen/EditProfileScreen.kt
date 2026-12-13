package com.majia.mjmattress.ui.screen

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.showFieldClearIcon
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.ui.screen.EditProfileViewModel

private val FieldBg = Color(0xFF1C1C1E)
private val FieldBorder = Color(0xFF2C2C2E)
private val LabelText = Color(0xFF8E8E93)
private val Accent = Color(0xFF00B2FF)

@Composable
fun EditProfileScreen(
    onBackClick: () -> Unit = {},
    onConfirmClick: () -> Unit = {},
    viewModel: EditProfileViewModel = hiltViewModel(),
) {
    val user = UserManager.current
    var nickname by remember { mutableStateOf(user.nickname) }
    var height by remember { mutableStateOf(if (user.height > 0) user.height.toString() else "") }
    var weight by remember { mutableStateOf(if (user.weight > 0) user.weight.toString() else "") }
    var age by remember { mutableStateOf(if (user.age > 0) user.age.toString() else "") }
    var gender by remember { mutableIntStateOf(user.gender) } // 0:男 1:女
    var sleepStyle by remember { mutableIntStateOf(user.sleepStyle) } // 0:侧睡 1:仰睡 2:混合

    val context = LocalContext.current
    val savedMsg = stringResource(R.string.profile_saved)
    val failedMsg = stringResource(R.string.profile_save_failed)
    val heightRangeMsg = stringResource(R.string.profile_height_range)
    val weightRangeMsg = stringResource(R.string.profile_weight_range)
    val ageRangeMsg = stringResource(R.string.profile_age_range)
    LaunchedEffect(viewModel.saved) {
        val saved = viewModel.takeSaved() ?: return@LaunchedEffect
        Toast.makeText(context, if (saved) savedMsg else failedMsg, Toast.LENGTH_SHORT).show()
        onConfirmClick()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.go_back),
                tint = LabelText,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(36.dp)
                    .clickable { onBackClick() }
            )
            Text(
                text = stringResource(R.string.edit_profile),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            FieldLabel(stringResource(R.string.nickname))
            InfoInputField(value = nickname, onValueChange = { nickname = it })

            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel("${stringResource(R.string.height)} (cm)")
                    InfoInputField(
                        value = height,
                        onValueChange = { next ->
                            wholeNumberInput(next, BodyMeasure.HEIGHT_MAX)?.let { height = it }
                        },
                        numeric = true,
                        hint = "${BodyMeasure.HEIGHT_MIN}–${BodyMeasure.HEIGHT_MAX}",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel("${stringResource(R.string.weight)} (kg)")
                    InfoInputField(
                        value = weight,
                        onValueChange = { next ->
                            wholeNumberInput(next, BodyMeasure.WEIGHT_MAX)?.let { weight = it }
                        },
                        numeric = true,
                        hint = "${BodyMeasure.WEIGHT_MIN}–${BodyMeasure.WEIGHT_MAX}",
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            FieldLabel(stringResource(R.string.age))
            InfoInputField(
                value = age,
                onValueChange = { next ->
                    wholeNumberInput(next, BodyMeasure.AGE_MAX)?.let { age = it }
                },
                numeric = true,
                hint = "${BodyMeasure.AGE_MIN}–${BodyMeasure.AGE_MAX}",
            )

            Spacer(modifier = Modifier.height(16.dp))
            FieldLabel(stringResource(R.string.gender))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OptionButton(
                    text = stringResource(R.string.male),
                    selected = gender == 0,
                    modifier = Modifier.weight(1f)
                ) { gender = 0 }
                OptionButton(
                    text = stringResource(R.string.female),
                    selected = gender == 1,
                    modifier = Modifier.weight(1f)
                ) { gender = 1 }
            }

            Spacer(modifier = Modifier.height(16.dp))
            FieldLabel(stringResource(R.string.sleep_style))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OptionButton(
                    text = stringResource(R.string.side),
                    selected = sleepStyle == 0,
                    modifier = Modifier.weight(1f)
                ) { sleepStyle = 0 }
                OptionButton(
                    text = stringResource(R.string.back),
                    selected = sleepStyle == 1,
                    modifier = Modifier.weight(1f)
                ) { sleepStyle = 1 }
                OptionButton(
                    text = stringResource(R.string.mixed),
                    selected = sleepStyle == 2,
                    modifier = Modifier.weight(1f)
                ) { sleepStyle = 2 }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(Color(0xFFFAFAFA), RoundedCornerShape(14.dp))
                    .clickable {
                        val heightCm = bodyMeasure(height, BodyMeasure.HEIGHT_MIN, BodyMeasure.HEIGHT_MAX)
                        val weightKg = bodyMeasure(weight, BodyMeasure.WEIGHT_MIN, BodyMeasure.WEIGHT_MAX)
                        val years = bodyMeasure(age, BodyMeasure.AGE_MIN, BodyMeasure.AGE_MAX)
                        val invalid = when {
                            heightCm == null -> heightRangeMsg
                            weightKg == null -> weightRangeMsg
                            years == null -> ageRangeMsg
                            else -> null
                        }
                        if (invalid != null) {
                            Toast.makeText(context, invalid, Toast.LENGTH_SHORT).show()
                            return@clickable
                        }
                        viewModel.save(
                            nickname = nickname,
                            height = heightCm ?: return@clickable,
                            weight = weightKg ?: return@clickable,
                            age = years ?: return@clickable,
                            gender = gender,
                            sleepStyle = sleepStyle,
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "OK",
                    color = Color.Black,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        color = LabelText,
        fontSize = 14.sp,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun InfoInputField(
    value: String,
    onValueChange: (String) -> Unit,
    numeric: Boolean = false,
    hint: String = "",
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text
        ),
        cursorBrush = SolidColor(Accent),
        textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
        interactionSource = interactionSource,
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(FieldBg, RoundedCornerShape(12.dp))
                    .border(1.dp, FieldBorder, RoundedCornerShape(12.dp))
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && hint.isNotEmpty()) {
                        Text(
                            text = hint,
                            color = LabelText,
                            fontSize = 17.sp,
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
                if (showFieldClearIcon(isFocused, value)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clickable(onClick = { onValueChange("") }, role = Role.Button),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.clear_input),
                            tint = LabelText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun OptionButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .background(
                if (selected) Accent.copy(alpha = 0.12f) else FieldBg,
                RoundedCornerShape(12.dp)
            )
            .border(
                1.dp,
                if (selected) Accent else FieldBorder,
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) Accent else Color.White,
            fontSize = 16.sp
        )
    }
}
