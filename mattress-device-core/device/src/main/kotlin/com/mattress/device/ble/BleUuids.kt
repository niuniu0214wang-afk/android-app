package com.mattress.device.ble

object BleUuids {
    /** 部分 MJ-01。通知 FFF1，写入 FFF2。 */
    const val SERVICE = "0000fff0-0000-1000-8000-00805f9b34fb"
    const val CCC_DESCRIPTOR = "00002902-0000-1000-8000-00805f9b34fb"
    const val REQUESTED_MTU = 120
}
