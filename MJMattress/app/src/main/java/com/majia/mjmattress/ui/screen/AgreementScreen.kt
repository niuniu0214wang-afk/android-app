package com.majia.mjmattress.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.AGREEMENT_TERMS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val LabelText = Color(0xFF8E8E93)

@Composable
fun AgreementScreen(
    type: Int,
    onBackClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val isTerms = type == AGREEMENT_TERMS
    val title = stringResource(if (isTerms) R.string.terms else R.string.privacy_policy)
    val assetPath = if (isTerms) "user_agreement.txt" else "privacy_policy.txt"

    var content by remember { mutableStateOf("") }
    LaunchedEffect(assetPath) {
        content = withContext(Dispatchers.IO) {
            try {
                context.assets.open(assetPath).bufferedReader().readText()
            } catch (e: Exception) {
                ""
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.go_back),
                tint = LabelText,
                modifier = Modifier
                    .size(36.dp)
                    .clickable { onBackClick() }
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = content,
                color = Color(0xFFC7C7CC),
                fontSize = 14.sp,
                lineHeight = 24.sp
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
