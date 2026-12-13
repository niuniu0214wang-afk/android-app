package com.majia.mjmattress.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.majia.mjmattress.R

private val FieldIconTint = Color(0xFF8E8E93)

/** Clear button is visible only while the field is focused and has text. */
internal fun showFieldClearIcon(focused: Boolean, value: String): Boolean =
    focused && value.isNotEmpty()

/** Password visibility toggle is visible only while a password field is focused. */
internal fun showFieldPasswordToggle(focused: Boolean, password: Boolean): Boolean =
    focused && password

/** Plaintext password is shown only while the field is focused and the user has revealed it. */
internal fun revealFieldPassword(focused: Boolean, passwordVisible: Boolean): Boolean =
    focused && passwordVisible

@Composable
fun mjTextFieldColors(
    container: Color = Color(0xFF1C1C1E),
    focusedBorder: Color = Color(0xFF2C2C2E),
    unfocusedBorder: Color = container,
    placeholder: Color = Color(0xFF48484A),
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = container,
    unfocusedContainerColor = container,
    disabledContainerColor = container,
    focusedBorderColor = focusedBorder,
    unfocusedBorderColor = unfocusedBorder,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = Color.White,
    focusedPlaceholderColor = placeholder,
    unfocusedPlaceholderColor = placeholder,
    focusedLeadingIconColor = FieldIconTint,
    unfocusedLeadingIconColor = FieldIconTint,
    focusedTrailingIconColor = FieldIconTint,
    unfocusedTrailingIconColor = FieldIconTint,
)

@Composable
fun MjTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    password: Boolean = false,
    placeholderColor: Color = Color(0xFF48484A),
    placeholderSize: TextUnit = TextUnit.Unspecified,
    colors: TextFieldColors? = null,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(isFocused) {
        if (!isFocused) passwordVisible = false
    }
    val showClear = showFieldClearIcon(isFocused, value)
    val showPasswordToggle = showFieldPasswordToggle(isFocused, password)
    val revealPassword = revealFieldPassword(isFocused, passwordVisible)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                color = placeholderColor,
                fontSize = placeholderSize,
            )
        },
        leadingIcon = leadingIcon,
        trailingIcon = if (showClear || showPasswordToggle) {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showPasswordToggle) {
                        FieldIconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            contentDescription = stringResource(
                                if (revealPassword) R.string.hide_password else R.string.show_password
                            ),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (revealPassword) R.drawable.ic_visibility_off else R.drawable.ic_visibility
                                ),
                                contentDescription = null,
                                tint = FieldIconTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (showClear) {
                        FieldIconButton(
                            onClick = {
                                passwordVisible = false
                                onValueChange("")
                            },
                            contentDescription = stringResource(R.string.clear_input),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                tint = FieldIconTint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        } else {
            null
        },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        singleLine = true,
        visualTransformation = if (password && !revealPassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = keyboardOptions,
        interactionSource = interactionSource,
        colors = colors ?: mjTextFieldColors(placeholder = placeholderColor),
    )
}

@Composable
private fun FieldIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clickable(onClick = onClick, role = Role.Button)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        icon()
    }
}
