package com.majia.mjmattress.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGattCharacteristic


val BluetoothGattCharacteristic.isNotifiable: Boolean
    get() = properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0

val BluetoothGattCharacteristic.isReadable: Boolean
    get() = properties and BluetoothGattCharacteristic.PROPERTY_READ != 0

val BluetoothGattCharacteristic.isWriteable: Boolean
    get() = properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0



@SuppressLint("MissingPermission")
class BleRssiDevice(
    var device: BluetoothDevice? = null,
    var rssi: Int? = 0,
    var displayName: String? = null,
    var displayAddress: String? = null,
) {
    val name: String
        get() = displayName ?: device?.name ?: ""

    val bleAddress: String
        get() = displayAddress ?: device?.address ?: ""

    val rssiLevel :Int
        get() {
            return if (rssi!! >-55){
                return 4;
            }else if (rssi!! >-67){
                return 3;
            }else if (rssi!! >-80){
                return 2;
            }else{
                return 1;
            }
        }
    fun createBleRssiDeviceSP(isControlling: Boolean) :BleRssiDeviceSP{
        return BleRssiDeviceSP(name,bleAddress,isControlling);
    }
}

class BleRssiDeviceSP(val name: String, val mac: String, val isControlling: Boolean)  {


}


@SuppressLint("MissingPermission")
fun BluetoothDevice.getKId():String{
    return  "${this.name ?:""} - ${this.address ?:""}"
}





