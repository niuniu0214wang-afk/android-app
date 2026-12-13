package com.majia.mjmattress.ui.screen

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.majia.mjmattress.ui.home.PillowState
import androidx.compose.material3.Switch
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.majia.mjmattress.R
import com.majia.mjmattress.session.ChannelMarks
import com.majia.mjmattress.ui.device.ChannelStatusIcons
import com.majia.mjmattress.ui.device.FrameMonitorEntry
import com.majia.mjmattress.ui.horizontalBleed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomePillowScreen(
    state: PillowState,
    selectMode: (Boolean) -> Unit,
    setFeature: (Int, Boolean) -> Unit,
    setMemory: (Int, Int?) -> Unit,
    dismissMemoryNotice: () -> Unit,
    setTraction: (Boolean, Int) -> Unit,
    adjustPillowPressure: (part: Int, value: Int) -> Unit,
    onSettings: () -> Unit = {},
    onReconnectBluetooth: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    showConnectingBanner: Boolean = false,
    showDisconnectedBanner: Boolean = false,
    onConnectionHelp: () -> Unit = {},
    channelStatus: ChannelMarks = ChannelMarks.None,
) {
    val isManualMode = state.manual
    var selectedAirbagIndex by remember { mutableStateOf(0) }
    val selectedPressure = state.pressures[selectedAirbagIndex]
    var slider by remember(selectedAirbagIndex, selectedPressure) { mutableStateOf((selectedPressure ?: 0).toFloat()) }
    val levels = listOf(20, 60, 100)
    val selectedHeightIndex = levels.indexOfFirst { value -> state.pressures.all { it == value } }
    var cycles by remember(state.cycles) { mutableStateOf(state.cycles) }
    state.alreadyMemorized?.let { posture ->
        AlertDialog(
            onDismissRequest = dismissMemoryNotice,
            title = { Text(stringResource(R.string.pillow_already_saved)) },
            text = { Text(stringResource(R.string.pillow_already_detail, postureName(posture))) },
            confirmButton = { TextButton(onClick = dismissMemoryNotice) { Text(stringResource(R.string.ok)) } },
        )
    }
    val controlsLocked = showConnectingBanner || showDisconnectedBanner
    val airbagNames = listOf(R.string.pillow_neck, R.string.pillow_zone_left, R.string.pillow_zone_mid1, R.string.pillow_zone_mid2, R.string.pillow_zone_right)

    // 调色盘规范
    val bgColor = Color(0xFF101216)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().height(52.dp)) {
            FrameMonitorEntry(Modifier.matchParentSize())
            Row(
                modifier = Modifier.matchParentSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.width(96.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.go_back),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp).clickable(onClick = onBack),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    ChannelStatusIcons(channelStatus, onBluetoothClick = onReconnectBluetooth)
                }

                Text(
                    text = "DreamPillow",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )

                Box(
                    modifier = Modifier.width(96.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.device_set_ic),
                        contentDescription = stringResource(R.string.settings),
                        tint = Color.Unspecified,
                        modifier = Modifier.size(26.dp).clickable(onClick = onSettings),
                    )
                }
            }
        }

        ControlPromptBanner(
            connecting = showConnectingBanner,
            disconnected = showDisconnectedBanner,
            onConnectionHelp = onConnectionHelp,
            modifier = Modifier.horizontalBleed(16.dp),
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp),
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        Modifier.fillMaxWidth().height(52.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        listOf(false, true).forEach { manual ->
                            val selected = isManualMode == manual
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(if (selected) Color(0xFF09242C) else Color(0xFF18181B))
                                    .border(1.dp, if (selected) Color(0xFF00D4FF) else Color(0xFF3F3F46), RoundedCornerShape(13.dp))
                                    .clickable(enabled = !controlsLocked && !selected) { selectMode(manual) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(stringResource(if (manual) R.string.manual_mode else R.string.auto_mode_title),
                                    color = if (selected) Color(0xFF00D4FF) else Color(0xFF9CA3AF),
                                    fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (!isManualMode) {
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.pillow_posture_adjust), fontSize = 24.sp,
                                fontWeight = FontWeight.Bold, color = Color(0xFFF2F4F7), modifier = Modifier.weight(1f))
                            Switch(enabled = !controlsLocked, checked = state.adaptive == true,
                                onCheckedChange = { setFeature(2, it) })
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            when {
                                state.onPillow == false -> stringResource(R.string.off_pillow)
                                (state.learningPosture ?: state.posture) in 1..3 -> postureName(state.learningPosture ?: state.posture)
                                else -> stringResource(R.string.pillow_posture_unknown)
                            },
                            color = Color(0xFF9CA3AF), fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(18.dp))
                        val snoreColor = when (state.snoring) {
                            true -> Color(0xFFEF5B5B)
                            false -> Color(0xFF5B8DEF)
                            null -> Color(0xFF9AA1AC)
                        }
                        Row(
                            Modifier.fillMaxWidth().background(Color(0xFF211714), RoundedCornerShape(13.dp))
                                .border(1.dp, Color(0xFF71351F), RoundedCornerShape(13.dp)).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(8.dp).background(snoreColor, CircleShape))
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(when (state.snoring) {
                                true -> R.string.pillow_snoring
                                false -> R.string.pillow_quiet
                                null -> R.string.pillow_snore_wait
                            }), color = snoreColor, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Switch(enabled = !controlsLocked, checked = state.snoreEnabled == true,
                                onCheckedChange = { setFeature(1, it) })
                        }
                        Spacer(Modifier.height(12.dp))
                    } else {
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.pillow_airbag_adjust), color = Color(0xFFF2F4F7),
                            fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.pillow_select_chamber), color = Color(0xFF9CA3AF),
                            fontSize = 12.sp, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                    }

                    // 3. 智能枕头设备透视渲染图
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.home_pillow_img), // 🌟 这里放入你的枕头切图
                            contentDescription = "Pillow Render",
                            modifier = Modifier.fillMaxSize()
                        )

                        Column (
                            modifier = Modifier
                                .height(160.dp)
                                .width(250.dp).padding(top = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ){
                            Image(
                                painter = painterResource(id = if (state.tuning[0]) R.drawable.pillow_air0_ligjt else R.drawable.pillow_air0_unligjt), // 🌟 这里放入你的枕头切图
                                contentDescription = "Pillow Render",
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row (Modifier.weight(1.0f)) {
                                Image(
                                    painter = painterResource(id = if (state.tuning[1]) R.drawable.pillow_air1_ligjt else R.drawable.pillow_air1_unligjt), // 🌟 这里放入你的枕头切图
                                    contentDescription = "Pillow Render",
                                    modifier = Modifier.weight(1.0f)
                                )
                                Image(
                                    painter = painterResource(id = if (state.tuning[2]) R.drawable.pillow_air2_ligjt else R.drawable.pillow_air2_unligjt), // 🌟 这里放入你的枕头切图
                                    contentDescription = "Pillow Render",
                                    modifier = Modifier.weight(1.0f)
                                )
                                Image(
                                    painter = painterResource(id = if (state.tuning[3]) R.drawable.pillow_air3_ligjt else R.drawable.pillow_air3_unligjt), // 🌟 这里放入你的枕头切图
                                    contentDescription = "Pillow Render",
                                    modifier = Modifier.weight(1.0f)
                                )
                                Image(
                                    painter = painterResource(id = if (state.tuning[4]) R.drawable.pillow_air4_ligjt else R.drawable.pillow_air4_unligjt), // 🌟 这里放入你的枕头切图
                                    contentDescription = "Pillow Render",
                                    modifier = Modifier.weight(1.0f)
                                )
                            }
                        }
                    }

                }
            }

           if (isManualMode) {
               item {
                   Spacer(Modifier.height(16.dp))
                   Text(stringResource(R.string.pillow_firmness), color = Color(0xFF9AA1AC), fontSize = 13.sp)
                   Spacer(Modifier.height(8.dp))
                   Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                       val labels = listOf(R.string.pillow_soft, R.string.level_mid, R.string.pillow_firm)
                       labels.forEachIndexed { index, label ->
                           PillowControlTile(stringResource(label), selectedHeightIndex == index, !controlsLocked,
                               Modifier.weight(1f).height(40.dp)) { adjustPillowPressure(-1, levels[index]) }
                       }
                   }
                   Spacer(Modifier.height(12.dp))
                   Column(Modifier.fillMaxWidth().background(Color(0xFF171A20), RoundedCornerShape(12.dp))
                       .border(1.dp, Color(0xFF2A2F38), RoundedCornerShape(12.dp)).padding(10.dp)) {
                       PillowChamber(airbagNames[0], state.pressures[0], selectedAirbagIndex == 0, !controlsLocked,
                           Modifier.fillMaxWidth().height(44.dp)) { selectedAirbagIndex = 0 }
                       Spacer(Modifier.height(6.dp))
                       Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                           for (index in 1..4) {
                               PillowChamber(airbagNames[index], state.pressures[index], selectedAirbagIndex == index,
                                   !controlsLocked, Modifier.weight(1f).height(44.dp)) { selectedAirbagIndex = index }
                           }
                       }
                   }
                   Spacer(Modifier.height(16.dp))
                   Text(stringResource(airbagNames[selectedAirbagIndex]), color = Color(0xFF00D4FF), fontSize = 13.sp)
                   Spacer(Modifier.height(8.dp))
                   Box(Modifier.fillMaxWidth().height(80.dp)) {
                       Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                           Text(slider.roundToInt().toString(),
                               modifier = Modifier.align(androidx.compose.ui.BiasAlignment(slider / 50f - 1f, -1f))
                                   .background(Color(0xFF00D4FF), RoundedCornerShape(6.dp))
                                   .padding(horizontal = 8.dp, vertical = 5.dp),
                               color = Color(0xFF02050D), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                       }
                       Slider(
                           value = slider, onValueChange = { slider = it }, valueRange = 0f..100f, steps = 4,
                           enabled = !controlsLocked,
                           onValueChangeFinished = { adjustPillowPressure(selectedAirbagIndex, slider.roundToInt()) },
                           modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                           colors = SliderDefaults.colors(thumbColor = Color(0xFF00D4FF),
                               activeTrackColor = Color(0xFF00D4FF), inactiveTrackColor = Color(0xFF343A45)),
                       )
                   }
                   Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                       Text("0", color = Color(0xFF6B7280), fontSize = 11.sp)
                       Text(stringResource(R.string.pillow_step_label), color = Color(0xFF6B7280), fontSize = 11.sp)
                   }
                   Spacer(Modifier.height(8.dp))
                   Row(Modifier.fillMaxWidth().height(44.dp)
                       .background(Color(0xFF171A20), RoundedCornerShape(12.dp))
                       .border(1.dp, Color(0xFF2A2F38), RoundedCornerShape(12.dp))
                       .padding(start = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                       Text(stringResource(R.string.pillow_cycles), color = Color(0xFF9AA1AC), fontSize = 13.sp,
                           modifier = Modifier.weight(1f))
                       PillowControlTile("−", false, !controlsLocked && !state.traction && cycles > 1,
                           Modifier.width(40.dp).height(36.dp)) { cycles-- }
                       Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
                           Text(cycles.toString(), color = Color(0xFFF2F4F7), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                       }
                       PillowControlTile("+", false, !controlsLocked && !state.traction && cycles < 15,
                           Modifier.width(40.dp).height(36.dp)) { cycles++ }
                   }
                   Spacer(Modifier.height(8.dp))
                   PillowControlTile(stringResource(if (state.traction) R.string.pillow_stop else R.string.pillow_start),
                       state.traction, !controlsLocked, Modifier.fillMaxWidth().height(42.dp)) {
                       setTraction(!state.traction, cycles)
                   }
               }
           } else {
               item {
                   Column {
                       Spacer(Modifier.height(22.dp))
                       PostureMemoryControls(state, !controlsLocked, setMemory)
                   }
               }
           }
        }
    }
}

