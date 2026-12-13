package com.majia.mjmattress.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import com.majia.mjmattress.ui.screen.PillowSleepReportScreen
import com.majia.mjmattress.ui.screen.SleepReportScreen

@Composable
fun MainContainerScreen(
    controlKind: String,
    controlContent: @Composable () -> Unit,
    profileContent: @Composable () -> Unit,
    selectedBedSide: Int = 1,
    onBedSideChange: (Int) -> Unit = {},
) {

    var bottomSelectedIndex by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Black,
        bottomBar = {
            HomeBottomBar(
                selectedIndex = bottomSelectedIndex,
                onSelect = { bottomSelectedIndex = it },
            )
        }
    ) { innerPadding ->
        // 根据底部导航栏切换不同大板块
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (bottomSelectedIndex) {
                0 -> controlContent()
                1 -> {
                    if (controlKind == "pillow") {
                        PillowSleepReportScreen()
                    } else {
                        SleepReportScreen(
                            selectedBedSide = selectedBedSide,
                            onBedSideChange = onBedSideChange,
                        )
                    }
                }
                2 -> profileContent()
            }
        }
    }
}

@Composable
private fun HomeBottomBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val items = listOf(
        stringResource(R.string.home) to R.drawable.main_nav_home,
        stringResource(R.string.sleep) to R.drawable.main_nav_data,
        stringResource(R.string.profile) to R.drawable.main_nav_person,
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(56.dp)
                .background(Color(0xFF1C1C1E), RoundedCornerShape(50))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, (label, icon) ->
                val selected = selectedIndex == index
                Column(
                    modifier = Modifier
                        .width(100.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Color(0xFF3A3A3C) else Color.Transparent)
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = label,
                        tint = if (selected) Color.White else Color(0xFF8E8E93),
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = label,
                        color = if (selected) Color.White else Color(0xFF8E8E93),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun DummyScreen(title: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = title, color = Color.White, fontSize = 20.sp)
    }
}
