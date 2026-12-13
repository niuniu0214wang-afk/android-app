package com.majia.mjmattress.ui.screen

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.majia.mjmattress.R
import com.majia.mjmattress.app.AppInfo
import com.majia.mjmattress.app.AppNetwork
import com.majia.mjmattress.ui.BleAccessPrompt
import com.majia.mjmattress.app.DeviceIds
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.bluetooth.BluetoothUtils
import com.majia.mjmattress.network.model.GetRecentDeviceDto
import com.majia.mjmattress.session.DeviceSession
import com.majia.mjmattress.session.scanFilterMacs
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceListScreen(
    onAdd: () -> Unit,
    onDevice: (GetRecentDeviceDto) -> Unit,
) {
    val devices by UserManager.listDevices.collectAsState()
    val radioOn by DeviceSession.radioOn.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }
    var nearbyMacs by remember { mutableStateOf(bleSightings.keys()) }
    val scanKicks = remember { Channel<Unit>(Channel.CONFLATED) }
    BleAccessPrompt(onGranted = { scanKicks.trySend(Unit) })
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val loadFailed = stringResource(R.string.load_failed)
    val placeholderScroll = rememberScrollState()
    val filterMacs = scanFilterMacs(devices.flatMap { device -> device.subDevices.map { it.mac } })
    val networkGains = remember { Channel<Unit>(Channel.CONFLATED) }
    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                var wasOnline = AppNetwork.online.value
                AppNetwork.online.collect { online ->
                    // 先记下新状态。补拉放进队列，这次请求没结束时再来一次从无网到有网也不会被丢掉。
                    val reload = reloadsOnNetworkGain(wasOnline, online)
                    wasOnline = online
                    if (reload) networkGains.trySend(Unit)
                }
            }
            launch {
                while (isActive) {
                    networkGains.receive()
                    UserManager.loadDevices()
                }
            }
            UserManager.loadDevices()
        }
    }
    // onRefresh 只把 isRefreshing 置真。请求放在这次重组之后的 effect 里，
    // 下拉节点先看到真，失败后再看到假，才会收回指示器。
    // 真假若发生在同一次重组前，节点不会收回，松手后指示器停在外面。
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) return@LaunchedEffect
        try {
            val loaded = UserManager.loadDevices()
            if (!loaded && isActive) {
                Toast.makeText(context, loadFailed, Toast.LENGTH_SHORT).show()
            }
        } finally {
            if (isActive) {
                isRefreshing = false
                scanKicks.trySend(Unit)
            }
        }
    }
    LaunchedEffect(radioOn, filterMacs) {
        if (!radioOn || filterMacs.isEmpty()) {
            if (!radioOn) {
                bleSightings.clear()
                nearbyMacs = emptySet()
            }
            DeviceSession.stopScan()
            return@LaunchedEffect
        }
        nearbyMacs = bleSightings.keys()
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            runHomeScan(
                macs = filterMacs,
                kicks = scanKicks,
                permitted = { bleScanPermitted(context) },
                onNearby = { nearbyMacs = it },
            )
        }
    }

    fun refreshDevices() {
        if (isRefreshing) return
        isRefreshing = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.my_devices),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.Center),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(32.dp)
                    .border(1.dp, Color(0xFF3A3A3C), CircleShape)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.add_device),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = ::refreshDevices,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (devices.isEmpty()) {
                // 纯文本不参与嵌套滑动，PullToRefreshBox 收不到下拉。无网进首页列表是空的，必须让这块能滚。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(placeholderScroll),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.add_or_connect_a_device),
                        color = Color(0xFF8E8E93),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 48.dp),
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(devices, key = { DeviceIds.text(it.deviceId) }) { device ->
                        val nearby = device.subDevices.any { macKey(it.mac) in nearbyMacs }
                        DeviceCard(device, nearby, onClick = { onDevice(device) })
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(device: GetRecentDeviceDto, nearby: Boolean, onClick: () -> Unit) {
    val wifi = AppInfo.usesWifi(device.model)
    val online = device.subDevices.firstOrNull()?.onlineStatus == 1
    val statusColor = if (online) Color(0xFF30D158) else Color(0xFF8E8E93)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .background(Color(0xFF1C1C1E), RoundedCornerShape(18.dp))
            .border(0.5.dp, Color(0xFF2C2C2E), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painterResource(if (AppInfo.controlKind(device.model) == "pillow") {
                    R.drawable.ic_device_pillow
                } else {
                    R.drawable.ic_device_mattress
                }),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(42.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = device.deviceName,
                color = Color(0xFF8E9AAB),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = AppInfo.deviceProductNikeName(device.model),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (wifi) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_status_wifi),
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(if (online) R.string.device_online else R.string.device_offline),
                        color = statusColor,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        style = TextStyle(
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }
            Icon(
                painter = painterResource(R.drawable.ic_status_bluetooth),
                contentDescription = null,
                tint = if (nearby) Color(0xFF00CCF5) else Color(0xFF8E8E93),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** 只有从离线变为在线才补拉。刚进页面时的当前状态交给首次加载。 */
internal fun reloadsOnNetworkGain(wasOnline: Boolean, online: Boolean): Boolean =
    online && !wasOnline

private const val RELAXED_LISTEN_MS = 10_000L
private const val RELAXED_PAUSE_MS = 30_000L
private const val ACTIVE_LISTEN_MS = 8_000L
private const val BLE_NEARBY_MS = 60_000L
private const val SCAN_RETRY_MS = 30_000L

private enum class Listen { Done, Kick, Abort, Stopped }

/** 系统报告失败才清图标。扫描没在跑、但也没有失败，是被停掉，沿用上次结果。 */
internal enum class ScanStop { Running, Failed, Interrupted }

internal fun classifyScanStop(aborted: Boolean, scanning: Boolean): ScanStop = when {
    aborted -> ScanStop.Failed
    scanning -> ScanStop.Running
    else -> ScanStop.Interrupted
}

internal fun clearsNearby(started: Boolean, stop: ScanStop): Boolean =
    !started || stop == ScanStop.Failed

/**
 * 只在主页且应用处于前台时跑。平时平衡扫描 10 秒、停 30 秒。
 * 下拉刷新改走 8 秒低延迟。离开页面、退后台，或扫描被连接打断，都保留上次图标。
 * 蓝牙关闭、没有扫描权限，或系统报告扫描失败，才清空附近状态。
 */
private suspend fun runHomeScan(
    macs: List<String>,
    kicks: Channel<Unit>,
    permitted: () -> Boolean,
    onNearby: (Set<String>) -> Unit,
) {
    val wanted = macs.map(::macKey).toSet()
    bleSightings.retain(wanted)
    bleSightings.carry(SystemClock.elapsedRealtime())
    onNearby(bleSightings.keys())
    fun clear() {
        bleSightings.clear()
        onNearby(emptySet())
    }
    fun note(address: String) {
        val key = macKey(address)
        if (key !in wanted) return
        if (bleSightings.note(key, SystemClock.elapsedRealtime())) onNearby(bleSightings.keys())
    }
    fun prune() {
        if (bleSightings.prune(SystemClock.elapsedRealtime(), BLE_NEARBY_MS)) onNearby(bleSightings.keys())
    }
    var ownsScan = false
    var ownedGeneration = 0
    try {
        coroutineScope {
            var aborted = false
            launch { DeviceSession.scanFailures.collect { aborted = true } }
            launch { DeviceSession.scans.collect { note(it.address) } }
            yield()
            var forceActive = kicks.tryReceive().isSuccess
            while (isActive) {
                val aggressive = forceActive
                forceActive = false
                val radio = DeviceSession.getBluetoothState()
                if (!permitted() || !radio) {
                    clear()
                    DeviceSession.stopScan()
                    if (aggressive || awaitKick(kicks, SCAN_RETRY_MS)) forceActive = true
                    continue
                }
                if (DeviceSession.channels.value.busy) {
                    if (ownsScan) DeviceSession.stopScan(ownedGeneration)
                    ownsScan = false
                    if (aggressive || awaitKick(kicks, 1_000L)) forceActive = true
                    continue
                }
                aborted = false
                val started = DeviceSession.startScan(macs, aggressive = aggressive)
                if (started) {
                    ownsScan = true
                    ownedGeneration = DeviceSession.scanGeneration()
                }
                val stop = if (started) currentScanStop { aborted } else ScanStop.Failed
                if (clearsNearby(started, stop)) {
                    if (started) DeviceSession.stopScan()
                    clear()
                    if (aggressive || awaitKick(kicks, SCAN_RETRY_MS)) forceActive = true
                    continue
                }
                if (stop == ScanStop.Interrupted) {
                    if (aggressive || awaitKick(kicks, 1_000L)) forceActive = true
                    continue
                }
                val listen = if (aggressive) ACTIVE_LISTEN_MS else RELAXED_LISTEN_MS
                val outcome = awaitListen(kicks, listen, { aborted }, ::prune)
                DeviceSession.stopScan()
                when (outcome) {
                    Listen.Kick -> forceActive = true
                    Listen.Abort -> {
                        clear()
                        if (aggressive || awaitKick(kicks, SCAN_RETRY_MS)) forceActive = true
                    }
                    Listen.Stopped -> if (aggressive || awaitKick(kicks, 1_000L)) forceActive = true
                    Listen.Done -> if (awaitPause(kicks, ::prune)) forceActive = true
                }
            }
        }
    } finally {
        if (ownsScan) DeviceSession.stopScan(ownedGeneration)
    }
}

private suspend fun awaitListen(
    kicks: Channel<Unit>,
    windowMs: Long,
    aborted: () -> Boolean,
    prune: () -> Unit,
): Listen {
    var elapsed = 0L
    while (elapsed < windowMs) {
        val slice = minOf(1_000L, windowMs - elapsed)
        if (awaitKick(kicks, slice)) return Listen.Kick
        when (currentScanStop(aborted)) {
            ScanStop.Failed -> return Listen.Abort
            ScanStop.Interrupted -> return Listen.Stopped
            ScanStop.Running -> Unit
        }
        prune()
        elapsed += slice
    }
    return Listen.Done
}

private suspend fun awaitPause(kicks: Channel<Unit>, prune: () -> Unit): Boolean {
    var elapsed = 0L
    while (elapsed < RELAXED_PAUSE_MS) {
        val slice = minOf(1_000L, RELAXED_PAUSE_MS - elapsed)
        if (awaitKick(kicks, slice)) return true
        prune()
        elapsed += slice
    }
    return false
}

private suspend fun currentScanStop(aborted: () -> Boolean): ScanStop {
    val first = classifyScanStop(aborted(), DeviceSession.isScanning())
    if (first != ScanStop.Interrupted) return first
    yield()
    return classifyScanStop(aborted(), DeviceSession.isScanning())
}

private suspend fun awaitKick(kicks: Channel<Unit>, windowMs: Long): Boolean =
    withTimeoutOrNull(windowMs.milliseconds) { kicks.receive() } != null

private val bleSightings = BleSightings()

private fun macKey(raw: String): String =
    raw.filter { it != ':' && it != '-' }.uppercase()

/** 列表页离开或退后台后仍保留，回来先显示上次结果，再由新扫描改写。 */
internal class BleSightings {
    private val seenAt = LinkedHashMap<String, Long>()

    fun note(key: String, at: Long): Boolean {
        val first = key !in seenAt
        seenAt[key] = at
        return first
    }

    fun retain(wanted: Set<String>) {
        seenAt.keys.retainAll(wanted)
    }

    /** 把仍记录在册的设备时间拨到现在，避免离开这段时间被过期裁掉。 */
    fun carry(now: Long) {
        for (key in seenAt.keys.toList()) seenAt[key] = now
    }

    fun prune(now: Long, windowMs: Long): Boolean =
        seenAt.entries.removeIf { now - it.value > windowMs }

    fun clear() {
        seenAt.clear()
    }

    fun keys(): Set<String> = seenAt.keys.toSet()
}

internal fun bleScanPermitted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_SCAN,
        ) == PackageManager.PERMISSION_GRANTED
    }
    val location = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return location && BluetoothUtils.isGpsOpen(context)
}
