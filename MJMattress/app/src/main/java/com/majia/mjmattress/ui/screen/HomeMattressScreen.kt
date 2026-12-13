package com.majia.mjmattress.ui.screen

import android.content.Context
import android.graphics.drawable.Animatable
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import androidx.hilt.navigation.compose.hiltViewModel
import com.majia.mjmattress.R
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.app.AppSetting
import com.majia.mjmattress.app.DeviceManager
import com.majia.mjmattress.session.ChannelMarks
import com.majia.mjmattress.ui.blinkEffect
import com.majia.mjmattress.ui.device.ChannelStatusIcons
import com.majia.mjmattress.ui.device.FrameMonitorEntry
import com.majia.mjmattress.ui.horizontalBleed
import com.majia.mjmattress.utils.ColorUtils

@Composable
fun HomeMattressScreen(
    viewType:String,
    isAutoMode:Int,
    titleSettingClick:( )->Unit,
    selectedBedSide:Int,
    bedPressureData:ByteArray,
    bedAutoAdjustPressureData:ByteArray,
    pinAndHuxi: List<String>,
    adjustBedPressure:(part:Int , value:Int)->Unit,
    applyBedPressurePlan:(values:List<Int>, pro:Boolean)->Unit,
    adjustBedAllPressure:(value:Int, viewType:String)->Unit,
    adjustWorkModel:(model:Int)->Unit,
    autoAdjustTipText:String,
    cancelOtherWorkModel:()->Unit,
    adjustBedSide:(side:Int)->Unit,
    onBack: (() -> Unit)? = null,
    showConnectingBanner: Boolean = false,
    showDisconnectedBanner: Boolean = false,
    onConnectionHelp: () -> Unit = {},
    channelStatus: ChannelMarks = ChannelMarks.None,
    favoritesViewModel: HomeMattressViewModel = hiltViewModel(),
    ) {
    // E2 always contains eight physical channels. Match iOS by removing channels
    // reported as FF (airbag absent) before binding the visible airbag cards.
    val visibleAirbagAdjustments = bedAutoAdjustPressureData.filter {
        (it.toInt() and 0xFF) != 0xFF
    }
    fun isVisibleAirbagAdjusting(index: Int): Boolean =
        (visibleAirbagAdjustments.getOrNull(index)?.toInt()?.and(0xFF)) == 0x01

    // 页面全局控制状态
    var isAutoModeCache by remember { mutableIntStateOf(1) } // 默认切到手动模式方便调试 Slider
    var selectedBedSideCache by remember { mutableIntStateOf(selectedBedSide) }
    LaunchedEffect(selectedBedSide) {
        selectedBedSideCache = selectedBedSide
    }

    // 手动模式滑动阻力状态
    var pressurePart_0 by remember { mutableFloatStateOf(15f) }
    var pressurePart_1 by remember { mutableFloatStateOf(15f) }
    var pressurePart_2 by remember { mutableFloatStateOf(15f) }
    var pressurePart_3 by remember { mutableFloatStateOf(15f) }
    var pressurePart_4 by remember { mutableFloatStateOf(15f) }
    var pressurePart_5 by remember { mutableFloatStateOf(15f) }
    var pressurePart_6 by remember { mutableFloatStateOf(15f) }
    var pressurePart_7 by remember { mutableFloatStateOf(15f) }
    val deviceId = DeviceManager.getInstance().deviceInfo?.subDeviceId
    val favoriteState = favoritesViewModel.favorites
    var showSaveDialog by remember { mutableStateOf(false) }
    var planName by remember { mutableStateOf("") }
    LaunchedEffect(deviceId, selectedBedSide) {
        if (deviceId != null) favoritesViewModel.load(selectedBedSide)
    }
    val currentTargets = listOf(pressurePart_0, pressurePart_1, pressurePart_2, pressurePart_3,
        pressurePart_4, pressurePart_5, pressurePart_6, pressurePart_7)
    val targetIndices = if (viewType == "pro") listOf(1, 2, 3, 4, 5, 6) else listOf(1, 3, 4)
    val canSaveTargets = targetIndices.all { currentTargets[it].isFinite() && currentTargets[it] in 15f..100f }

    fun applySavedPlan(index: Int) {
        val side = selectedBedSideCache
        favoritesViewModel.apply(side, index) { values ->
            if (side == selectedBedSideCache && values.size == targetIndices.size) {
                targetIndices.zip(values).forEach { (part, value) ->
                    when (part) {
                        1 -> pressurePart_1 = value.toFloat()
                        2 -> pressurePart_2 = value.toFloat()
                        3 -> pressurePart_3 = value.toFloat()
                        4 -> pressurePart_4 = value.toFloat()
                        5 -> pressurePart_5 = value.toFloat()
                        6 -> pressurePart_6 = value.toFloat()
                    }
                }
                applyBedPressurePlan(values, viewType == "pro")
            }
        }
    }

    val bgColor = Color(0xFF03050D) // 极深海蓝色背景
    val cardBg = Color(0xFF0A0D1A)  // 卡片科技暗蓝
    val borderCol = Color(0xFF161B33)
    
    //bed auto featrue
    var bedAutoFeatureIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(isAutoMode){
        isAutoModeCache = isAutoMode
        bedAutoFeatureIndex = when (isAutoMode) {
            6 -> {
                4
            }
            4 -> {
                1
            }
            3 -> {
                2

            }
            7-> {
                3
            }
            else -> {
                0
            }
        }

    }
    LaunchedEffect(bedPressureData){
        fun read(index: Int): Float {
            val raw = bedPressureData[index].toInt() and 0xFF
            return if (raw == 0xFF) Float.NaN else raw.toFloat()
        }
        pressurePart_0 = read(0)
        pressurePart_1 = read(1)
        pressurePart_2 = read(2)
        pressurePart_3 = read(3)
        pressurePart_4 = read(4)
        pressurePart_5 = read(5)
        pressurePart_6 = read(6)
        pressurePart_7 = read(7)
    }


    val controlsLocked = showConnectingBanner || showDisconnectedBanner
    val context = LocalContext.current
    // 1. 声明一个状态来控制播放还是暂停
    var isPlaying by remember { mutableStateOf(true) }

    // 2. 用来持久持有 GIF 的底层动画控制对象 (Animatable)
    var gifAnimatable by remember { mutableStateOf<Animatable?>(null) }

    // 1. 创建一个支持 GIF 解码的专用 ImageLoader
    val gifImageLoader = remember {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory()) // Android 9.0+ 官方高性能解码
                } else {
                    add(GifDecoder.Factory()) // 老版本兼容解码
                }
            }
            .build()
    }

    // 4. 副作用监听：当状态 isPlaying 改变时，直接操控底层的播放与暂停
    LaunchedEffect(isPlaying, gifAnimatable) {
        gifAnimatable?.let { anim ->
            if (isPlaying) {
                if (!anim.isRunning) anim.start()
            } else {
                if (anim.isRunning) anim.stop()
            }
        }
    }

    Column (
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(PaddingValues(horizontal = 16.dp, vertical = 12.dp)),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        // 1. 顶部控制栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.go_back),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp).clickable(onClick = onBack),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                }
                ChannelStatusIcons(channelStatus)
            }
            FrameMonitorEntry(Modifier.weight(1f).fillMaxHeight())

            BedSideSwitch(
                modifier = Modifier.alpha(if (controlsLocked) 0.35f else 1f),
                selectedSide = selectedBedSideCache,
                onSelect = { side ->
                    if (controlsLocked) return@BedSideSwitch
                    selectedBedSideCache = side
                    adjustBedSide(side)
                },
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(id = R.drawable.device_set_ic),
                contentDescription = "Help",
                tint = Color.Unspecified,
                modifier = Modifier
                    .size(26.dp)
                    .padding(start = 4.dp)
                    .clickable { titleSettingClick() },
            )
        }
        ControlPromptBanner(
            connecting = showConnectingBanner,
            disconnected = showDisconnectedBanner,
            onConnectionHelp = onConnectionHelp,
            modifier = Modifier.horizontalBleed(16.dp),
        )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        // 2. 模式切换顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(Color(0xFF0A0D1A), RoundedCornerShape(16.dp))
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        if (isAutoModeCache != 1) Color(0xFF1C2242) else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        bedAutoFeatureIndex = 0
                        isAutoModeCache = 2
                        adjustWorkModel(2)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(text = stringResource(R.string.auto_mode_title), color = if (isAutoModeCache != 1) Color.White else Color(0xFF6B7A9F), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        if (isAutoModeCache == 1) Color(0xFF1C2242) else Color.Transparent,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        bedAutoFeatureIndex = 0
                        isAutoModeCache = 1
                        adjustWorkModel(1)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(text = stringResource(R.string.manual_mode), color = if (isAutoModeCache == 1) Color.White else Color(0xFF6B7A9F), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }


        LazyColumn {
            if (viewType == "pro"){
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HealthDataCard(modifier = Modifier.weight(1f), title = stringResource(R.string.heart_rate), value = pinAndHuxi[1], unit = stringResource(R.string.bpm), iconColor = Color(0xFFFF453A))
                        HealthDataCard(modifier = Modifier.weight(1f), title = stringResource(R.string.breathing_rate), value = pinAndHuxi[0], unit = stringResource(R.string.breathing_rate_unit), iconColor = Color(0xFF00B2FF), isHeart = false)
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            // 3. 核心动态切换区
            if (isAutoModeCache != 1) {
                // 自动模式面板

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cardBg, RoundedCornerShape(24.dp))
                            .border(0.5.dp, borderCol, RoundedCornerShape(24.dp))
                            .padding(16.dp)
                    ) {

                        // 2. 使用 AsyncImage 组件播放 GIF
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(R.raw.body_animation)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Loading Animation",
                            imageLoader = gifImageLoader, // 🌟 必须传入刚才配置好的具有 GIF 解码能力的 loader
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth(),
                            // 🌟 核心拦截点：当图片成功加载后，提取出底层的 Animatable
                            onSuccess = { result ->
                                val drawable = result.result.drawable
                                if (drawable is Animatable) {
                                    gifAnimatable = drawable
                                    // 根据初始的状态决定一进来是播放还是静止
                                    if (isPlaying) drawable.start() else drawable.stop()
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        if(viewType =="basic"){
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(0),Modifier
                                    .weight(1f),false,stringResource(R.string.shoulders))
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(1),Modifier
                                    .weight(1f),false,stringResource(R.string.lower_back))
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(2),Modifier
                                    .weight(1f),false,stringResource(R.string.hips))

                            }
                        }
                        if(viewType =="pro"){
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(0),Modifier
                                    .weight(1f),false,stringResource(R.string.auto_shoulder_1))
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(1),Modifier
                                    .weight(1f),false,stringResource(R.string.auto_shoulder_2))
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(2),Modifier
                                    .weight(1f),false,stringResource(R.string.auto_waist_1))
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(3),Modifier
                                    .weight(1f),false,stringResource(R.string.auto_waist_2))
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(4),Modifier
                                    .weight(1f),false,stringResource(R.string.auto_hips))
                                AutoAdjustPartReportUICard(isVisibleAirbagAdjusting(5),Modifier
                                    .weight(1f),false,stringResource(R.string.auto_legs))
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // 6. 自动功能标题
                        Text(
                            text = stringResource(R.string.auto_features),
                            color = Color(0xFF636366),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
                        )

                        // 自动功能 2x2 网格
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AutoFeatureCard(
                                    title = stringResource(id = R.string.stretch_mode),
                                    iconRes = R.drawable.ic_feature_stretch,
                                    isSelected = bedAutoFeatureIndex==1,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if(bedAutoFeatureIndex==1){
                                            bedAutoFeatureIndex =0
                                            cancelOtherWorkModel()
                                        }else{
                                            bedAutoFeatureIndex =1
                                            adjustWorkModel(4)
                                        }

                                    }
                                )
                                AutoFeatureCard(
                                    title =  stringResource(id = R.string.relax_mode),
                                    iconRes = R.drawable.ic_feature_relax,
                                    isSelected = bedAutoFeatureIndex==2,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if(bedAutoFeatureIndex==2){
                                            bedAutoFeatureIndex =0
                                            cancelOtherWorkModel()
                                        }else{
                                            bedAutoFeatureIndex =2
                                            adjustWorkModel(3)
                                        }
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AutoFeatureCard(
                                    title = stringResource(id = R.string.hug_mode),
                                    iconRes = R.drawable.ic_feature_hug,
                                    isSelected = bedAutoFeatureIndex==3,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if(bedAutoFeatureIndex==3){
                                            bedAutoFeatureIndex =0
                                            cancelOtherWorkModel()
                                        }else{
                                            bedAutoFeatureIndex =3
                                            adjustWorkModel(7)
                                        }

                                    }
                                )
                                AutoFeatureCard(
                                    title = stringResource(id = R.string.wave_mode),
                                    iconRes = R.drawable.ic_feature_wave,
                                    isSelected = bedAutoFeatureIndex==4,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if(bedAutoFeatureIndex==4){
                                            bedAutoFeatureIndex =0
                                            cancelOtherWorkModel()
                                        }else{
                                            bedAutoFeatureIndex =4
                                            adjustWorkModel(6)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // 手动模式面板
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cardBg, RoundedCornerShape(24.dp))
                            .border(0.5.dp, borderCol, RoundedCornerShape(24.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF00B2FF), CircleShape))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.manual_pressure), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                            Text(text = stringResource(R.string.drag_to_adjust), color = Color(0xFF535F80), fontSize = 13.sp)
                        }

                        Image(
                            painter = painterResource(id = R.drawable.controller_bed_img2), // 替换为你的资源ID
                            contentDescription = stringResource(R.string.bed_part), // 无障碍访问必需，若为装饰性图片可设为 null
                            modifier = Modifier.fillMaxWidth() // 控制大小
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MacroButton(modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    adjustBedAllPressure(15, viewType)
                                    pressurePart_0 = 15f
                                    pressurePart_1 = 15f
                                    pressurePart_2 = 15f
                                    pressurePart_3 = 15f
                                    pressurePart_4 = 15f
                                    pressurePart_5 = 15f
                                    pressurePart_6 = 15f
                                    pressurePart_7 = 15f
                                }, title = stringResource(R.string.firmness_soft), borderCol = Color(0xFF1C3A27), txtCol = Color(0xFFFF453A))
                            MacroButton(modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    adjustBedAllPressure(50, viewType)
                                    pressurePart_0 = 50f
                                    pressurePart_1 = 50f
                                    pressurePart_2 = 50f
                                    pressurePart_3 = 50f
                                    pressurePart_4 = 50f
                                    pressurePart_5 = 50f
                                    pressurePart_6 = 50f
                                    pressurePart_7 = 50f
                                }, title = stringResource(R.string.firmness_medium), borderCol = Color(0xFF162A3A), txtCol = Color(0xFF00B2FF))
                            MacroButton(modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    adjustBedAllPressure(100, viewType)
                                    pressurePart_0 = 100f
                                    pressurePart_1 = 100f
                                    pressurePart_2 = 100f
                                    pressurePart_3 = 100f
                                    pressurePart_4 = 100f
                                    pressurePart_5 = 100f
                                    pressurePart_6 = 100f
                                    pressurePart_7 = 100f
                                }, title = stringResource(R.string.firmness_firm), borderCol = Color(0xFF3A1C1C), txtCol = Color(0xFF30D158))
                        }

                        // 🛠️ 已应用全新白色圆形 Thumb 的 Slider 列表
                        if (viewType =="pro"){
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                WhiteThumbSliderRow(stringResource(R.string.shoulder_1), pressurePart_1, onValueChange = { pressurePart_1 = it }){
                                    adjustBedPressure(1,pressurePart_1.toInt())
                                }
                                WhiteThumbSliderRow(stringResource(R.string.shoulder_2), pressurePart_2, onValueChange = { pressurePart_2 = it }){
                                    adjustBedPressure(2,pressurePart_2.toInt())
                                }

                                WhiteThumbSliderRow(stringResource(R.string.waist_1), pressurePart_3, onValueChange = { pressurePart_3 = it }){
                                    adjustBedPressure(3,pressurePart_3.toInt())
                                }
                                WhiteThumbSliderRow(stringResource(R.string.waist_2), pressurePart_4, onValueChange = { pressurePart_4 = it }){
                                    adjustBedPressure(4,pressurePart_4.toInt())
                                }
                                WhiteThumbSliderRow(stringResource(R.string.hips), pressurePart_5, onValueChange = { pressurePart_5 = it }){
                                    adjustBedPressure(5,pressurePart_5.toInt())
                                }
                                WhiteThumbSliderRow(stringResource(R.string.legs), pressurePart_6, onValueChange = { pressurePart_6 = it }){
                                    adjustBedPressure(6,pressurePart_6.toInt())
                                }
                            }
                        }else{
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                WhiteThumbSliderRow(stringResource(R.string.shoulders), pressurePart_1, onValueChange = { pressurePart_1 = it }){
                                    adjustBedPressure(1,pressurePart_1.toInt())
                                }
                                WhiteThumbSliderRow(stringResource(R.string.lower_back), pressurePart_3, onValueChange = { pressurePart_3 = it }){
                                    adjustBedPressure(3,pressurePart_3.toInt())
                                }

                                WhiteThumbSliderRow(stringResource(R.string.hips), pressurePart_4, onValueChange = { pressurePart_4 = it }){
                                    adjustBedPressure(4,pressurePart_4.toInt())
                                }
                            }
                        }

                        Button(
                            onClick = { planName = ""; showSaveDialog = true },
                            enabled = !controlsLocked && !favoriteState.working &&
                                favoriteState.plans.size < MAX_REMEMBERED_PLANS && canSaveTargets,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF141A2A),
                                contentColor = Color(0xFFD7E1F1),
                                disabledContainerColor = Color(0xFF0A0D1A),
                                disabledContentColor = Color(0xFF535F80),
                            ),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, borderCol),
                        ) { Text(stringResource(R.string.save_pressure_plan)) }
                        favoriteState.plans.forEachIndexed { index, plan ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(plan.planName, color = Color.White)
                                    Text(plan.plan.joinToString(" / "), color = Color(0xFF6B7A9F), fontSize = 12.sp)
                                }
                                TextButton(onClick = { applySavedPlan(index) }, enabled = !controlsLocked && !favoriteState.working) {
                                    Text(stringResource(R.string.apply_pressure_plan))
                                }
                                TextButton(onClick = { favoritesViewModel.delete(selectedBedSideCache, index) }, enabled = !favoriteState.working) {
                                    Text(stringResource(R.string.delete_pressure_plan))
                                }
                            }
                        }
                        if (favoriteState.saved) Text(stringResource(R.string.pressure_plan_saved), color = Color(0xFF30D158))
                        favoriteState.error?.let { Text(it, color = Color(0xFFFF453A)) }

                    }
                }
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                }

                item {
                    Button(
                        onClick = {
                            adjustBedAllPressure(50, viewType)
                            pressurePart_0 = 50f
                            pressurePart_1 = 50f
                            pressurePart_2 = 50f
                            pressurePart_3 = 50f
                            pressurePart_4 = 50f
                            pressurePart_5 = 50f
                            pressurePart_6 = 50f
                            pressurePart_7 = 50f
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A0D1A)),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, borderCol)
                    ) {
                        Text(text = stringResource(R.string.reset), color = Color.White, fontSize = 15.sp)
                    }
                }
            }
        }
        }
        if (controlsLocked) {
            ControlLockedScrim(Modifier.matchParentSize())
        }
        }

    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.name_pressure_plan)) },
            text = { TextField(value = planName, onValueChange = { if (it.length <= 30) planName = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    favoritesViewModel.save(selectedBedSideCache, currentTargets, viewType, planName)
                    showSaveDialog = false
                }, enabled = planName.isNotBlank() && canSaveTargets) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

// ======================= 🛠️ 精细重构的原子组件 =======================

                                      
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhiteThumbSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    val absent = value.isNaN()
    Column {
        Row (verticalAlignment = Alignment.CenterVertically){
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier
                .size(12.dp)
                .background(
                    if (absent) Color(0xFF2C2C2E) else ColorUtils.colorForValueShortcut(value.toInt()),
                    CircleShape,
                ))

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = label,
                color = Color(0xFF6B7A9F),
                fontSize = 13.sp,
                modifier = Modifier.width(88.dp),
                maxLines = 1,
                softWrap = false,
            )
            Spacer(modifier = Modifier.weight(1f))


            Text(text = if (absent) "—" else value.toInt().toString(), color = Color(0xFF6B7A9F), fontSize = 15.sp, modifier = Modifier.width(44.dp))
            Spacer(modifier = Modifier.width(10.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 声明一个显式的交互源，用来彻底收拢和规避 M3 默认的黑边阴影层
            val interactionSource = remember { MutableInteractionSource() }

            // 核心改动：用一个高度为 6dp 且带圆角的 Box 作为自定义背景轨道，完全接管颜色
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .background(Color(0x4DFFFFFF), CircleShape), // 未激活区域的深黑底色
                contentAlignment = Alignment.CenterStart
            ) {
                // 内部平铺一个覆盖层，根据当前 value 动态计算激活区域的长度
                if (!absent) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((value - 15f) / 85)
                            .fillMaxHeight()
                            .background(ColorUtils.colorForValueShortcut(value.toInt()), CircleShape)
                    )
                    Slider(
                    value = value,
                    valueRange = 15f..100f,
                    onValueChange = onValueChange,
                    onValueChangeFinished = onValueChangeFinished,
                    modifier = Modifier.fillMaxWidth(),
                    interactionSource = interactionSource,
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(15.dp) // 手柄大小
                                .shadow(4.dp, CircleShape) // 实体拟物阴影
                                .background(Color.White, CircleShape) // 纯白
                                .clip(CircleShape) // 核心修复：强制裁剪掉物理像素边缘的毛边
                        )
                    },
                    // 关键点：将原生自带的轨道全部染成透明，彻底避免 M3 框架层的黑边像素干涉与编译报错
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    )
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}
// 其余辅助组件保持不变
@Composable
fun HealthDataCard(modifier: Modifier = Modifier, title: String, value: String, unit: String, iconColor: Color,isHeart:Boolean =true) {
    Column(
        modifier = modifier
            .background(Color(0xFF0A0D1A), RoundedCornerShape(24.dp))
            .border(0.5.dp, Color(0xFF161B33), RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isHeart) Icons.Filled.Favorite else Icons.Filled.Air,
                contentDescription = title,
                tint = iconColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                color = Color(0xFF6B7A9F),
                fontSize = 13.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = unit, color = Color(0xFF535F80), fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
    }
}