@Composable
private fun postureName(id: Int): String = stringResource(when (id) {
    1 -> R.string.pillow_left_posture
    2 -> R.string.posture_supine
    else -> R.string.pillow_right_posture
})

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PostureMemoryControls(state: PillowState, enabled: Boolean, submit: (Int, Int?) -> Unit) {
    var learning by remember(enabled) { mutableStateOf<Int?>(null) }
    var clearing by remember(enabled) { mutableStateOf<Int?>(null) }
    Text(stringResource(R.string.pillow_memory_heading), color = Color(0xFF9AA1AC), fontSize = 13.sp)
    Spacer(Modifier.height(11.dp))
    val clearLabel = stringResource(R.string.pillow_clear)
    val systemGestures = LocalViewConfiguration.current
    val postureGestures = remember(systemGestures) {
        object : ViewConfiguration by systemGestures {
            override val doubleTapTimeoutMillis = 350L
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides postureGestures) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (id in 1..3) {
                val target = state.targets[id - 1]
                Column(
                    Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (state.learningPosture == id) Color(0xFF17243A) else Color(0xFF1B1F26))
                        .border(if (state.learningPosture == id) 2.dp else 1.dp,
                            if (state.learningPosture == id) Color(0xFF5B8DEF) else Color(0xFF343A45),
                            RoundedCornerShape(10.dp))
                        .combinedClickable(enabled = enabled, onClick = { learning = id },
                            onDoubleClick = { clearing = id }),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(postureName(id), color = Color(0xFFFBFBF8), fontSize = 14.sp)
                    Text(target?.toString() ?: "--", color = Color(0xFFFBFBF8), fontSize = 14.sp)
                }
            }
        }
    }
    learning?.let { id ->
        var step by remember(id) { mutableStateOf(3) }
        AlertDialog(
            onDismissRequest = { learning = null },
            title = { Text(stringResource(R.string.pillow_learning_title, postureName(id))) },
            text = {
                Column {
                    Text(stringResource(R.string.pillow_support, step * 20))
                    Slider(value = step.toFloat(), onValueChange = { step = it.roundToInt() },
                        valueRange = 0f..5f, steps = 4)
                }
            },
            confirmButton = { TextButton(onClick = { learning = null; submit(id, step * 20) }) {
                Text(stringResource(R.string.pillow_learn))
            } },
            dismissButton = { TextButton(onClick = { learning = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    clearing?.let { id ->
        AlertDialog(
            onDismissRequest = { clearing = null },
            title = { Text(stringResource(R.string.pillow_clear_title, postureName(id))) },
            text = { Text(stringResource(R.string.pillow_clear_detail)) },
            confirmButton = { TextButton(onClick = { clearing = null; submit(id, null) }) { Text(clearLabel) } },
            dismissButton = { TextButton(onClick = { clearing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun PillowControlTile(
    label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    Box(modifier.clip(RoundedCornerShape(10.dp))
        .background(if (selected) Color(0xFF17243A) else Color(0xFF1B1F26))
        .border(if (selected) 2.dp else 1.dp, if (selected) Color(0xFF5B8DEF) else Color(0xFF343A45),
            RoundedCornerShape(10.dp))
        .clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = if (enabled) Color(0xFFFBFBF8) else Color(0xFF6B7280), fontSize = 13.sp)
    }
}

@Composable
private fun PillowChamber(
    name: Int, pressure: Int?, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    Column(modifier.clip(RoundedCornerShape(10.dp))
        .background(if (selected) Color(0xFF17243A) else Color(0xFF1B1F26))
        .border(if (selected) 2.dp else 1.dp, if (selected) Color(0xFF5B8DEF) else Color(0xFF3F3F46),
            RoundedCornerShape(10.dp))
        .clickable(enabled = enabled, onClick = onClick),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(name), color = Color(0xFF6B7280), fontSize = 12.sp)
        Text(pressure?.toString() ?: "--", color = Color(0xFFFBFBF8), fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
