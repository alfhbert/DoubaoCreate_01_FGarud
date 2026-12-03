package com.safeguard.app.util

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.safeguard.app.R
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 模块测试：权限状态汇总（本轮新增）
 * 老年用户跳过授权后定位/通话功能会静默失效，首页必须有明确提示。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PermissionUtilsTest {

    private val ctx: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun resetPermissions() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS
        )
    }

    @Test
    fun nothingGranted_listsAllCorePermissions() {
        val missing = PermissionUtils.missingNameRes(ctx)
        assertTrue(missing.contains(R.string.perm_name_location))
        assertTrue(missing.contains(R.string.perm_name_phone))
        assertTrue(missing.contains(R.string.perm_name_contacts))
    }

    @Test
    fun summary_isReadableChineseList() {
        val s = PermissionUtils.summary(ctx)
        assertTrue(s.isNotEmpty())
        assertTrue(s.contains("定位"))
    }

    @Test
    fun grantingAll_clearsMissingList() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS
        )
        assertTrue(PermissionUtils.missingNameRes(ctx).isEmpty())
        assertTrue(PermissionUtils.summary(ctx).isEmpty())
    }

    @Test
    fun coarseLocationAloneCountsAsLocationGranted() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertFalse(PermissionUtils.missingNameRes(ctx).contains(R.string.perm_name_location))
    }

    @Test
    fun runtimePermissions_includeCoreSet() {
        val perms = PermissionUtils.runtimePermissions().toList()
        assertTrue(perms.contains(Manifest.permission.ACCESS_FINE_LOCATION))
        assertTrue(perms.contains(Manifest.permission.READ_PHONE_STATE))
        assertTrue(perms.contains(Manifest.permission.READ_CONTACTS))
    }
}
