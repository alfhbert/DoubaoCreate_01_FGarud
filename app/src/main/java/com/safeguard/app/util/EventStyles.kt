package com.safeguard.app.util

import com.safeguard.app.R

/**
 * 事件类型 → 视觉样式映射。
 * 保证「记录页」里不同来源的提醒使用一致的配色与图标。
 */
object EventStyles {

    const val KIND_SOS = "sos"
    const val KIND_SCAM = "scam"
    const val KIND_BATTERY = "battery"
    const val KIND_GEOFENCE = "geofence"

    /** 左侧色条与图标着色 */
    fun colorRes(kind: String?): Int = when (kind) {
        KIND_SOS -> R.color.red
        KIND_SCAM -> R.color.amber
        KIND_BATTERY -> R.color.amber
        KIND_GEOFENCE -> R.color.primary
        else -> R.color.text_tertiary
    }

    fun iconRes(kind: String?): Int = when (kind) {
        KIND_SOS -> R.drawable.ic_sos
        KIND_SCAM -> R.drawable.ic_warning
        KIND_BATTERY -> R.drawable.ic_battery
        KIND_GEOFENCE -> R.drawable.ic_location
        else -> R.drawable.ic_info
    }

    fun labelRes(kind: String?): Int = when (kind) {
        KIND_SOS -> R.string.event_kind_sos
        KIND_SCAM -> R.string.event_kind_scam
        KIND_BATTERY -> R.string.event_kind_battery
        KIND_GEOFENCE -> R.string.event_kind_geofence
        else -> R.string.event_kind_other
    }
}
