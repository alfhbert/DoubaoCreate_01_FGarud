package com.safeguard.app.util

import android.content.Context
import com.safeguard.app.SafeguardService
import com.safeguard.app.StatusHub

/**
 * 配对状态的唯一入口。
 * 配配对 / 解绑都必须同步影响「守护服务 + MQTT 连接 + 界面状态」，
 * 否则会出现「已解绑但对方仍能收到状态」这类不一致。
 */
object Pairing {

    fun pair(context: Context, code: String) {
        Prefs.pairCode = code
        Prefs.serviceEnabled = true
        StatusHub.remoteStatus = null
        StatusHub.connected = false
        SafeguardService.start(context)
        StatusHub.notifyChanged()
    }

    fun unpair(context: Context) {
        Prefs.pairCode = ""
        Prefs.serviceEnabled = false
        StatusHub.remoteStatus = null
        StatusHub.connected = false
        SafeguardService.stop(context)
        StatusHub.notifyChanged()
    }
}
