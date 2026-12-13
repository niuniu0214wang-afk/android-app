package com.majia.mjmattress.app

object AppInfo {
    fun deviceImageType(name: String): String {
        return when (name) {
            "MJ-01" -> "0001"
            "MJ-10" -> "0001"
            "MJ-02" -> "0002"
            "MJ-06" -> "0006"
            "MJ-08" -> "0008"
            "MJ-09" -> "0009"
            "MJ-10A" -> "0010"
            "MJ-20" -> "0020"
            else -> "0000"
        }
    }

    fun deviceProductKey(name: String): String {
        return when (name) {
            "MJ-01" -> "K7XP2NQ3"
            "MJ-10" -> "K7XP2NQ3"
            "MJ-02" -> "K7XP2NQ3"
            "MJ-06" -> "K7XP2NQ3"
            "MJ-08" -> "K7XP2NQ3"
            "MJ-09" -> "K7XP2NQ3"
            "MJ-10A" -> "K7XP2NQ3"
            "MJ-20" -> "P3LW9K2H"
            else -> "K7XP2NQ3"
        }
    }

    fun deviceProductNikeName(name: String): String {
        return when (name) {
            "MJ-01" -> "SmartBed Basic"
            "MJ-10" -> "SmartBed Basic"
            "MJ-02" -> "SmartBed Max"
            "MJ-06" -> "SmartBed Pro"
            "MJ-08" -> "SmartBed Ultra"
            "MJ-09" -> "Rest D-Basic"
            "MJ-10A" -> "Rest D-Ultra"
            "MJ-20" -> "Smart Pillow"
            else -> "K7XP2NQ3"
        }
    }

    /** 控制页类型。basic / pro / pillow，无法控制的型号返回 null。 */
    fun controlKind(model: String): String? = when {
        model.equals("MJ-01", true) || model.equals("MJ-02", true) || model.equals("MJ-09", true) ||
            model.equals("MJ-10", true) -> "basic"
        model.equals("MJ-06", true) || model.equals("MJ-08", true) ||
            model.equals("MJ-10A", true) -> "pro"
        model.equals("MJ-20", true) -> "pillow"
        else -> null
    }

    /** 睡眠页使用示例数据，需要“仅供参考”横幅。MJ-10 与 MJ-01 为同一基础款。 */
    fun showsSampleSleepReport(model: String): Boolean =
        model.equals("MJ-01", true) || model.equals("MJ-10", true) ||
            model.equals("MJ-02", true)

    fun usesWifi(model: String): Boolean {
        return model.equals("MJ-06", ignoreCase = true) ||
            model.equals("MJ-08", ignoreCase = true)
    }

    fun pinAndHuxi(data : UByte):String{
        if (data.toInt()== 0x00 || data.toInt()== 0xFF){
            return "--"
        }else{
            return data.toInt().toString()
        }
    }
}

object AppDeviceInfo {

    var appBedSide = 1

    var appDeviceId = 0
}

