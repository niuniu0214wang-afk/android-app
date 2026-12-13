package com.majia.mjmattress.session

import com.majia.mjmattress.app.phoneNetworkOn
import com.mattress.device.ConnectionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceLinkTest {

    @Test
    fun noRouteIsIdle() {
        assertEquals(DeviceLink.Idle, deviceLink(ControlRoute.None, radioOn = true, ConnectionState.Connected("aa")))
    }

    @Test
    fun connectingIsNotUp() {
        assertEquals(
            DeviceLink.Connecting(ControlRoute.Ble),
            deviceLink(ControlRoute.Ble, radioOn = true, ConnectionState.Connecting("aa")),
        )
    }

    @Test
    fun eachTransportReportsUpOnItsOwnConnection() {
        assertEquals(DeviceLink.Up(ControlRoute.Ble), deviceLink(ControlRoute.Ble, true, ConnectionState.Connected("aa")))
        assertEquals(DeviceLink.Up(ControlRoute.Mqtt), deviceLink(ControlRoute.Mqtt, false, ConnectionState.Connected("bb")))
    }

    @Test
    fun radioOffStaysDownWithoutLookingConnected() {
        assertEquals(
            DeviceLink.Down(ControlRoute.Ble, LinkDown.RadioOff),
            deviceLink(ControlRoute.Ble, radioOn = false, ConnectionState.Connected("aa")),
        )
    }

    @Test
    fun dropAndFailureAreDifferent() {
        assertEquals(
            DeviceLink.Down(ControlRoute.Ble, LinkDown.Dropped),
            deviceLink(ControlRoute.Ble, true, ConnectionState.Disconnected("aa", "gone")),
        )
        assertEquals(
            DeviceLink.Down(ControlRoute.Mqtt, LinkDown.Dropped),
            deviceLink(ControlRoute.Mqtt, true, ConnectionState.Disconnected("bb", "lost")),
        )
        assertEquals(
            DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed),
            deviceLink(ControlRoute.Ble, true, ConnectionState.Failed("aa", "timeout")),
        )
        assertEquals(
            DeviceLink.Down(ControlRoute.Mqtt, LinkDown.Failed),
            deviceLink(ControlRoute.Mqtt, true, ConnectionState.Idle),
        )
    }

    @Test
    fun connectingShowsABannerWhileTheFailureBannerWaits() {
        val bleOnlyConnecting = bleOnly(DeviceLink.Connecting(ControlRoute.Ble))
        assertTrue(showConnectingBanner(bleOnlyConnecting))
        assertFalse(showBleDisconnectBanner(bleOnlyConnecting))

        val brokerUp = wifiBoard(
            ble = DeviceLink.Connecting(ControlRoute.Ble),
            mqtt = DeviceLink.Up(ControlRoute.Mqtt),
        )
        assertTrue(showConnectingBanner(brokerUp))
        assertFalse(showBleDisconnectBanner(brokerUp))
        assertEquals(ControlPrompt.Connecting, controlPrompt(brokerUp))

        val mqttStillTrying = wifiBoard(
            ble = DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed),
            mqtt = DeviceLink.Connecting(ControlRoute.Mqtt),
        )
        assertTrue(showConnectingBanner(mqttStillTrying))
        assertFalse(showBleDisconnectBanner(mqttStillTrying))

        val failed = bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed))
        assertFalse(showConnectingBanner(failed))
        assertTrue(showBleDisconnectBanner(failed))

        val online = wifiBoard(
            ble = DeviceLink.Connecting(ControlRoute.Ble),
            mqtt = DeviceLink.Up(ControlRoute.Mqtt),
            active = ControlRoute.Mqtt,
            presenceOnline = true,
        )
        assertFalse(showConnectingBanner(online))
        assertFalse(showBleDisconnectBanner(online))
    }

    @Test
    fun bleFailureShowsBannerUntilReconnect() {
        assertTrue(showBleDisconnectBanner(bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed))))
        assertTrue(showBleDisconnectBanner(bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.RadioOff))))
        assertTrue(showBleDisconnectBanner(bleOnly(DeviceLink.Idle)))
        val dropped = bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.Dropped))
        assertTrue(showConnectingBanner(dropped))
        assertFalse(showBleDisconnectBanner(dropped))
        assertFalse(showBleDisconnectBanner(bleOnly(DeviceLink.Connecting(ControlRoute.Ble))))
        assertFalse(showBleDisconnectBanner(bleOnly(DeviceLink.Up(ControlRoute.Ble), ControlRoute.Ble)))
        assertTrue(showBleDisconnectBanner(wifiBoard(mqtt = DeviceLink.Down(ControlRoute.Mqtt, LinkDown.Failed))))
        assertFalse(showBleDisconnectBanner(ChannelBoard()))
    }

    @Test
    fun workingMqttHidesTheBleFailureBanner() {
        val board = wifiBoard(
            ble = DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed),
            mqtt = DeviceLink.Up(ControlRoute.Mqtt),
            active = ControlRoute.Mqtt,
        )
        assertFalse(showBleDisconnectBanner(board))
    }

    @Test
    fun promptsStayExclusiveAndLeaveALiveChannelAlone() {
        assertEquals(ControlPrompt.Unavailable, controlPrompt(bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed))))
        assertEquals(ControlPrompt.Unavailable, controlPrompt(bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.RadioOff))))
        assertEquals(ControlPrompt.Connecting, controlPrompt(bleOnly(DeviceLink.Connecting(ControlRoute.Ble))))
        assertEquals(ControlPrompt.Unavailable, controlPrompt(wifiBoard(mqtt = DeviceLink.Down(ControlRoute.Mqtt, LinkDown.Dropped))))
        assertEquals(ControlPrompt.Unavailable, controlPrompt(wifiBoard(mqtt = DeviceLink.Down(ControlRoute.Mqtt, LinkDown.Failed))))
        val phoneOffline = wifiBoard(
            ble = DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed),
            mqtt = DeviceLink.Down(ControlRoute.Mqtt, LinkDown.Dropped),
            networkOn = false,
        )
        assertEquals(ControlPrompt.Unavailable, controlPrompt(phoneOffline))
        assertFalse(showConnectingBanner(phoneOffline))
        assertEquals(
            ControlPrompt.Connecting,
            controlPrompt(phoneOffline.copy(ble = DeviceLink.Connecting(ControlRoute.Ble))),
        )
        assertEquals(
            ControlPrompt.Unavailable,
            controlPrompt(wifiBoard(mqtt = DeviceLink.Connecting(ControlRoute.Mqtt), networkOn = false)),
        )
        assertEquals(
            ControlPrompt.None,
            controlPrompt(
                wifiBoard(
                    ble = DeviceLink.Up(ControlRoute.Ble),
                    mqtt = DeviceLink.Up(ControlRoute.Mqtt),
                    active = ControlRoute.Mqtt,
                    presenceOnline = true,
                ),
            ),
        )
    }

    @Test
    fun foregroundRecoversADropOncePerEpisode() {
        val bleDrop = bleOnly(deviceLink(ControlRoute.Ble, true, ConnectionState.Disconnected("aa", "gone")))
        val bleFail = bleOnly(deviceLink(ControlRoute.Ble, true, ConnectionState.Failed("aa", "timeout")))
        val mqttDrop = wifiBoard(mqtt = deviceLink(ControlRoute.Mqtt, true, ConnectionState.Disconnected("bb", "lost")))
        val mqttFail = wifiBoard(mqtt = deviceLink(ControlRoute.Mqtt, true, ConnectionState.Failed("bb", "down")))
        assertEquals(RecoveryPlan(ble = true), recoveryPlan(bleDrop, radioOn = true))
        assertEquals(RecoveryPlan(), recoveryPlan(bleDrop, radioOn = false))
        assertEquals(RecoveryPlan(), recoveryPlan(bleFail, radioOn = true))
        assertEquals(RecoveryPlan(), recoveryPlan(mqttDrop, radioOn = true))
        assertEquals(RecoveryPlan(mqtt = true), recoveryPlan(mqttFail, radioOn = true))
        assertEquals(RecoveryPlan(), recoveryPlan(mqttFail.copy(networkOn = false), radioOn = true))
        assertFalse(phoneNetworkOn(hasActive = false, activeIsLost = false, hasInternet = true))
        assertFalse(phoneNetworkOn(hasActive = true, activeIsLost = true, hasInternet = true))
        assertFalse(phoneNetworkOn(hasActive = true, activeIsLost = false, hasInternet = false))
        assertTrue(phoneNetworkOn(hasActive = true, activeIsLost = false, hasInternet = true))
        assertEquals(RecoveryPlan(), recoveryPlan(wifiBoard(mqtt = DeviceLink.Connecting(ControlRoute.Mqtt)), radioOn = true))
        assertEquals(RecoveryPlan(), recoveryPlan(bleOnly(DeviceLink.Up(ControlRoute.Ble), ControlRoute.Ble), radioOn = true))
    }

    @Test
    fun goodSignalTakesBleImmediatelyAndAWeakSpellMustHold() {
        val taken = nextBlePrefer(BlePrefer(), rssi = -79, now = 0)
        assertTrue(taken.held)
        assertFalse(nextBlePrefer(BlePrefer(), rssi = null, now = 0).held)
        assertTrue(nextBlePrefer(taken, rssi = null, now = 2_000).held)

        val atEnter = nextBlePrefer(BlePrefer(), rssi = -80, now = 0)
        assertFalse(atEnter.held)
        assertTrue(atEnter.recover)
        val tooWeak = nextBlePrefer(BlePrefer(), rssi = -95, now = 0)
        assertFalse(tooWeak.held)
        assertTrue(tooWeak.recover)

        val early = nextBlePrefer(atEnter, rssi = -70, now = 1_000)
        assertFalse(early.held)
        assertEquals(1_000L, early.recoverAt)
        assertTrue(nextBlePrefer(early, rssi = -70, now = 4_000).held)

        val atLeave = nextBlePrefer(taken, rssi = -90, now = 1_000)
        assertTrue(atLeave.held)
        assertNull(atLeave.leaveAt)
        val leaving = nextBlePrefer(taken, rssi = -91, now = 1_000)
        assertTrue(leaving.held)
        assertEquals(1_000L, leaving.leaveAt)
        val backSoon = nextBlePrefer(leaving, rssi = -70, now = 2_000)
        assertTrue(backSoon.held)
        assertNull(backSoon.leaveAt)
        assertTrue(nextBlePrefer(leaving, rssi = -95, now = 3_999).held)
        val yielded = nextBlePrefer(leaving, rssi = -95, now = 4_000)
        assertFalse(yielded.held)
        assertTrue(yielded.recover)
        assertNull(yielded.recoverAt)

        val mid = nextBlePrefer(yielded, rssi = -85, now = 5_000)
        assertFalse(mid.held)
        assertNull(mid.recoverAt)
        val reclaiming = nextBlePrefer(yielded, rssi = -70, now = 5_000)
        assertFalse(reclaiming.held)
        assertEquals(5_000L, reclaiming.recoverAt)
        assertFalse(nextBlePrefer(reclaiming, rssi = -70, now = 7_999).held)
        assertTrue(nextBlePrefer(reclaiming, rssi = -70, now = 8_000).held)
    }

    @Test
    fun mqttWaitsForTheFirstBleRssiButNotForever() {
        assertTrue(
            shouldDeferMqtt(
                supportsBle = true,
                sawBleRssi = false,
                ble = DeviceLink.Connecting(ControlRoute.Ble),
                phaseForMs = 2_999,
            ),
        )
        assertTrue(
            shouldDeferMqtt(
                supportsBle = true,
                sawBleRssi = false,
                ble = DeviceLink.Up(ControlRoute.Ble),
                phaseForMs = 0,
            ),
        )
        assertFalse(
            shouldDeferMqtt(
                supportsBle = true,
                sawBleRssi = false,
                ble = DeviceLink.Connecting(ControlRoute.Ble),
                phaseForMs = 3_000,
            ),
        )
        assertFalse(
            shouldDeferMqtt(
                supportsBle = true,
                sawBleRssi = true,
                ble = DeviceLink.Connecting(ControlRoute.Ble),
                phaseForMs = 0,
            ),
        )
        assertTrue(
            shouldDeferMqtt(
                supportsBle = true,
                sawBleRssi = false,
                ble = DeviceLink.Down(ControlRoute.Ble, LinkDown.Dropped),
                phaseForMs = 2_999,
            ),
        )
        assertFalse(
            shouldDeferMqtt(
                supportsBle = true,
                sawBleRssi = false,
                ble = DeviceLink.Down(ControlRoute.Ble, LinkDown.Dropped),
                phaseForMs = 3_000,
            ),
        )
        assertFalse(
            shouldDeferMqtt(
                supportsBle = true,
                sawBleRssi = false,
                ble = DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed),
                phaseForMs = 0,
            ),
        )
        assertEquals(
            ControlRoute.None,
            deferMqttForFirstBleRssi(ControlRoute.Mqtt, ControlRoute.None, defer = true, bleUp = false),
        )
        assertEquals(
            ControlRoute.Ble,
            deferMqttForFirstBleRssi(ControlRoute.Mqtt, ControlRoute.Ble, defer = true, bleUp = true),
        )
        assertEquals(
            ControlRoute.None,
            deferMqttForFirstBleRssi(ControlRoute.Mqtt, ControlRoute.Ble, defer = true, bleUp = false),
        )
        assertEquals(
            ControlRoute.Mqtt,
            deferMqttForFirstBleRssi(ControlRoute.Mqtt, ControlRoute.None, defer = false, bleUp = false),
        )
        assertEquals(
            ControlRoute.Ble,
            deferMqttForFirstBleRssi(ControlRoute.Ble, ControlRoute.None, defer = true, bleUp = true),
        )
        assertEquals(
            ControlPrompt.Connecting,
            controlPrompt(
                wifiBoard(
                    ble = DeviceLink.Up(ControlRoute.Ble),
                    mqtt = DeviceLink.Up(ControlRoute.Mqtt),
                    presenceOnline = true,
                ),
            ),
        )
    }

    @Test
    fun weakBleStaysOnWhenMqttCannotTakeOver() {
        assertEquals(
            ControlRoute.Mqtt,
            activeRoute(
                supportsBle = true,
                supportsWifi = true,
                bleUp = true,
                blePreferred = false,
                mqttUsable = true,
            ),
        )
        assertEquals(
            ControlRoute.Ble,
            activeRoute(
                supportsBle = true,
                supportsWifi = true,
                bleUp = true,
                blePreferred = false,
                mqttUsable = false,
            ),
        )
        assertEquals(
            ControlRoute.Ble,
            activeRoute(
                supportsBle = true,
                supportsWifi = true,
                bleUp = true,
                blePreferred = true,
                mqttUsable = true,
            ),
        )
    }

    @Test
    fun marksHideUnsupportedChannelsAndCheckTheActiveOne() {
        val dual = channelMarks(
            wifiBoard(
                ble = DeviceLink.Up(ControlRoute.Ble),
                mqtt = DeviceLink.Up(ControlRoute.Mqtt),
                rssi = -60,
                active = ControlRoute.Ble,
                presenceOnline = true,
            ),
        )
        assertTrue(dual.bluetooth.shown)
        assertTrue(dual.wifi.shown)
        assertTrue(dual.wifi.up)
        assertEquals(3, dual.bluetooth.level)
        assertTrue(dual.bluetooth.active)
        assertFalse(dual.wifi.active)

        val weakFallback = channelMarks(
            wifiBoard(
                ble = DeviceLink.Up(ControlRoute.Ble),
                mqtt = DeviceLink.Down(ControlRoute.Mqtt, LinkDown.Failed),
                rssi = -90,
                active = ControlRoute.Ble,
            ),
        )
        assertEquals(1, weakFallback.bluetooth.level)
        assertTrue(weakFallback.bluetooth.active)
        assertFalse(weakFallback.wifi.up)
        assertFalse(weakFallback.wifi.active)

        val onlyBle = channelMarks(bleOnly(DeviceLink.Up(ControlRoute.Ble), ControlRoute.Ble))
        assertTrue(onlyBle.bluetooth.shown)
        assertFalse(onlyBle.wifi.shown)
        assertTrue(onlyBle.bluetooth.active)
        assertEquals(0, onlyBle.bluetooth.level)
    }

    @Test
    fun brokerAloneDoesNotLightOrSelectWifi() {
        val unknown = channelMarks(wifiBoard(mqtt = DeviceLink.Up(ControlRoute.Mqtt)))
        assertTrue(unknown.wifi.shown)
        assertFalse(unknown.wifi.up)
        assertFalse(unknown.wifi.active)
        assertFalse(mqttUsable(DeviceLink.Up(ControlRoute.Mqtt), null))

        val offline = channelMarks(
            wifiBoard(
                mqtt = DeviceLink.Up(ControlRoute.Mqtt),
                active = ControlRoute.Mqtt,
                presenceOnline = false,
            ),
        )
        assertFalse(offline.wifi.up)
        assertFalse(offline.wifi.active)
        assertFalse(mqttUsable(DeviceLink.Up(ControlRoute.Mqtt), false))

        assertEquals(
            ControlRoute.None,
            activeRoute(
                supportsBle = true,
                supportsWifi = true,
                bleUp = false,
                blePreferred = false,
                mqttUsable = mqttUsable(DeviceLink.Up(ControlRoute.Mqtt), null),
            ),
        )
        val online = channelMarks(
            wifiBoard(
                mqtt = DeviceLink.Up(ControlRoute.Mqtt),
                active = ControlRoute.Mqtt,
                presenceOnline = true,
            ),
        )
        assertTrue(online.wifi.up)
        assertTrue(online.wifi.active)
        val phoneOffline = channelMarks(
            wifiBoard(
                mqtt = DeviceLink.Up(ControlRoute.Mqtt),
                active = ControlRoute.Mqtt,
                presenceOnline = true,
                networkOn = false,
            ),
        )
        assertFalse(phoneOffline.wifi.up)
        assertFalse(phoneOffline.wifi.active)
        assertEquals(
            ControlRoute.Mqtt,
            activeRoute(
                supportsBle = true,
                supportsWifi = true,
                bleUp = false,
                blePreferred = false,
                mqttUsable = mqttUsable(DeviceLink.Up(ControlRoute.Mqtt), true),
            ),
        )
    }

    @Test
    fun failedBleIsSoughtAgainButADropIsNot() {
        assertTrue(shouldSeekBle(bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed)), radioOn = true))
        assertTrue(shouldSeekBle(bleOnly(DeviceLink.Idle), radioOn = true))
        assertTrue(
            shouldSeekBle(
                wifiBoard(
                    ble = DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed),
                    mqtt = DeviceLink.Up(ControlRoute.Mqtt),
                    active = ControlRoute.Mqtt,
                ),
                radioOn = true,
            ),
        )
        assertFalse(shouldSeekBle(bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.Dropped)), radioOn = true))
        assertFalse(shouldSeekBle(bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.RadioOff)), radioOn = true))
        assertFalse(shouldSeekBle(bleOnly(DeviceLink.Connecting(ControlRoute.Ble)), radioOn = true))
        assertFalse(shouldSeekBle(bleOnly(DeviceLink.Up(ControlRoute.Ble), ControlRoute.Ble), radioOn = true))
        assertFalse(shouldSeekBle(bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.Failed)), radioOn = false))
        assertFalse(shouldSeekBle(ChannelBoard(), radioOn = true))
        assertTrue(bleNearby(-79))
        assertFalse(bleNearby(-80))
    }

    @Test
    fun rssiBandsMatchTheDiscoverScale() {
        assertEquals(4, bleRssiLevel(-54))
        assertEquals(3, bleRssiLevel(-60))
        assertEquals(2, bleRssiLevel(-70))
        assertEquals(1, bleRssiLevel(-80))
    }

    @Test
    fun linkStaysWhileControlIsCoveredAndDropsWhenTheRouteIsPopped() {
        assertTrue(keepsDeviceLink(controlRouteOnStack = true))
        assertFalse(keepsDeviceLink(controlRouteOnStack = false))
    }

    @Test
    fun controlVisitDropsReadingsOnlyTheFirstTimeItIsShown() {
        val visit = ControlVisit()
        assertTrue(visit.onShown())
        assertFalse(visit.onShown())
        assertFalse(visit.onShown())
        assertTrue(ControlVisit().onShown())
    }

    @Test
    fun sameDeviceReconnectsOnlyWhenANeededTransportIsDown() {
        val mac = "AA:BB:CC:DD:EE:FF"
        assertEquals(false, shouldReconnect(mac, "aa:bb:cc:dd:ee:ff", bleOnly(DeviceLink.Up(ControlRoute.Ble), ControlRoute.Ble), wifi = false))
        assertEquals(true, shouldReconnect(mac, mac, bleOnly(DeviceLink.Down(ControlRoute.Ble, LinkDown.Dropped)), wifi = false))
        assertEquals(true, shouldReconnect(mac, mac, wifiBoard(mqtt = DeviceLink.Down(ControlRoute.Mqtt, LinkDown.Failed)), wifi = true))
        assertEquals(false, shouldReconnect(mac, mac, bleOnly(DeviceLink.Connecting(ControlRoute.Ble)), wifi = false))
        assertEquals(true, shouldReconnect(mac, mac, ChannelBoard(), wifi = false))
        assertEquals(true, shouldReconnect(null, mac, bleOnly(DeviceLink.Up(ControlRoute.Ble), ControlRoute.Ble), wifi = false))
        assertEquals(true, shouldReconnect(mac, "11:22:33:44:55:66", wifiBoard(mqtt = DeviceLink.Up(ControlRoute.Mqtt), active = ControlRoute.Mqtt), wifi = true))
        val bothUp = wifiBoard(
            ble = DeviceLink.Up(ControlRoute.Ble),
            mqtt = DeviceLink.Up(ControlRoute.Mqtt),
            active = ControlRoute.Ble,
        )
        assertEquals(false, shouldReconnect(mac, mac, bothUp, wifi = true))
        assertEquals(true, shouldReconnect(mac, mac, wifiBoard(mqtt = DeviceLink.Up(ControlRoute.Mqtt), active = ControlRoute.Mqtt), wifi = true))
    }
}

private fun bleOnly(ble: DeviceLink, active: ControlRoute = ControlRoute.None) = ChannelBoard(
    ble = ble,
    active = active,
    supportsBle = true,
)

private fun wifiBoard(
    ble: DeviceLink = DeviceLink.Idle,
    mqtt: DeviceLink = DeviceLink.Idle,
    rssi: Int? = null,
    active: ControlRoute = ControlRoute.None,
    presenceOnline: Boolean? = null,
    networkOn: Boolean = true,
) = ChannelBoard(
    ble = ble,
    mqtt = mqtt,
    presenceOnline = presenceOnline,
    bleRssi = rssi,
    active = active,
    supportsBle = true,
    supportsWifi = true,
    networkOn = networkOn,
)
