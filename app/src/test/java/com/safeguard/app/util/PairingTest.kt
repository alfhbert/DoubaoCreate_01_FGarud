package com.safeguard.app.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.safeguard.app.StatusHub
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 模块测试：配对状态唯一入口（本轮新增）
 * 配对/解绑必须同时更新配对码、服务开关与界面状态，否则会出现\"解绑后仍被同步\"。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PairingTest {

    private val ctx: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setup() {
        Prefs.init(ctx)
        Prefs.pairCode = ""
        Prefs.serviceEnabled = false
        StatusHub.remoteStatus = null
        StatusHub.connected = false
    }

    @After
    fun cleanup() {
        Prefs.pairCode = ""
        StatusHub.remoteStatus = null
        StatusHub.connected = false
    }

    @Test
    fun pair_writesCodeAndEnablesService() {
        Pairing.pair(ctx, "123456")
        assertEquals("123456", Prefs.pairCode)
        assertTrue(Prefs.isPaired)
        assertTrue(Prefs.serviceEnabled)
        assertNull(StatusHub.remoteStatus)
    }

    @Test
    fun unpair_clearsCodeAndStopsService() {
        Pairing.pair(ctx, "123456")
        Pairing.unpair(ctx)
        assertEquals("", Prefs.pairCode)
        assertFalse(Prefs.isPaired)
        assertFalse(Prefs.serviceEnabled)
        assertNull(StatusHub.remoteStatus)
        assertFalse(StatusHub.connected)
    }
}
