package com.safeguard.app.util

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.safeguard.app.R

/**
 * 权限状态汇总。
 * 老年用户最容易在安装后直接跳过授权，导致定位/通知静默失效，
 * 因此首页需要能明确列出「还缺哪些权限」。
 */
object PermissionUtils {

    const val REQ_ALL = 200

    fun check(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** 返回缺失权限对应的名称字符串资源 id，顺序固定便于测试 */
    fun missingNameRes(context: Context): List<Int> {
        val missing = mutableListOf<Int>()
        val locationGranted =
            check(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
                check(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (!locationGranted) missing.add(R.string.perm_name_location)
        if (Build.VERSION.SDK_INT >= 33 &&
            !check(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            missing.add(R.string.perm_name_notification)
        }
        if (!check(context, Manifest.permission.READ_PHONE_STATE)) {
            missing.add(R.string.perm_name_phone)
        }
        if (!check(context, Manifest.permission.READ_CONTACTS)) {
            missing.add(R.string.perm_name_contacts)
        }
        return missing
    }

    /** 生成「缺少：定位、通知」这类提示文案，全部具备时返回空串 */
    fun summary(context: Context): String {
        val missing = missingNameRes(context)
        if (missing.isEmpty()) return ""
        val names = missing.joinToString("、") { context.getString(it) }
        return context.getString(R.string.perm_desc, names)
    }

    /** 需要向系统申请的权限列表（不含后台定位，后台定位由首次授权后再单独引导） */
    fun runtimePermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= 33) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    fun requestAll(activity: Activity) {
        ActivityCompat.requestPermissions(activity, runtimePermissions(), REQ_ALL)
    }
}
