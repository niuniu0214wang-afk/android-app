package com.majia.mjmattress.ui.device

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.majia.mjmattress.R
import com.majia.mjmattress.session.ChannelMark
import com.majia.mjmattress.session.ChannelMarks

private val BleTint = Color(0xFF00CCF5)
private val WifiTint = Color(0xFF30D158)
private val OffTint = Color(0xFF8E8E93)
private val BarOff = Color(0xFF2C2C2E)

@Composable
fun ChannelStatusIcons(
    marks: ChannelMarks,
    modifier: Modifier = Modifier,
    onBluetoothClick: (() -> Unit)? = null,
) {
    if (!marks.bluetooth.shown && !marks.wifi.shown) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (marks.bluetooth.shown) {
            ChannelGlyph(
                icon = R.drawable.ic_status_bluetooth,
                tint = if (marks.bluetooth.up) BleTint else OffTint,
                mark = marks.bluetooth,
                iconSize = 20.dp,
                showBars = true,
                label = stringResource(R.string.channel_bluetooth),
                modifier = if (onBluetoothClick == null) Modifier else Modifier.clickable(onClick = onBluetoothClick),
            )
        }
        if (marks.wifi.shown) {
            ChannelGlyph(
                icon = R.drawable.ic_status_wifi,
                tint = if (marks.wifi.up) WifiTint else OffTint,
                mark = marks.wifi,
                iconSize = 20.dp,
                showBars = false,
                label = stringResource(R.string.channel_wifi),
            )
        }
    }
}

@Composable
private fun ChannelGlyph(
    icon: Int,
    tint: Color,
    mark: ChannelMark,
    iconSize: Dp = 16.dp,
    showBars: Boolean,
    label: String,
    modifier: Modifier = Modifier,
) {
    val description = if (mark.active) {
        label + stringResource(R.string.channel_in_use)
    } else {
        label
    }
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Box(modifier = Modifier.size(iconSize)) {
            Icon(
                painter = painterResource(icon),
                contentDescription = description,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
            if (mark.active) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-2).dp)
                        .size(8.dp)
                        .background(BleTint, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(6.dp),
                    )
                }
            }
        }
        if (showBars) {
            StrengthBars(level = if (mark.up) mark.level else 0)
        }
    }
}

@Composable
private fun StrengthBars(level: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (index in 1..4) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height((3 + index * 2).dp)
                    .background(
                        color = if (index <= level) BleTint else BarOff,
                        shape = RoundedCornerShape(1.dp),
                    ),
            )
        }
    }
}
