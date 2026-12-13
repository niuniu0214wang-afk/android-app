package com.majia.mjmattress.ui.device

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import com.majia.mjmattress.app.AppInfo

data class DeviceItem(val name: String, val model: String, val status: String)

@Composable
fun DeviceManagerScreen(onDeviceCardClick: (type:String) -> Unit = {},onBackClick : () -> Unit = {},isShowBackClick :Boolean =false) {
    // 左侧垂直导航栏选中索引状态
    var railSelectedIndex by remember { mutableIntStateOf(0) } // 默认选中智能枕头

    val bedDevices = listOf(
        DeviceItem(AppInfo.deviceProductNikeName("MJ-01"), "MJ-01", stringResource(R.string.connectable)),
        DeviceItem(AppInfo.deviceProductNikeName("MJ-02"), "MJ-02", stringResource(R.string.connectable)),
        DeviceItem(AppInfo.deviceProductNikeName("MJ-06"), "MJ-06", stringResource(R.string.connectable)),
        DeviceItem(AppInfo.deviceProductNikeName("MJ-08"), "MJ-08", stringResource(R.string.connectable)),
    )

    val pillowDevices = listOf(
        DeviceItem(AppInfo.deviceProductNikeName("MJ-20"), "MJ-20", stringResource(R.string.connectable)),
    )

    Column(modifier = Modifier.fillMaxSize()){

        Column(modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp)){

            Row (
                modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
                verticalAlignment = Alignment.CenterVertically
            ){
                if (isShowBackClick){
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.go_back),
                        tint = Color.White,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable { onBackClick() }
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))
                // 顶端标题
                Text(
                    text = stringResource(R.string.devices),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }


        Row(modifier = Modifier.fillMaxSize()) {
            // 2. 左侧垂直品类导航栏
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(92.dp)
                    .background(Color(0xFF0A0A0A)), // 侧边栏微暗背景
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val railItems = listOf(stringResource(R.string.smart_mattress), stringResource(R.string.smart_pillow_full))
                val railIcons = listOf(
                    R.drawable.ic_device_mattress,
                    R.drawable.ic_device_pillow,
                )
                Spacer(modifier = Modifier.height(56.dp))

                railItems.forEachIndexed { index, title ->
                    val isSelected = railSelectedIndex == index
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .background(if (isSelected) Color(0xFF1C1C1E) else Color.Transparent) // 选中时卡片变亮
                            .clickable { railSelectedIndex = index },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = railIcons[index]),
                            contentDescription = title,
                            tint = if (isSelected) Color.White else Color(0xFF48484A),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = title,
                            color = if (isSelected) Color.White else Color(0xFF48484A),
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                        )
                    }
                }
            }

            // 3. 右侧核心内容区域（搜索框 + 网格列表）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp)
            ) {
                // 设备双列网格布局
                if (railSelectedIndex == 0) { // 如果选中的是智能床垫
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2), // 强行双列排版
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(bedDevices) { device ->
                            DeviceCard(device,
                                onClick =onDeviceCardClick
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2), // 强行双列排版
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(pillowDevices) { device ->
                            DeviceCard(device,
                                onClick =onDeviceCardClick
                            )
                        }
                    }
                }
            }
        }
    }
}

// 4. 右侧单张设备卡片组件
@Composable
fun DeviceCard(device: DeviceItem ,onClick: (String) -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0E10), RoundedCornerShape(12.dp)) // 极暗灰卡片色
            .border(0.5.dp, Color(0xFF1C1C1E), RoundedCornerShape(12.dp))
            .padding(8.dp)
            .clickable { onClick(device.model) },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 卡片内部的图片占位框
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(Color(0xFF1C1C1E), RoundedCornerShape(8.dp)), // 内部图框稍微亮一点
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = if (AppInfo.controlKind(device.model) == "pillow") {
                    R.drawable.ic_device_pillow
                } else {
                    R.drawable.ic_device_mattress
                }),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 设备名称与型号
        Text(
            text = device.name,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = device.model,
            color = Color(0xFF636366),
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

