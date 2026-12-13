package com.majia.mjmattress.network

import org.junit.Assert.assertEquals
import org.junit.Test

class HttpLogRedactorTest {

    @Test
    fun redactsSecretsInJsonBodies() {
        val body = """{"account":"13800000000","password":"secret","verificationCode":"123456","newPassword":"next","token":"abc","phone":"13900000000","deviceName":"MJ-01"}"""
        assertEquals(
            """{"account":"***","password":"***","verificationCode":"***","newPassword":"***","token":"***","phone":"***","deviceName":"MJ-01"}""",
            redactHttpLog(body),
        )
    }

    @Test
    fun redactsPhoneInTheQueryString() {
        assertEquals("GET /api?phone=***&x=1", redactHttpLog("GET /api?phone=13800000000&x=1"))
    }
}
