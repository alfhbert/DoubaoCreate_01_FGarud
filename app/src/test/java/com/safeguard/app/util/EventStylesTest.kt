package com.safeguard.app.util

import com.safeguard.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 模块测试：事件类型 → 视觉样式映射（本轮新增，保证记录页配色统一）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class EventStylesTest {

    @Test
    fun sos_usesDangerColorAndIcon() {
        assertEquals(R.color.red.toLong(), EventStyles.colorRes("sos").toLong())
        assertEquals(R.drawable.ic_sos, EventStyles.iconRes("sos"))
        assertEquals(R.string.event_kind_sos, EventStyles.labelRes("sos"))
    }

    @Test
    fun scamAndBattery_useWarningColor() {
        assertEquals(R.color.amber.toLong(), EventStyles.colorRes("scam").toLong())
        assertEquals(R.color.amber.toLong(), EventStyles.colorRes("battery").toLong())
    }

    @Test
    fun geofence_usesPrimaryColor() {
        assertEquals(R.color.primary.toLong(), EventStyles.colorRes("geofence").toLong())
        assertEquals(R.string.event_kind_geofence, EventStyles.labelRes("geofence"))
    }

    @Test
    fun unknownKind_fallsBackSafely() {
        assertEquals(R.color.text_tertiary.toLong(), EventStyles.colorRes("weird").toLong())
        assertEquals(R.drawable.ic_info, EventStyles.iconRes(null))
        assertEquals(R.string.event_kind_other, EventStyles.labelRes("weird"))
    }

    @Test
    fun kindsDoNotShareColors() {
        assertNotEquals(
            EventStyles.colorRes("sos").toLong(),
            EventStyles.colorRes("geofence").toLong()
        )
    }
}