@Composable
fun MattressVectorPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .fillMaxHeight(0.5f)
                .background(Color(0xFF131833), RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFF252E5E), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Row(modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 1..5) {
                    Box(modifier = Modifier
                        .weight(1f)
                        .height(24.dp)
                        .background(Color(0xFF0A0D1A).copy(alpha = 0.6f), RoundedCornerShape(4.dp)))
                }
            }
        }
        Text(text = "🛏️ AI BODY MAP DATA", color = Color(0xFF00B2FF).copy(alpha = 0.4f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}


// 🌟 自动功能独立卡片组件
@Composable
fun AutoFeatureCard(
    title: String,
    iconRes: Int,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cardBg = if (isSelected) Color(0xFF0D252A) else Color(0xFF141416)
    val borderColor = if (isSelected) Color(0xFF00B2FF) else Color.Transparent

    Column(
        modifier = modifier
            .height(72.dp)
            .background(cardBg, RoundedCornerShape(18.dp))
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = if (isSelected) Color(0xFF00B2FF) else Color.White,
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = title,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun AutoProgressRow(label: String, progress: Float, color: Color) {
    Row(modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = Color(0xFF6B7A9F),
                fontSize = 13.sp,
                modifier = Modifier.width(76.dp),
                maxLines = 1,
                softWrap = false,
            )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .height(8.dp),
            color = color,
            trackColor = Color(0xFF05070F),
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
fun MacroButton(modifier: Modifier = Modifier, title: String, borderCol: Color, txtCol: Color) {
    Box(
        modifier = modifier
            .height(38.dp)
            .background(Color(0xFF05070F), RoundedCornerShape(20.dp))
            .border(1.dp, borderCol, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(text = title, color = txtCol, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun PresetModeItem(modifier: Modifier = Modifier, name: String, iconStr: String) {
    Column(
        modifier = modifier
            .height(68.dp)
            .background(Color(0xFF0F1326), RoundedCornerShape(16.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = iconStr, fontSize = 18.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = name, color = Color(0xFF6B7A9F), fontSize = 11.sp)
    }
}

@Composable
fun StatusIndicatorDot(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier
            .size(6.dp)
            .background(color, CircleShape))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = text, color = Color(0xFF535F80), fontSize = 12.sp)
    }
}
@Composable
fun AutoAdjustPartReportUICard(animation :Boolean,modifier: Modifier,isSelected:Boolean,title:String){
    Box(
        modifier = modifier
            .blinkEffect(animation)
            .height(38.dp)
            .background(Color(0xFF1B3D2F), RoundedCornerShape(14.dp))
            .border(
                width = if (isSelected) 1.dp else 0.5.dp,
                color = if (isSelected) Color(0xFF34C759) else Color(0xFF225C43),
                shape = RoundedCornerShape(14.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun BedSideSwitch(
    selectedSide: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(Color(0xFF0F1326), RoundedCornerShape(20.dp))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BedSideOption(
            text = stringResource(R.string.left_side),
            selected = selectedSide == 1,
            onClick = { onSelect(1) },
        )
        BedSideOption(
            text = stringResource(R.string.right_side),
            selected = selectedSide == 2,
            onClick = { onSelect(2) },
        )
    }
}

@Composable
private fun BedSideOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .background(
                if (selected) Color(0xFF1E254A) else Color.Transparent,
                RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(text = text, color = Color.White, fontSize = 12.sp)
    }
}
