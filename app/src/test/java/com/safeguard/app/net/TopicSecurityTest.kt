package com.safeguard.app.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 模块测试：话题脱敏与密钥缓存（本轮新增的安全/性能改造）
 * - topicId 不能让公共 broker 上看到明文 6 位守护码
 * - 密钥按守护码缓存后，切换守护码不能串用密钥
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class TopicSecurityTest {

    @Test
    fun topicId_isDeterministic() {
        assertEquals(PayloadCodec.topicId("123456"), PayloadCodec.topicId("123456"))
    }

    @Test
    fun topicId_differsForDifferentCodes() {
        assertNotEquals(PayloadCodec.topicId("123456"), PayloadCodec.topicId("654321"))
    }

    @Test
    fun topicId_isFixedLengthHex_andNotRawCode() {
        val id = PayloadCodec.topicId("123456")
        assertTrue("实际值：$id", id.matches(Regex("^[0-9a-f]{16}$")))
        assertNotEquals("123456", id)
        assertTrue(id.length == 16)
    }

    @Test
    fun topicId_blankCodeStillProducesToken() {
        val id = PayloadCodec.topicId("")
        assertTrue(id.matches(Regex("^[0-9a-f]{16}$")))
    }

    @Test
    fun keyCache_switchingCodesDoesNotMixKeys() {
        val json = PayloadCodec.toJson(DeviceStatus(deviceId = "a", battery = 42))
        val c1 = PayloadCodec.encrypt(json, "111111")
        val c2 = PayloadCodec.encrypt(json, "222222")

        assertNotNull(PayloadCodec.decode(c1, "111111"))
        assertNotNull(PayloadCodec.decode(c2, "222222"))
        // 缓存不能导致用错密钥
        assertNull(PayloadCodec.decode(c1, "222222"))
        assertNull(PayloadCodec.decode(c2, "111111"))
    }

    @Test
    fun keyCache_repeatedRoundTripsStayCorrect() {
        val json = PayloadCodec.toJson(DeviceStatus(deviceId = "b", battery = 77, deviceName = "奶奶的手机"))
        repeat(20) { i ->
            val code = if (i % 2 == 0) "123456" else "654321"
            val cipher = PayloadCodec.encrypt(json, code)
            val back = PayloadCodec.decode(cipher, code)
            assertNotNull("第 $i 次往返失败", back)
            assertEquals("奶奶的手机", back!!.deviceName)
            assertEquals(77, back.battery)
        }
    }
}
