package com.majia.mjmattress.ui

object AppRoute {
    const val Splash = "splash"
    const val Login = "login"
    const val Home = "home"
    const val Control = "control"
    const val Register = "register"
    const val ResetPassword = "reset"
    const val EditProfile = "profile/edit"
    const val Help = "help"
    const val ConnectionHelp = "connection_help"
    const val About = "about"
    const val Language = "language"
    const val Agreement = "agreement/{type}"
    const val Devices = "devices"
    const val Settings = "settings/{side}"
    const val Alarm = "alarm/{side}"
    const val AutoMode = "auto/{side}"
    const val Discover = "discover/{type}"
    const val Ota = "device/ota"
    const val WifiReprovision = "device/wifi"

    fun agreement(type: Int) = "agreement/$type"
    fun settings(side: Int) = "settings/$side"
    fun alarm(side: Int) = "alarm/$side"
    fun autoMode(side: Int) = "auto/$side"
    fun discover(type: String) = "discover/$type"
}

const val AGREEMENT_PRIVACY = 0
const val AGREEMENT_TERMS = 1
